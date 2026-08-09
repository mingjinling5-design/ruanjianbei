package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.agent.tool.AgentTool;
import com.it.g.aifix.agent.tool.AgentToolContext;
import com.it.g.aifix.agent.tool.AgentToolRegistry;
import com.it.g.aifix.agent.tool.AgentToolResult;
import com.it.g.aifix.common.ApiErrorCode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.AgentToolConfirmationResponse;
import com.it.g.aifix.entity.AgentRun;
import com.it.g.aifix.entity.AgentRunStep;
import com.it.g.aifix.entity.AgentToolConfirmation;
import com.it.g.aifix.mapper.AgentRunMapper;
import com.it.g.aifix.mapper.AgentRunStepMapper;
import com.it.g.aifix.mapper.AgentToolConfirmationMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AgentToolConfirmationService {

    public static final String STATUS_WAITING_CONFIRMATION = "WAITING_CONFIRMATION";
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_EXECUTING = "EXECUTING";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_EXECUTION_FAILED = "EXECUTION_FAILED";
    public static final String STATUS_EXPIRED = "EXPIRED";

    private static final String STEP_STATUS_WAITING_CONFIRMATION = "WAITING_CONFIRMATION";
    private static final String STEP_STATUS_SUCCESS = "SUCCESS";
    private static final String STEP_STATUS_FAILED = "FAILED";
    private static final String STEP_STATUS_CANCELLED = "CANCELLED";
    private static final String RUN_STATUS_WAITING_CONFIRMATION = "WAITING_CONFIRMATION";
    private static final String RUN_STATUS_SUCCEEDED = "SUCCEEDED";
    private static final String RUN_STATUS_FAILED = "FAILED";
    private static final String RUN_STATUS_CANCELLED = "CANCELLED";
    private static final DateTimeFormatter CONFIRMATION_ID_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final AgentToolConfirmationMapper confirmationMapper;
    private final AgentRunMapper agentRunMapper;
    private final AgentRunStepMapper agentRunStepMapper;
    private final AgentToolRegistry agentToolRegistry;
    private final ObjectMapper objectMapper;
    private final long confirmationTtlSeconds;

    @Autowired
    public AgentToolConfirmationService(
            AgentToolConfirmationMapper confirmationMapper,
            AgentRunMapper agentRunMapper,
            AgentRunStepMapper agentRunStepMapper,
            AgentToolRegistry agentToolRegistry,
            ObjectMapper objectMapper,
            @Value("${aifix.agent.confirmation.ttl-seconds:1800}") long confirmationTtlSeconds
    ) {
        this.confirmationMapper = confirmationMapper;
        this.agentRunMapper = agentRunMapper;
        this.agentRunStepMapper = agentRunStepMapper;
        this.agentToolRegistry = agentToolRegistry;
        this.objectMapper = objectMapper;
        this.confirmationTtlSeconds = Math.max(60L, confirmationTtlSeconds);
    }

    public AgentToolConfirmationService(
            AgentToolConfirmationMapper confirmationMapper,
            AgentRunMapper agentRunMapper,
            AgentRunStepMapper agentRunStepMapper,
            AgentToolRegistry agentToolRegistry,
            ObjectMapper objectMapper
    ) {
        this(confirmationMapper, agentRunMapper, agentRunStepMapper, agentToolRegistry, objectMapper, 1800L);
    }

    @Transactional
    public AgentToolResult createPendingConfirmation(
            String toolName,
            AgentToolContext context,
            Map<String, Object> input,
            AgentRunStep step
    ) {
        AgentTool tool = agentToolRegistry.getTool(toolName)
                .orElseThrow(() -> BusinessException.badRequest("未知工具：" + toolName));
        if (!tool.requiresConfirmation()) {
            throw BusinessException.badRequest("只读工具不需要人工确认：" + toolName);
        }
        if (context == null || context.userId() == null) {
            throw BusinessException.unauthorized("用户未登录");
        }
        if (step == null || step.getId() == null) {
            throw BusinessException.badRequest("确认工具缺少可追踪的 Agent step");
        }

        LocalDateTime now = LocalDateTime.now();
        AgentToolConfirmation confirmation = new AgentToolConfirmation();
        confirmation.setConfirmationId(generateConfirmationId());
        confirmation.setRunId(context.runId());
        confirmation.setStepId(step.getId());
        confirmation.setToolName(tool.name());
        confirmation.setStatus(STATUS_WAITING_CONFIRMATION);
        confirmation.setRequestedBy(context.userId());
        confirmation.setRequestJson(writeJson(input == null ? Map.of() : input));
        confirmation.setCreatedAt(now);
        confirmation.setUpdatedAt(now);
        confirmation.setDeleted(0);
        confirmationMapper.insert(confirmation);

        Map<String, Object> pending = Map.of(
                "confirmationId", confirmation.getConfirmationId(),
                "runId", confirmation.getRunId(),
                "stepId", confirmation.getStepId(),
                "toolName", confirmation.getToolName(),
                "status", confirmation.getStatus()
        );
        updateStep(step, STEP_STATUS_WAITING_CONFIRMATION, writeJson(pending), null, null);
        updateRunStatus(context.runId(), RUN_STATUS_WAITING_CONFIRMATION, null);
        return AgentToolResult.confirmationRequired(tool.name(), "工具待人工确认，尚未执行真实写操作", pending);
    }

    public List<AgentToolConfirmationResponse> listPending(String runId) {
        AuthPrincipal principal = UserContextHolder.get();
        LambdaQueryWrapper<AgentToolConfirmation> wrapper = new LambdaQueryWrapper<AgentToolConfirmation>()
                .eq(AgentToolConfirmation::getDeleted, 0)
                .eq(AgentToolConfirmation::getStatus, STATUS_WAITING_CONFIRMATION)
                .orderByDesc(AgentToolConfirmation::getCreatedAt);
        if (runId != null && !runId.isBlank()) {
            wrapper.eq(AgentToolConfirmation::getRunId, runId.strip());
        }
        if (!canManageAll(principal)) {
            wrapper.eq(AgentToolConfirmation::getRequestedBy, principal.userId());
        }
        return confirmationMapper.selectList(wrapper).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public AgentToolConfirmationResponse confirm(String confirmationId) {
        AuthPrincipal principal = UserContextHolder.get();
        AgentToolConfirmation confirmation = loadConfirmation(confirmationId);
        AgentRun run = loadRunAndCheckPermission(confirmation.getRunId(), principal);
        ensureWaiting(confirmation);

        AgentTool tool = agentToolRegistry.getTool(confirmation.getToolName())
                .orElseThrow(() -> BusinessException.badRequest("确认记录关联的工具不存在"));
        if (!tool.requiresConfirmation()) {
            throw BusinessException.badRequest("确认记录关联的工具不是写工具");
        }

        LocalDateTime now = LocalDateTime.now();
        int claimed = confirmationMapper.claimForExecution(
                confirmation.getConfirmationId(),
                STATUS_EXECUTING,
                principal.userId(),
                now,
                now
        );
        if (claimed != 1) {
            throw BusinessException.badRequest("确认记录已被其他请求处理");
        }
        confirmation.setStatus(STATUS_EXECUTING);
        confirmation.setConfirmedBy(principal.userId());
        confirmation.setConfirmedAt(now);
        AgentToolContext context = new AgentToolContext(
                principal.userId(),
                firstRole(principal),
                run.getConversationId(),
                run.getRunId(),
                confirmation.getConfirmationId(),
                Map.of("confirmationId", confirmation.getConfirmationId())
        );
        AgentToolResult result;
        try {
            result = tool.execute(context, readRequest(confirmation.getRequestJson()));
        } catch (Exception exception) {
            result = AgentToolResult.failure(tool.name(), 500, sanitizeError(exception.getMessage()));
        }

        confirmation.setExecutedAt(now);
        confirmation.setResponseJson(writeJson(result));
        confirmation.setErrorMessage(result.success() ? null : result.message());
        confirmation.setStatus(result.success() ? STATUS_CONFIRMED : STATUS_EXECUTION_FAILED);
        confirmation.setUpdatedAt(now);
        confirmationMapper.updateById(confirmation);

        AgentRunStep step = agentRunStepMapper.selectById(confirmation.getStepId());
        if (step != null) {
            updateStep(
                    step,
                    result.success() ? STEP_STATUS_SUCCESS : STEP_STATUS_FAILED,
                    writeJson(result),
                    result.success() ? null : result.message(),
                    now
            );
        }
        String outputJson = updateRunOutput(run, confirmation, result);
        String finalStatus = result.success() && noPendingSteps(run.getRunId(), step == null ? null : step.getId())
                ? RUN_STATUS_SUCCEEDED
                : result.success() ? RUN_STATUS_WAITING_CONFIRMATION : RUN_STATUS_FAILED;
        updateRunStatus(run, finalStatus, outputJson, result.success() ? null : result.message());
        return toResponse(confirmation);
    }

    @Scheduled(
            initialDelayString = "${aifix.agent.confirmation.expiry-initial-delay-ms:60000}",
            fixedDelayString = "${aifix.agent.confirmation.expiry-scan-ms:60000}"
    )
    @Transactional
    public void expireStaleConfirmations() {
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(confirmationTtlSeconds);
        List<AgentToolConfirmation> stale = confirmationMapper.selectList(new LambdaQueryWrapper<AgentToolConfirmation>()
                .eq(AgentToolConfirmation::getDeleted, 0)
                .eq(AgentToolConfirmation::getStatus, STATUS_WAITING_CONFIRMATION)
                .lt(AgentToolConfirmation::getCreatedAt, cutoff)
                .orderByAsc(AgentToolConfirmation::getCreatedAt)
                .last("LIMIT 100"));
        for (AgentToolConfirmation confirmation : stale) {
            LocalDateTime now = LocalDateTime.now();
            if (confirmationMapper.expireIfWaiting(
                    confirmation.getConfirmationId(), STATUS_EXPIRED, "确认超时，系统已自动取消", now) != 1) {
                continue;
            }
            AgentRunStep step = agentRunStepMapper.selectById(confirmation.getStepId());
            if (step != null) {
                updateStep(step, STEP_STATUS_CANCELLED, writeJson(Map.of(
                        "confirmationId", confirmation.getConfirmationId(),
                        "status", STATUS_EXPIRED
                )), "确认超时，系统已自动取消", now);
            }
            updateRunStatus(confirmation.getRunId(), RUN_STATUS_CANCELLED, "确认超时，系统已自动取消");
        }
    }

    @Transactional
    public AgentToolConfirmationResponse reject(String confirmationId, String reason) {
        AuthPrincipal principal = UserContextHolder.get();
        AgentToolConfirmation confirmation = loadConfirmation(confirmationId);
        loadRunAndCheckPermission(confirmation.getRunId(), principal);
        ensureWaiting(confirmation);

        LocalDateTime now = LocalDateTime.now();
        String message = reason == null || reason.isBlank() ? "用户拒绝执行该工具" : reason.strip();
        confirmation.setStatus(STATUS_REJECTED);
        confirmation.setRejectedBy(principal.userId());
        confirmation.setRejectedAt(now);
        confirmation.setErrorMessage(message);
        confirmation.setUpdatedAt(now);
        confirmationMapper.updateById(confirmation);

        AgentRunStep step = agentRunStepMapper.selectById(confirmation.getStepId());
        if (step != null) {
            updateStep(step, STEP_STATUS_CANCELLED, writeJson(Map.of(
                    "confirmationId", confirmation.getConfirmationId(),
                    "status", STATUS_REJECTED,
                    "reason", message
            )), message, now);
        }
        updateRunStatus(confirmation.getRunId(), RUN_STATUS_CANCELLED, message);
        return toResponse(confirmation);
    }

    private AgentToolConfirmation loadConfirmation(String confirmationId) {
        if (confirmationId == null || confirmationId.isBlank()) {
            throw BusinessException.badRequest("confirmationId 不能为空");
        }
        AgentToolConfirmation confirmation = confirmationMapper.selectOne(new LambdaQueryWrapper<AgentToolConfirmation>()
                .eq(AgentToolConfirmation::getConfirmationId, confirmationId.strip())
                .eq(AgentToolConfirmation::getDeleted, 0));
        if (confirmation == null) {
            throw BusinessException.badRequest("确认记录不存在");
        }
        return confirmation;
    }

    private AgentRun loadRunAndCheckPermission(String runId, AuthPrincipal principal) {
        AgentRun run = agentRunMapper.selectOne(new LambdaQueryWrapper<AgentRun>()
                .eq(AgentRun::getRunId, runId)
                .eq(AgentRun::getDeleted, 0));
        if (run == null) {
            throw BusinessException.badRequest("Agent run 不存在");
        }
        if (!canManageAll(principal) && !principal.userId().equals(run.getUserId())) {
            throw BusinessException.forbidden("无权处理该确认记录");
        }
        return run;
    }

    private void ensureWaiting(AgentToolConfirmation confirmation) {
        if (!STATUS_WAITING_CONFIRMATION.equals(confirmation.getStatus())) {
            throw BusinessException.badRequest("确认记录已处理，当前状态：" + confirmation.getStatus());
        }
    }

    private void updateStep(AgentRunStep step, String status, String responseJson, String errorMessage, LocalDateTime finishedAt) {
        LocalDateTime now = LocalDateTime.now();
        step.setStatus(status);
        step.setResponseJson(responseJson);
        step.setErrorMessage(errorMessage);
        if (finishedAt != null) {
            step.setFinishedAt(finishedAt);
        }
        step.setUpdatedAt(now);
        agentRunStepMapper.updateById(step);
    }

    private void updateRunStatus(String runId, String status, String errorMessage) {
        AgentRun run = agentRunMapper.selectOne(new LambdaQueryWrapper<AgentRun>()
                .eq(AgentRun::getRunId, runId)
                .eq(AgentRun::getDeleted, 0));
        if (run == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        run.setStatus(status);
        run.setErrorMessage(errorMessage);
        if (RUN_STATUS_SUCCEEDED.equals(status) || RUN_STATUS_FAILED.equals(status) || RUN_STATUS_CANCELLED.equals(status)) {
            run.setFinishedAt(now);
        }
        run.setUpdatedAt(now);
        agentRunMapper.updateById(run);
    }

    private void updateRunStatus(AgentRun run, String status, String outputJson, String errorMessage) {
        LocalDateTime now = LocalDateTime.now();
        run.setStatus(status);
        run.setOutputJson(outputJson);
        run.setErrorMessage(errorMessage);
        if (RUN_STATUS_SUCCEEDED.equals(status) || RUN_STATUS_FAILED.equals(status) || RUN_STATUS_CANCELLED.equals(status)) {
            run.setFinishedAt(now);
        }
        run.setUpdatedAt(now);
        agentRunMapper.updateById(run);
    }

    private boolean noPendingSteps(String runId, Long confirmedStepId) {
        List<AgentRunStep> steps = agentRunStepMapper.selectList(new LambdaQueryWrapper<AgentRunStep>()
                .eq(AgentRunStep::getRunId, runId)
                .eq(AgentRunStep::getDeleted, 0));
        return steps == null || steps.stream().noneMatch(step ->
                !java.util.Objects.equals(step.getId(), confirmedStepId)
                        && (STEP_STATUS_WAITING_CONFIRMATION.equals(step.getStatus())
                        || "CREATED".equals(step.getStatus())
                        || "RUNNING".equals(step.getStatus())));
    }

    private String updateRunOutput(AgentRun run, AgentToolConfirmation confirmation, AgentToolResult result) {
        Map<String, Object> output = readObject(run.getOutputJson());
        output.put("confirmedConfirmationId", confirmation.getConfirmationId());
        output.put("pendingConfirmations", pendingConfirmationSummaries(run.getRunId()));
        output.put("degraded", !result.success());
        Map<String, Object> confirmationResult = new java.util.LinkedHashMap<>();
        confirmationResult.put("confirmationId", confirmation.getConfirmationId());
        confirmationResult.put("toolName", confirmation.getToolName());
        confirmationResult.put("success", result.success());
        confirmationResult.put("data", result.data() == null ? Map.of() : result.data());
        confirmationResult.put("error", result.success() ? "" : sanitizeError(result.message()));
        output.put("confirmationResult", confirmationResult);
        if (result.success()) {
            output.put("summary", String.valueOf(output.getOrDefault("summary", "Agent 已完成分析。"))
                    .replace("有工具执行待确认，请复核后确认执行。", "待确认工具已执行完成。"));
        }
        return writeJson(output);
    }

    private List<Map<String, Object>> pendingConfirmationSummaries(String runId) {
        List<AgentToolConfirmation> pending = confirmationMapper.selectList(new LambdaQueryWrapper<AgentToolConfirmation>()
                .eq(AgentToolConfirmation::getRunId, runId)
                .eq(AgentToolConfirmation::getDeleted, 0)
                .eq(AgentToolConfirmation::getStatus, STATUS_WAITING_CONFIRMATION)
                .orderByAsc(AgentToolConfirmation::getCreatedAt));
        if (pending == null || pending.isEmpty()) {
            return List.of();
        }
        return pending.stream().map(item -> {
            Map<String, Object> summary = new java.util.LinkedHashMap<>();
            summary.put("confirmationId", item.getConfirmationId());
            summary.put("runId", item.getRunId());
            summary.put("stepId", item.getStepId());
            summary.put("toolName", item.getToolName());
            summary.put("status", item.getStatus());
            return summary;
        }).toList();
    }

    private Map<String, Object> readObject(String json) {
        if (json == null || json.isBlank()) {
            return new java.util.LinkedHashMap<>();
        }
        try {
            Map<String, Object> output = objectMapper.readValue(json, MAP_TYPE);
            return output == null ? new java.util.LinkedHashMap<>() : new java.util.LinkedHashMap<>(output);
        } catch (JsonProcessingException exception) {
            return new java.util.LinkedHashMap<>();
        }
    }

    private String sanitizeError(String message) {
        if (message == null || message.isBlank()) {
            return "写工具执行失败";
        }
        String sanitized = message.replaceAll("(?i)(api[-_ ]?key|authorization|bearer|password|secret)\\s*[:=]\\s*[^\\s,;]+", "$1=***");
        return sanitized.length() > 500 ? sanitized.substring(0, 500) : sanitized;
    }

    private Map<String, Object> readRequest(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (JsonProcessingException exception) {
            throw BusinessException.badRequest("确认记录请求体格式错误");
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw BusinessException.internalError("确认记录 JSON 序列化失败");
        }
    }

    private AgentToolConfirmationResponse toResponse(AgentToolConfirmation confirmation) {
        return new AgentToolConfirmationResponse(
                confirmation.getConfirmationId(),
                confirmation.getRunId(),
                confirmation.getStepId(),
                confirmation.getToolName(),
                confirmation.getStatus(),
                confirmation.getRequestedBy(),
                confirmation.getConfirmedBy(),
                confirmation.getConfirmedAt(),
                confirmation.getRejectedBy(),
                confirmation.getRejectedAt(),
                confirmation.getExecutedAt(),
                confirmation.getRequestJson(),
                confirmation.getResponseJson(),
                confirmation.getErrorMessage(),
                confirmation.getCreatedAt(),
                confirmation.getUpdatedAt()
        );
    }

    private boolean canManageAll(AuthPrincipal principal) {
        if (principal.roles() == null) {
            return false;
        }
        return principal.roles().stream().anyMatch(role -> {
            String normalized = role == null ? "" : role.strip();
            return RoleCodes.ADMINISTRATOR.equals(normalized);
        });
    }

    private String firstRole(AuthPrincipal principal) {
        if (principal.roles() == null || principal.roles().isEmpty()) {
            return null;
        }
        return principal.roles().get(0);
    }

    private String generateConfirmationId() {
        return "confirm-" + LocalDateTime.now().format(CONFIRMATION_ID_TIME_FORMAT) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toLowerCase(Locale.ROOT);
    }
}
