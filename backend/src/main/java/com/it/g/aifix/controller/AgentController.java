package com.it.g.aifix.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.AgentRunCreateRequest;
import com.it.g.aifix.dto.AgentRunDetailResponse;
import com.it.g.aifix.dto.AgentRunStartResponse;
import com.it.g.aifix.dto.AgentToolConfirmationResponse;
import com.it.g.aifix.service.AgentOrchestratorService;
import com.it.g.aifix.service.AgentToolConfirmationService;
import com.it.g.aifix.service.SseEventStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/agent")
@Tag(name = "Agent 工具确认", description = "Agent 运行与有副作用工具的人工确认接口")
public class AgentController {

    private final AgentOrchestratorService agentOrchestratorService;
    private final AgentToolConfirmationService confirmationService;
    private final ObjectMapper objectMapper;
    private final SseEventStoreService sseEventStoreService;
    private final ScheduledExecutorService heartbeatScheduler;
    private final long streamTimeoutMillis;
    private final long heartbeatIntervalSeconds;
    private final AtomicLong localSseSequence = new AtomicLong(System.currentTimeMillis() * 1000L);

    @Autowired
    public AgentController(
            AgentOrchestratorService agentOrchestratorService,
            AgentToolConfirmationService confirmationService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            @Qualifier("sseHeartbeatScheduler") ScheduledExecutorService heartbeatScheduler,
            @Value("${aifix.agent.stream.timeout-seconds:300}") long streamTimeoutSeconds,
            @Value("${aifix.agent.stream.heartbeat-seconds:15}") long heartbeatIntervalSeconds
    ) {
        this.agentOrchestratorService = agentOrchestratorService;
        this.confirmationService = confirmationService;
        this.objectMapper = objectMapper;
        this.sseEventStoreService = sseEventStoreService;
        this.heartbeatScheduler = heartbeatScheduler;
        this.streamTimeoutMillis = Math.max(1L, streamTimeoutSeconds) * 1000L;
        this.heartbeatIntervalSeconds = Math.max(1L, heartbeatIntervalSeconds);
    }

    public AgentController(
            AgentOrchestratorService agentOrchestratorService,
            AgentToolConfirmationService confirmationService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService
    ) {
        this.agentOrchestratorService = agentOrchestratorService;
        this.confirmationService = confirmationService;
        this.objectMapper = objectMapper;
        this.sseEventStoreService = sseEventStoreService;
        this.heartbeatScheduler = null;
        this.streamTimeoutMillis = 300_000L;
        this.heartbeatIntervalSeconds = 15L;
    }

    @PostMapping("/work-orders/draft")
    @Operation(summary = "启动智能开单 Agent", description = "后台启动 Agent run，前端可用 runId 订阅 SSE 或查询最终状态。")
    public ApiResponse<AgentRunStartResponse> createWorkOrderAgentRun(@RequestBody(required = false) AgentRunCreateRequest request) {
        return ApiResponse.success(agentOrchestratorService.startRunAsync(request));
    }

