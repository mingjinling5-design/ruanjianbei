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
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_EXECUTION_FAILED = "EXECUTION_FAILED";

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

    public AgentToolConfirmationService(
            AgentToolConfirmationMapper confirmationMapper,
            AgentRunMapper agentRunMapper,
            AgentRunStepMapper agentRunStepMapper,
            AgentToolRegistry agentToolRegistry,
            ObjectMapper objectMapper
    ) {
        this.confirmationMapper = confirmationMapper;
        this.agentRunMapper = agentRunMapper;
        this.agentRunStepMapper = agentRunStepMapper;
        this.agentToolRegistry = agentToolRegistry;
        this.objectMapper = objectMapper;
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
        AgentToolContext context = new AgentToolContext(
                principal.userId(),
                firstRole(principal),
                run.getConversationId(),
                run.getRunId(),
                confirmation.getConfirmationId(),
                Map.of("confirmationId", confirmation.getConfirmationId())
        );
        AgentToolResult result = tool.execute(context, readRequest(confirmation.getRequestJson()));

        confirmation.setConfirmedBy(principal.userId());
        confirmation.setConfirmedAt(now);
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
        updateRunStatus(run.getRunId(), result.success() ? RUN_STATUS_SUCCEEDED : RUN_STATUS_FAILED,
                result.success() ? null : result.message());
        return toResponse(confirmation);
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
            return RoleCodes.ADMINISTRATOR.equalsIgnoreCase(normalized)
                    || "ADMIN".equalsIgnoreCase(normalized)
                    || "admin".equalsIgnoreCase(normalized)
                    || RoleCodes.REVIEWER.equalsIgnoreCase(normalized)
                    || "reviewer".equalsIgnoreCase(normalized);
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
