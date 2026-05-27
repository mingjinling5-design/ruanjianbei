package com.it.g.aifix.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/agent")
@Tag(name = "Agent 工具确认", description = "Agent 运行与有副作用工具的人工确认接口")
public class AgentController {

    private static final Logger log = LoggerFactory.getLogger(AgentController.class);

    private final AgentOrchestratorService agentOrchestratorService;
    private final AgentToolConfirmationService confirmationService;
    private final ObjectMapper objectMapper;
    private final SseEventStoreService sseEventStoreService;
    private final AtomicLong localSseSequence = new AtomicLong(System.currentTimeMillis() * 1000L);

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
    }

    @PostMapping("/work-orders/draft")
    @Operation(summary = "启动智能开单 Agent", description = "后台启动 Agent run，前端可用 runId 订阅 SSE 或查询最终状态。")
    public ApiResponse<AgentRunStartResponse> createWorkOrderAgentRun(@RequestBody(required = false) AgentRunCreateRequest request) {
        return ApiResponse.success(agentOrchestratorService.startRunAsync(request));
    }

    @PostMapping(value = "/work-orders/draft/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "启动并订阅智能开单 Agent", description = "创建 Agent run 并返回 run/step/done/error SSE 事件。")
    public SseEmitter streamWorkOrderAgentRun(@RequestBody(required = false) AgentRunCreateRequest request) {
        SseEmitter emitter = new SseEmitter(60_000L);
        agentOrchestratorService.streamNewRun(request, new SseAgentRunEventSink(emitter));
        return emitter;
    }

    @GetMapping("/runs/{runId}")
    @Operation(summary = "查询 Agent run 详情", description = "返回 Agent run、步骤和待确认状态。")
    public ApiResponse<AgentRunDetailResponse> getRun(@PathVariable String runId) {
        return ApiResponse.success(agentOrchestratorService.getRunDetailForCurrentUser(runId));
    }

    @GetMapping(value = "/runs/{runId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "订阅 Agent run 流", description = "按 runId 订阅当前 MySQL 状态变化；断线后可重新查询 run 详情。")
    public SseEmitter streamRun(@PathVariable String runId) {
        SseEmitter emitter = new SseEmitter(60_000L);
        agentOrchestratorService.streamExistingRun(runId, new SseAgentRunEventSink(emitter));
        return emitter;
    }

    @GetMapping("/tool-confirmations/pending")
    @Operation(summary = "查询待确认工具记录", description = "普通用户只能查看自己的待确认记录，管理员和审核员可查看全部。")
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

    private class SseAgentRunEventSink implements AgentOrchestratorService.AgentRunEventSink {
        private final SseEmitter emitter;
        private String runId;
        private String conversationId;

        private SseAgentRunEventSink(SseEmitter emitter) {
            this.emitter = emitter;
        }

        @Override
        public void emit(String eventName, Object payload) {
            try {
                rememberScope(payload);
                String eventId = appendEvent(eventName, payload);
                emitter.send(SseEmitter.event().id(eventId).name(eventName).data(objectMapper.writeValueAsString(payload)));
            } catch (Exception exception) {
                log.warn("SSE 事件发送失败 [eventName={}]: {}", eventName, exception.getMessage());
                try {
                    String errorEventId = appendEvent("error", Map.of("message", "事件发送失败"));
                    emitter.send(SseEmitter.event().id(errorEventId).name("error")
                            .data(objectMapper.writeValueAsString(Map.of("message", "事件发送失败"))));
                } catch (Exception ignored) {
                }
                emitter.complete();
            }
        }

        @Override
        public void complete() {
            emitter.complete();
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
}