    @PostMapping(value = "/work-orders/draft/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "启动并订阅智能开单 Agent", description = "创建 Agent run 并返回 run/step/done/error SSE 事件。")
    public SseEmitter streamWorkOrderAgentRun(@RequestBody(required = false) AgentRunCreateRequest request) {
        SseEmitterLifecycle lifecycle = createEmitter();
        agentOrchestratorService.streamNewRun(request, new SseAgentRunEventSink(lifecycle));
        return lifecycle.emitter();
    }

    @GetMapping("/runs/{runId}")
    @Operation(summary = "查询 Agent run 详情", description = "返回 Agent run、步骤和待确认状态。")
    public ApiResponse<AgentRunDetailResponse> getRun(@PathVariable String runId) {
        return ApiResponse.success(agentOrchestratorService.getRunDetailForCurrentUser(runId));
    }

    @PostMapping("/runs/{runId}/cancel")
    @Operation(summary = "取消 Agent run", description = "幂等取消：置为 CANCELLED 终态；离开页面不自动取消，重进可恢复订阅。")
    public ApiResponse<AgentRunDetailResponse> cancelRun(@PathVariable String runId) {
        return ApiResponse.success(agentOrchestratorService.cancelRunForCurrentUser(runId));
    }

    @GetMapping("/runs/active")
    @Operation(summary = "查询工单进行中的 Agent run", description = "按 workOrderId 查询当前用户该工单未完成的 Agent run，用于详情页恢复订阅。")
    public ApiResponse<List<AgentRunDetailResponse>> activeRuns(
            @RequestParam String workOrderId
    ) {
        return ApiResponse.success(agentOrchestratorService.listActiveRunsByWorkOrderForCurrentUser(workOrderId));
    }

    @GetMapping(value = "/runs/{runId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "订阅 Agent run 流", description = "按 runId 订阅当前 MySQL 状态变化；断线后可重新查询 run 详情。")
    public SseEmitter streamRun(@PathVariable String runId) {
        SseEmitterLifecycle lifecycle = createEmitter();
        agentOrchestratorService.streamExistingRun(runId, new SseAgentRunEventSink(lifecycle));
        return lifecycle.emitter();
    }

    @GetMapping("/tool-confirmations/pending")
    @Operation(summary = "查询待确认工具记录", description = "普通用户只能查看自己的待确认记录，管理员可查看全部。")
    public ApiResponse<List<AgentToolConfirmationResponse>> pendingConfirmations(
            @RequestParam(required = false) String runId
    ) {
        return ApiResponse.success(confirmationService.listPending(runId));
    }

    @PostMapping("/tool-confirmations/{confirmationId}/confirm")
    @Operation(summary = "确认并执行工具", description = "确认后才会执行真实写操作，并记录 confirmed_by、confirmed_at。")
    public ApiResponse<AgentToolConfirmationResponse> confirm(@PathVariable String confirmationId) {
        return ApiResponse.success(confirmationService.confirm(confirmationId));
    }

    @PostMapping("/tool-confirmations/{confirmationId}/reject")
    @Operation(summary = "拒绝工具执行", description = "拒绝后记录不可再次确认。")
    public ApiResponse<AgentToolConfirmationResponse> reject(
            @PathVariable String confirmationId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        Object reason = body == null ? null : body.get("reason");
        return ApiResponse.success(confirmationService.reject(confirmationId, reason == null ? null : String.valueOf(reason)));
    }

    /**
     * 统一管理 SSE 的关闭状态。客户端断开后，Agent 异步线程和心跳线程都必须停止写入，
     * 否则 Tomcat 可能已经回收响应对象，但后台线程仍尝试 send/complete。
     */
    private static final class SseEmitterLifecycle {
        private final SseEmitter emitter;
        private final AtomicBoolean closed = new AtomicBoolean(false);
        private final AtomicBoolean cleanupCalled = new AtomicBoolean(false);
        private volatile Runnable cleanup = () -> { };

        private SseEmitterLifecycle(SseEmitter emitter) {
            this.emitter = emitter;
        }

        private SseEmitter emitter() {
            return emitter;
        }

        private boolean isClosed() {
            return closed.get();
        }

        private void setCleanup(Runnable cleanup) {
            this.cleanup = cleanup == null ? () -> { } : cleanup;
        }

        /**
         * 保持 SseEmitter 的事件构造器类型，避免调用到 send(Object) 重载。
         * 如果把 SseEventBuilder 当成 Object 传入，Spring 会把整个构造器当作
         * JSON 数据寻找转换器，最终抛出 No suitable converter for SseEventBuilderImpl。
         */
        private void send(SseEmitter.SseEventBuilder event) throws IOException {
            if (!closed.get()) {
                emitter.send(event);
            }
        }

        private void complete() {
            if (!closed.compareAndSet(false, true)) return;
            runCleanup();
            emitter.complete();
        }

        /** 容器已经完成/回收响应时只标记状态，不再次调用 emitter.complete()。 */
        private void markClosed() {
            closed.set(true);
            runCleanup();
        }

        private void runCleanup() {
            if (cleanupCalled.compareAndSet(false, true)) {
                cleanup.run();
            }
        }
    }

    private class SseAgentRunEventSink implements AgentOrchestratorService.AgentRunEventSink {
        private final SseEmitterLifecycle lifecycle;
        private String runId;
        private String conversationId;

        private SseAgentRunEventSink(SseEmitterLifecycle lifecycle) {
            this.lifecycle = lifecycle;
        }

        @Override
        public void emit(String eventName, Object payload) {
            if (lifecycle.isClosed()) return;
            try {
                rememberScope(payload);
                if (lifecycle.isClosed()) return;
                String eventId = appendEvent(eventName, payload);
                lifecycle.send(SseEmitter.event().id(eventId).name(eventName).data(objectMapper.writeValueAsString(payload)));
            } catch (Exception exception) {
                lifecycle.complete();
            }
        }

        @Override
        public void complete() {
            lifecycle.complete();
        }

        private String appendEvent(String eventName, Object payload) {
            if (sseEventStoreService == null) {
                return String.valueOf(localSseSequence.incrementAndGet());
            }
            return sseEventStoreService.append(runId, conversationId, eventName, payload).id();
        }

        private void rememberScope(Object payload) {
            if (!(payload instanceof Map<?, ?> map)) {
                return;
            }
            Object payloadRunId = map.get("runId");
            if (payloadRunId != null && !String.valueOf(payloadRunId).isBlank()) {
                runId = String.valueOf(payloadRunId);
            }
            Object payloadConversationId = map.get("conversationId");
            if (payloadConversationId != null && !String.valueOf(payloadConversationId).isBlank()) {
                conversationId = String.valueOf(payloadConversationId);
            }
        }
    }

    private SseEmitterLifecycle createEmitter() {
        SseEmitterLifecycle lifecycle = new SseEmitterLifecycle(new SseEmitter(streamTimeoutMillis));
        if (heartbeatScheduler != null) {
            ScheduledFuture<?> heartbeat = heartbeatScheduler.scheduleAtFixedRate(() -> {
                if (lifecycle.isClosed()) return;
                try {
                    lifecycle.send(SseEmitter.event().name("heartbeat").data(Map.of("timestamp", System.currentTimeMillis())));
                } catch (Exception exception) {
                    lifecycle.complete();
                }
            }, heartbeatIntervalSeconds, heartbeatIntervalSeconds, TimeUnit.SECONDS);
            lifecycle.setCleanup(() -> heartbeat.cancel(false));
        }
        SseEmitter emitter = lifecycle.emitter();
        emitter.onCompletion(lifecycle::markClosed);
        emitter.onTimeout(lifecycle::complete);
        emitter.onError(error -> lifecycle.complete());
        return lifecycle;
    }
}
