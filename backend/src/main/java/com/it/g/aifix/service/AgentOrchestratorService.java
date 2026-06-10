package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.agent.tool.AgentTool;
import com.it.g.aifix.agent.tool.AgentToolContext;
import com.it.g.aifix.agent.tool.AgentToolDescriptor;
import com.it.g.aifix.agent.tool.AgentToolRegistry;
import com.it.g.aifix.agent.tool.AgentToolResult;
import com.it.g.aifix.agent.tool.DeviceLookupAgentTool;
import com.it.g.aifix.agent.tool.KnowledgeSearchAgentTool;
import com.it.g.aifix.agent.tool.SopLookupAgentTool;
import com.it.g.aifix.agent.tool.WorkOrderSubmitAgentTool;
import com.it.g.aifix.common.ApiErrorCode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.AgentRunCreateRequest;
import com.it.g.aifix.dto.AgentRunDetailResponse;
import com.it.g.aifix.dto.AgentRunStartResponse;
import com.it.g.aifix.entity.AgentRun;
import com.it.g.aifix.entity.AgentRunStep;
import com.it.g.aifix.entity.ChatSession;
import com.it.g.aifix.mapper.AgentRunMapper;
import com.it.g.aifix.mapper.AgentRunStepMapper;
import com.it.g.aifix.mapper.ChatSessionMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.model.LanguageModelService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.it.g.aifix.service.PromptTemplateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.regex.Pattern;

@Service
public class AgentOrchestratorService {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestratorService.class);
    private static final String AGENT_TYPE_WORK_ORDER_DRAFT = "WORK_ORDER_DRAFT";
    private static final String STATUS_CREATED = "CREATED";
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_SUCCESS = "SUCCESS";
    private static final String STATUS_FAILED = "FAILED";
    private static final String STATUS_WAITING_CONFIRMATION = "WAITING_CONFIRMATION";
    private static final String STATUS_SUCCEEDED = "SUCCEEDED";
    private static final String STATUS_PARTIAL_SUCCESS = "PARTIAL_SUCCESS";
    private static final String SESSION_MODE_CHAT = "CHAT";
    private static final String SESSION_STATUS_ACTIVE = "ACTIVE";
    private static final String SESSION_SOURCE_AGENT = "AGENT";
    private static final int MAX_ERROR_LENGTH = 500;
    private static final int MAX_DYNAMIC_PLAN_STEPS = 10;
    private static final DateTimeFormatter RUN_ID_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(?i)(api[-_ ]?key|access[-_ ]?token|authorization|bearer|password|secret)\\s*[:=]\\s*[^\\s,;]+"
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern TEAM_PATTERN = Pattern.compile("(?:责任班组|处理班组|维修班组|班组|team)[:：\\s]*([^,，。；;\\s]+(?:\\s*[^,，。；;\\s]+)?)", Pattern.CASE_INSENSITIVE);

    private final AgentRunMapper agentRunMapper;
    private final AgentRunStepMapper agentRunStepMapper;
    private final ChatSessionMapper chatSessionMapper;
    private final AgentToolRegistry agentToolRegistry;
    private final AgentToolConfirmationService agentToolConfirmationService;
    private final LanguageModelService languageModelService;
    private final ObjectMapper objectMapper;
    private final Executor agentRunExecutor;
    private final Set<String> validToolNames;
    private final PromptTemplateService promptTemplateService;

    @Autowired
    public AgentOrchestratorService(
            AgentRunMapper agentRunMapper,
            AgentRunStepMapper agentRunStepMapper,
            ChatSessionMapper chatSessionMapper,
            AgentToolRegistry agentToolRegistry,
            AgentToolConfirmationService agentToolConfirmationService,
            LanguageModelService languageModelService,
            ObjectMapper objectMapper,
            PromptTemplateService promptTemplateService
    ) {
        this(agentRunMapper, agentRunStepMapper, chatSessionMapper, agentToolRegistry, agentToolConfirmationService, languageModelService, objectMapper, ForkJoinPool.commonPool(), promptTemplateService);
    }

    AgentOrchestratorService(
            AgentRunMapper agentRunMapper,
            AgentRunStepMapper agentRunStepMapper,
            ChatSessionMapper chatSessionMapper,
            AgentToolRegistry agentToolRegistry,
            AgentToolConfirmationService agentToolConfirmationService,
            LanguageModelService languageModelService,
            ObjectMapper objectMapper,
            Executor agentRunExecutor,
            PromptTemplateService promptTemplateService
    ) {
        this.agentRunMapper = agentRunMapper;
        this.agentRunStepMapper = agentRunStepMapper;
        this.chatSessionMapper = chatSessionMapper;
        this.agentToolRegistry = agentToolRegistry;
        this.agentToolConfirmationService = agentToolConfirmationService;
        this.languageModelService = languageModelService;
        this.objectMapper = objectMapper;
        this.agentRunExecutor = agentRunExecutor == null ? ForkJoinPool.commonPool() : agentRunExecutor;
        this.promptTemplateService = promptTemplateService;
        this.validToolNames = agentToolRegistry.listTools().stream()
                .map(AgentToolDescriptor::name)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public AgentRunStartResponse createRun(AgentRunCreateRequest request) {
        AuthPrincipal principal = UserContextHolder.get();
        String role = principal.roles() == null || principal.roles().isEmpty() ? null : principal.roles().get(0);
        return createRun(request, principal.userId(), role);
    }

    public AgentRunStartResponse createRun(AgentRunCreateRequest request, Long userId, String role) {
        return createRun(request, userId, role, null);
    }

    public AgentRunStartResponse startRunAsync(AgentRunCreateRequest request) {
        AuthPrincipal principal = UserContextHolder.get();
        String role = firstRole(principal);
        RunExecutionState state = initializeRun(request, principal.userId());
        CompletableFuture.runAsync(() -> {
            UserContextHolder.set(principal);
            try {
                executeRun(state, principal.userId(), role, null);
            } finally {
                UserContextHolder.clear();
            }
        }, agentRunExecutor);
        return new AgentRunStartResponse(state.runId(), STATUS_CREATED, false, null);
    }

    public void streamNewRun(AgentRunCreateRequest request, AgentRunEventSink sink) {
        AuthPrincipal principal = UserContextHolder.get();
        String role = firstRole(principal);
        RunExecutionState state = initializeRun(request, principal.userId());
        emitRun(sink, state.run());
        CompletableFuture.runAsync(() -> {
            UserContextHolder.set(principal);
            try {
                executeRun(state, principal.userId(), role, sink);
            } finally {
                UserContextHolder.clear();
                complete(sink);
            }
        }, agentRunExecutor);
    }

    public void streamExistingRun(String runId, AgentRunEventSink sink) {
        AuthPrincipal principal = UserContextHolder.get();
        String normalizedRunId = normalizeRunId(runId);
        AgentRun initialRun = loadRun(normalizedRunId);
        ensureRunOwner(initialRun, principal);
        CompletableFuture.runAsync(() -> {
            UserContextHolder.set(principal);
            try {
                streamPersistedRun(normalizedRunId, principal, sink);
            } finally {
                UserContextHolder.clear();
                complete(sink);
            }
        }, agentRunExecutor);
    }

    private AgentRunStartResponse createRun(AgentRunCreateRequest request, Long userId, String role, AgentRunEventSink sink) {
        RunExecutionState state = initializeRun(request, userId);
        return executeRun(state, userId, role, sink);
    }

    private RunExecutionState initializeRun(AgentRunCreateRequest request, Long userId) {
        if (userId == null) {
            throw BusinessException.unauthorized("用户未登录");
        }
        AgentRunCreateRequest normalized = request == null
                ? new AgentRunCreateRequest(null, null, null, null, null, List.of(), Map.of())
                : request;
        String runId = generateRunId();
        AgentRun run = insertRun(runId, normalized, userId);
        List<PlannedStep> plan = dynamicPlan(normalized);
        String planType = detectPlanType(plan);
        List<AgentRunStep> steps = insertPlannedSteps(runId, plan);
        return new RunExecutionState(runId, normalized, run, plan, steps, planType);
    }

    private AgentRunStartResponse executeRun(RunExecutionState state, Long userId, String role, AgentRunEventSink sink) {
        AgentRun run = state.run();
        AgentRunCreateRequest normalized = state.request();
        List<PlannedStep> plan = state.plan();
        List<AgentRunStep> steps = state.steps();
        updateRunStatus(run, STATUS_RUNNING, null, null, null);
        emitRun(sink, run);
        AgentToolContext context = new AgentToolContext(
                userId,
                role,
                run.getConversationId(),
                state.runId(),
                UUID.randomUUID().toString(),
                Map.of("agentType", AGENT_TYPE_WORK_ORDER_DRAFT)
        );

        List<StepExecution> executions = new ArrayList<>();
        try {
            for (int i = 0; i < plan.size(); i++) {
                PlannedStep plannedStep = plan.get(i);
                AgentRunStep step = steps.get(i);
                executions.add(executeStep(context, normalized, step, plannedStep, executions, sink));
            }
            Map<String, Object> output = buildFinalOutput(state.runId(), normalized, executions, state.planType());
            boolean degraded = executions.stream().anyMatch(execution -> !execution.success());
            boolean waitingConfirmation = executions.stream().anyMatch(StepExecution::confirmationRequired);
            String status = waitingConfirmation ? STATUS_WAITING_CONFIRMATION : (degraded ? STATUS_PARTIAL_SUCCESS : STATUS_SUCCEEDED);
            String outputJson = writeJson(output);
            updateRunStatus(run, status, outputJson, firstError(executions), waitingConfirmation ? null : LocalDateTime.now());
            emitDone(sink, run);
            return new AgentRunStartResponse(state.runId(), status, degraded, outputJson);
        } catch (Exception exception) {
            String error = sanitizeError(exception.getMessage());
            updateRunStatus(run, STATUS_FAILED, null, error, LocalDateTime.now());
            emitError(sink, run.getRunId(), error);
            if (sink != null) {
                return new AgentRunStartResponse(state.runId(), STATUS_FAILED, true, null);
            }
            throw BusinessException.internalError(error);
        }
    }

    public AgentRunDetailResponse getRunDetail(String runId) {
        AgentRun run = loadRun(normalizeRunId(runId));
        return buildRunDetail(run);
    }

    public AgentRunDetailResponse getRunDetailForCurrentUser(String runId) {
        AuthPrincipal principal = UserContextHolder.get();
        AgentRun run = loadRun(normalizeRunId(runId));
        ensureRunOwner(run, principal);
        return buildRunDetail(run);
    }

    private AgentRunDetailResponse buildRunDetail(AgentRun run) {
        List<AgentRunStep> steps = agentRunStepMapper.selectList(new LambdaQueryWrapper<AgentRunStep>()
                .eq(AgentRunStep::getRunId, run.getRunId())
                .eq(AgentRunStep::getDeleted, 0)
                .orderByAsc(AgentRunStep::getStepIndex));
        return new AgentRunDetailResponse(
                run.getRunId(),
                run.getConversationId(),
                run.getUserId(),
                run.getAgentType(),
                run.getStatus(),
                run.getInputJson(),
                run.getOutputJson(),
                run.getErrorMessage(),
                run.getStartedAt(),
                run.getFinishedAt(),
                steps == null ? List.of() : steps.stream().map(this::toStepDetail).toList()
        );
    }

    private AgentRun insertRun(String runId, AgentRunCreateRequest request, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        String conversationId = ensureAgentConversation(request.conversationId(), userId, normalizedQuery(request), now);
        AgentRun run = new AgentRun();
        run.setRunId(runId);
        run.setConversationId(conversationId);
        run.setUserId(userId);
        run.setAgentType(AGENT_TYPE_WORK_ORDER_DRAFT);
        run.setStatus(STATUS_CREATED);
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("conversationId", nullToEmpty(conversationId));
        input.put("query", normalizedQuery(request));
        input.put("deviceId", request.deviceId());
        input.put("deviceModel", nullToEmpty(request.deviceModel()));
        input.put("inspectionLevel", normalizedInspectionLevel(request));
        input.put("selectedMessageIds", request.selectedMessageIds() == null ? List.of() : request.selectedMessageIds());
        input.put("metadata", request.metadata() == null ? Map.of() : request.metadata());
        run.setInputJson(writeJson(input));
        run.setCreatedAt(now);
        run.setUpdatedAt(now);
        run.setDeleted(0);
        agentRunMapper.insert(run);
        return run;
    }

    private String ensureAgentConversation(String requestedConversationId, Long userId, String query, LocalDateTime now) {
        if (userId == null) {
            throw BusinessException.unauthorized("用户未登录");
        }
        String conversationId = normalizeConversationId(requestedConversationId);
        ChatSession existing = chatSessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getConversationId, conversationId)
                .eq(ChatSession::getDeleted, 0)
                .last("LIMIT 1"));
        if (existing != null) {
            if (!Objects.equals(existing.getUserId(), userId)) {
                throw BusinessException.forbidden("无权访问该会话");
            }
            return existing.getConversationId();
        }

        ChatSession created = new ChatSession();
        created.setConversationId(conversationId);
        created.setUserId(userId);
        created.setTitle(buildConversationTitle(query));
        created.setMode(SESSION_MODE_CHAT);
        created.setStatus(SESSION_STATUS_ACTIVE);
        created.setSource(SESSION_SOURCE_AGENT);
        created.setCreatedAt(now);
        created.setUpdatedAt(now);
        created.setDeleted(0);
        chatSessionMapper.insert(created);
        return conversationId;
    }

    private String normalizeConversationId(String requestedConversationId) {
        if (requestedConversationId == null || requestedConversationId.isBlank()) {
            return generateConversationId();
        }
        String normalized = requestedConversationId.strip();
        if ("mvp-chat".equalsIgnoreCase(normalized) || "default".equalsIgnoreCase(normalized)) {
            return generateConversationId();
        }
        return normalized;
    }

    private List<PlannedStep> fixedPlan(AgentRunCreateRequest request) {
        return List.of(
                new PlannedStep(1, "TOOL_CALL", KnowledgeSearchAgentTool.TOOL_NAME, knowledgeInput(request)),
                new PlannedStep(2, "TOOL_CALL", DeviceLookupAgentTool.TOOL_NAME, deviceInput(request)),
                new PlannedStep(3, "TOOL_CALL", SopLookupAgentTool.TOOL_NAME, sopInput(request, null)),
                new PlannedStep(4, "TOOL_CALL", WorkOrderSubmitAgentTool.TOOL_NAME, workOrderSubmitInput(request, null)),
                new PlannedStep(5, "RESULT_SUMMARY", null, Map.of("source", "fixed_backend_plan"))
        );
    }

    private List<PlannedStep> dynamicPlan(AgentRunCreateRequest request) {
        try {
            String query = normalizedQuery(request);
            String deviceModel = firstNotBlank(request.deviceModel(), "");
            String planPrompt = renderPlanningPrompt(query, deviceModel);
            String llmResponse = languageModelService.chat(null, planPrompt);
            if (llmResponse == null || llmResponse.isBlank()) {
                log.warn("动态规划返回空响应，降级为固定计划");
                return fixedPlan(request);
            }
            List<PlannedStep> toolSteps = ensureSubmitStepForWorkOrderIntent(parsePlanFromLlm(request, llmResponse), request);
            if (toolSteps.isEmpty()) {
                log.warn("动态规划未解析出有效工具步骤，降级为固定计划");
                return fixedPlan(request);
            }
            List<PlannedStep> fullPlan = new ArrayList<>(toolSteps);
            fullPlan.add(new PlannedStep(toolSteps.size() + 1, "RESULT_SUMMARY", null, Map.of("source", "dynamic_llm_plan")));
            return fullPlan;
        } catch (Exception e) {
            log.warn("动态规划失败，降级为固定计划: {}", e.getMessage());
            return fixedPlan(request);
        }
    }

    private String renderPlanningPrompt(String query, String deviceModel) {
        List<AgentToolDescriptor> toolDescriptors = agentToolRegistry.listTools();
        StringBuilder toolList = new StringBuilder();
        int index = 1;
        for (AgentToolDescriptor descriptor : toolDescriptors) {
            toolList.append(index++).append(". ").append(descriptor.name())
                    .append(" — ").append(descriptor.description());
            if (descriptor.requiresConfirmation()) {
                toolList.append("（需要人工确认）");
            }
            toolList.append("\n");
        }
        return "你是一个设备维修助手的规划器。根据用户的请求，从以下可用工具中选择需要执行的工具，并决定执行顺序。\n\n" +
                "可用工具：\n" + toolList + "\n" +
                "规则：\n" +
                "- 如果用户只是问问题，knowledge_search + device_lookup + sop_lookup 即可\n" +
                "- 如果用户明确要开单或提交工单，才包含 work_order_submit\n" +
                "- 如果用户的问题很简单（如问候语），只返回 knowledge_search\n" +
                "- 输出一个 JSON 数组，每个元素包含 tool 和 reason 两个字段\n" +
                "- 只输出 JSON 数组，不要有其他文字\n\n" +
                "示例输出：\n" +
                "[{\"tool\":\"knowledge_search\",\"reason\":\"需要检索相关维修知识\"}]\n\n" +
                "用户请求：" + query + "\n" +
                "设备型号：" + (deviceModel == null || deviceModel.isBlank() ? "未指定" : deviceModel);
    }

    private List<PlannedStep> parsePlanFromLlm(AgentRunCreateRequest request, String llmResponse) {
        String json = extractJsonArray(llmResponse);
        if (json == null) {
            return List.of();
        }
        try {
            List<Map<String, Object>> items = objectMapper.readValue(json, new TypeReference<>() {});
            if (items == null || items.isEmpty()) {
                return List.of();
            }
            List<PlannedStep> steps = new ArrayList<>();
            int stepIndex = 1;
            for (Map<String, Object> item : items) {
                if (steps.size() >= MAX_DYNAMIC_PLAN_STEPS) {
                    break;
                }
                String toolName = item.get("tool") == null ? null : String.valueOf(item.get("tool")).strip();
                if (toolName == null || toolName.isBlank()) {
                    continue;
                }
                if (!validToolNames.contains(toolName)) {
                    log.warn("LLM 规划选择了未知工具 '{}'，已跳过", toolName);
                    continue;
                }
                Map<String, Object> input = buildInputForTool(toolName, request);
                steps.add(new PlannedStep(stepIndex++, "TOOL_CALL", toolName, input));
            }
            return steps;
        } catch (Exception e) {
            log.warn("解析 LLM 规划 JSON 失败: {}", e.getMessage());
            return List.of();
        }
    }

    private List<PlannedStep> ensureSubmitStepForWorkOrderIntent(List<PlannedStep> steps, AgentRunCreateRequest request) {
        if (!requiresWorkOrderSubmit(request) || containsTool(steps, WorkOrderSubmitAgentTool.TOOL_NAME)) {
            return steps;
        }
        List<PlannedStep> corrected = new ArrayList<>(steps);
        corrected.add(new PlannedStep(corrected.size() + 1, "TOOL_CALL", WorkOrderSubmitAgentTool.TOOL_NAME, workOrderSubmitInput(request, null)));
        return corrected;
    }

    private boolean requiresWorkOrderSubmit(AgentRunCreateRequest request) {
        return containsAny(
                normalizedQuery(request),
                "\u5de5\u5355",
                "\u5f00\u5355",
                "\u6d3e\u5355",
                "\u62a5\u4fee\u5355",
                "work order",
                "ticket"
        );
    }

    private boolean containsTool(List<PlannedStep> steps, String toolName) {
        if (steps == null || toolName == null) {
            return false;
        }
        return steps.stream().anyMatch(step -> toolName.equals(step.toolName()));
    }

    private String extractJsonArray(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.strip();
        int start = trimmed.indexOf('[');
        int end = trimmed.lastIndexOf(']');
        if (start < 0 || end < 0 || end <= start) {
            return null;
        }
        return trimmed.substring(start, end + 1);
    }

    private Map<String, Object> buildInputForTool(String toolName, AgentRunCreateRequest request) {
        return switch (toolName) {
            case KnowledgeSearchAgentTool.TOOL_NAME -> knowledgeInput(request);
            case DeviceLookupAgentTool.TOOL_NAME -> deviceInput(request);
            case SopLookupAgentTool.TOOL_NAME -> sopInput(request, null);
            case WorkOrderSubmitAgentTool.TOOL_NAME -> workOrderSubmitInput(request, null);
            default -> Map.of();
        };
    }

    private String detectPlanType(List<PlannedStep> plan) {
        for (PlannedStep step : plan) {
            if ("RESULT_SUMMARY".equals(step.stepType()) && step.request() != null) {
                Object source = step.request().get("source");
                if ("dynamic_llm_plan".equals(source)) {
                    return "dynamic_llm_plan";
                }
            }
        }
        return "fixed_backend_plan";
    }

    private List<AgentRunStep> insertPlannedSteps(String runId, List<PlannedStep> plan) {
        LocalDateTime now = LocalDateTime.now();
        List<AgentRunStep> steps = new ArrayList<>();
        for (PlannedStep plannedStep : plan) {
            AgentRunStep step = new AgentRunStep();
            step.setRunId(runId);
            step.setStepIndex(plannedStep.stepIndex());
            step.setStepType(plannedStep.stepType());
            step.setToolName(plannedStep.toolName());
            step.setStatus(STATUS_CREATED);
            step.setRequestJson(writeJson(plannedStep.request()));
            step.setCreatedAt(now);
            step.setUpdatedAt(now);
            step.setDeleted(0);
            agentRunStepMapper.insert(step);
            steps.add(step);
        }
        return steps;
    }

    private StepExecution executeStep(
            AgentToolContext context,
            AgentRunCreateRequest request,
            AgentRunStep step,
            PlannedStep plannedStep,
            List<StepExecution> previousExecutions,
            AgentRunEventSink sink
    ) {
        markStepRunning(step);
        emitStep(sink, "step_started", step);
        if (plannedStep.toolName() == null) {
            Map<String, Object> summary = buildSummaryStepOutput(request, previousExecutions);
            markStepSuccess(step, summary);
            emitStep(sink, "step_finished", step);
            return new StepExecution(plannedStep, true, summary, null, false);
        }

        Map<String, Object> input;
        if (plannedStep.toolName().equals(SopLookupAgentTool.TOOL_NAME)) {
            input = sopInput(request, findDeviceModel(previousExecutions));
        } else if (plannedStep.toolName().equals(WorkOrderSubmitAgentTool.TOOL_NAME)) {
            input = workOrderSubmitInput(request, findDeviceModel(previousExecutions));
        } else {
            input = plannedStep.request();
        }
        step.setRequestJson(writeJson(input));
        agentRunStepMapper.updateById(step);

        try {
            AgentToolResult result = agentToolRegistry.getTool(plannedStep.toolName())
                    .filter(AgentTool::requiresConfirmation)
                    .map(tool -> agentToolConfirmationService.createPendingConfirmation(tool.name(), context, input, step))
                    .orElseGet(() -> agentToolRegistry.execute(plannedStep.toolName(), context, input));
            if (result.success()) {
                if (!result.confirmationRequired()) {
                    markStepSuccess(step, result);
                }
                emitStep(sink, "step_finished", step);
                if (result.confirmationRequired()) {
                    emitConfirmationRequired(sink, step, result);
                }
                return new StepExecution(plannedStep, true, result, null, result.confirmationRequired());
            }
            String error = sanitizeError(result.message());
            Map<String, Object> failure = Map.of(
                    "toolName", plannedStep.toolName(),
                    "success", false,
                    "confirmationRequired", false,
                    "code", result.code() == null ? ApiErrorCode.INTERNAL_SERVER_ERROR.getCode() : result.code(),
                    "message", error
            );
            markStepFailed(step, failure, error);
            emitStep(sink, "step_finished", step);
            return new StepExecution(plannedStep, false, failure, error, false);
        } catch (Exception exception) {
            String error = sanitizeError(exception.getMessage());
            Map<String, Object> failure = Map.of(
                    "toolName", plannedStep.toolName(),
                    "success", false,
                    "code", ApiErrorCode.INTERNAL_SERVER_ERROR.getCode(),
                    "message", error
            );
            markStepFailed(step, failure, error);
            emitStep(sink, "step_finished", step);
            return new StepExecution(plannedStep, false, failure, error, false);
        }
    }

    private void markStepRunning(AgentRunStep step) {
        LocalDateTime now = LocalDateTime.now();
        step.setStatus(STATUS_RUNNING);
        step.setStartedAt(now);
        step.setUpdatedAt(now);
        agentRunStepMapper.updateById(step);
    }

    private void markStepSuccess(AgentRunStep step, Object response) {
        LocalDateTime now = LocalDateTime.now();
        step.setStatus(STATUS_SUCCESS);
        step.setResponseJson(writeJson(response));
        step.setErrorMessage(null);
        step.setFinishedAt(now);
        step.setUpdatedAt(now);
        agentRunStepMapper.updateById(step);
    }

    private void markStepFailed(AgentRunStep step, Object response, String error) {
        LocalDateTime now = LocalDateTime.now();
        step.setStatus(STATUS_FAILED);
        step.setResponseJson(writeJson(response));
        step.setErrorMessage(error);
        step.setFinishedAt(now);
        step.setUpdatedAt(now);
        agentRunStepMapper.updateById(step);
    }

    private void updateRunStatus(AgentRun run, String status, String outputJson, String errorMessage, LocalDateTime finishedAt) {
        LocalDateTime now = LocalDateTime.now();
        run.setStatus(status);
        if (STATUS_RUNNING.equals(status)) {
            run.setStartedAt(now);
        }
        if (outputJson != null) {
            run.setOutputJson(outputJson);
        }
        run.setErrorMessage(errorMessage);
        run.setFinishedAt(finishedAt);
        run.setUpdatedAt(now);
        agentRunMapper.updateById(run);
    }

    private Map<String, Object> knowledgeInput(AgentRunCreateRequest request) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("query", normalizedQuery(request));
        if (request.deviceId() != null) {
            input.put("deviceId", request.deviceId());
        }
        input.put("textTopK", 5);
        input.put("imageTopK", 3);
        return input;
    }

    private Map<String, Object> deviceInput(AgentRunCreateRequest request) {
        Map<String, Object> input = new LinkedHashMap<>();
        if (request.deviceId() != null) {
            input.put("deviceId", request.deviceId());
        } else {
            input.put("keyword", firstNotBlank(request.deviceModel(), request.query(), "设备"));
            input.put("limit", 5);
        }
        return input;
    }

    private Map<String, Object> sopInput(AgentRunCreateRequest request, String discoveredDeviceModel) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("deviceModel", firstNotBlank(request.deviceModel(), discoveredDeviceModel, ""));
        input.put("inspectionLevel", normalizedInspectionLevel(request));
        return input;
    }

    private Map<String, Object> workOrderSubmitInput(AgentRunCreateRequest request, String discoveredDeviceModel) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("deviceId", request.deviceId());
        input.put("deviceModel", firstNotBlank(request.deviceModel(), discoveredDeviceModel, ""));
        input.put("faultPhenomenon", normalizedQuery(request));
        input.put("aiJudgement", promptTemplateService.renderOrDefault("agent_judgement", null, "Agent 已完成知识、设备和 SOP 查询，请人工确认后提交正式工单。"));
        input.put("priority", resolveWorkOrderPriority(request));
        String team = resolveWorkOrderTeam(request);
        if (team != null) {
            input.put("team", team);
            input.put("contact", team);
        }
        input.put("source", "AI Agent 待确认提交");
        input.put("metadata", Map.of(
                "conversationId", nullToEmpty(request.conversationId()),
                "selectedMessageIds", request.selectedMessageIds() == null ? List.of() : request.selectedMessageIds()
        ));
        return input;
    }

    private Map<String, Object> buildSummaryStepOutput(AgentRunCreateRequest request, List<StepExecution> executions) {
        List<Map<String, Object>> stepStatuses = executions.stream()
                .map(execution -> Map.<String, Object>of(
                        "stepIndex", execution.plannedStep().stepIndex(),
                        "toolName", nullToEmpty(execution.plannedStep().toolName()),
                        "success", execution.success(),
                        "error", nullToEmpty(execution.errorMessage())
                ))
                .toList();
        return Map.of(
                "query", normalizedQuery(request),
                "degraded", executions.stream().anyMatch(execution -> !execution.success()),
                "stepStatuses", stepStatuses
        );
    }

    private Map<String, Object> buildFinalOutput(String runId, AgentRunCreateRequest request, List<StepExecution> executions, String planType) {
        boolean degraded = executions.stream().anyMatch(execution -> !execution.success());
        List<String> warnings = executions.stream()
                .filter(execution -> !execution.success())
                .map(execution -> execution.plannedStep().toolName() + ": " + execution.errorMessage())
                .toList();
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("runId", runId);
        output.put("agentType", AGENT_TYPE_WORK_ORDER_DRAFT);
        output.put("planType", planType == null ? "fixed_backend_plan" : planType);
        output.put("degraded", degraded);
        output.put("warnings", warnings);
        output.put("query", normalizedQuery(request));
        output.put("deviceId", request.deviceId());
        output.put("deviceModel", firstNotBlank(request.deviceModel(), findDeviceModel(executions), ""));
        output.put("inspectionLevel", normalizedInspectionLevel(request));
        output.put("toolResults", executions.stream()
                .filter(execution -> execution.plannedStep().toolName() != null)
                .map(this::toToolResultSummary)
                .toList());
        output.put("pendingConfirmations", executions.stream()
                .filter(StepExecution::confirmationRequired)
                .map(execution -> extractData(execution.response()))
                .toList());
        output.put("summary", buildDynamicSummary(request, executions, degraded));
        return output;
    }

    private String buildDynamicSummary(AgentRunCreateRequest request, List<StepExecution> executions, boolean degraded) {
        StringBuilder summary = new StringBuilder();
        String query = normalizedQuery(request);
        
        // 统计执行结果
        long successCount = executions.stream().filter(StepExecution::success).count();
        long failCount = executions.stream().filter(e -> !e.success()).count();
        boolean hasKnowledge = executions.stream()
                .filter(e -> "knowledge_search".equals(e.plannedStep().toolName()))
                .anyMatch(this::hasKnowledgeEvidence);
        
        // 根据查询内容和执行结果生成摘要
        if (query != null && !query.isBlank()) {
            summary.append("针对您的问题「").append(query).append("」，");
        }
        
        summary.append("Agent已完成智能分析。");
        
        // 描述执行情况
        if (successCount > 0) {
            summary.append("成功执行了").append(successCount).append("个工具");
            if (failCount > 0) {
                summary.append("，").append(failCount).append("个工具执行失败");
            }
            summary.append("。");
        }
        
        // 描述知识库检索结果
        if (hasKnowledge) {
            summary.append("已从知识库找到相关证据，建议参考知识库内容进行检修。");
        } else {
            summary.append("未在知识库中找到直接匹配的证据，建议结合现场情况和设备手册进行判断。");
        }
        
        // 如果有待确认的操作
        boolean hasPendingConfirmations = executions.stream().anyMatch(StepExecution::confirmationRequired);
        if (hasPendingConfirmations) {
            summary.append("有工具执行待确认，请复核后确认执行。");
        }
        
        // 如果执行成功且无待确认操作
        if (!degraded && !hasPendingConfirmations) {
            summary.append("检修方案已生成，请复核后提交工单。");
        }
        
        return summary.toString();
    }

    private Map<String, Object> toToolResultSummary(StepExecution execution) {
        return Map.of(
                "stepIndex", execution.plannedStep().stepIndex(),
                "toolName", execution.plannedStep().toolName(),
                "success", execution.success(),
                "error", nullToEmpty(execution.errorMessage()),
                "data", extractData(execution.response())
        );
    }

    private Object extractData(Object response) {
        if (response instanceof AgentToolResult result) {
            return result.data() == null ? Map.of() : result.data();
        }
        if (response instanceof Map<?, ?> map) {
            return map;
        }
        return response == null ? Map.of() : response;
    }

    private String findDeviceModel(List<StepExecution> executions) {
        for (StepExecution execution : executions) {
            if (!DeviceLookupAgentTool.TOOL_NAME.equals(execution.plannedStep().toolName()) || !execution.success()) {
                continue;
            }
            Object data = extractData(execution.response());
            String model = findStringDeep(data, "deviceModel");
            if (model != null) {
                return model;
            }
        }
        return null;
    }

    private boolean hasKnowledgeEvidence(StepExecution execution) {
        if (!execution.success() || !(execution.response() instanceof AgentToolResult result)) {
            return false;
        }
        return Boolean.TRUE.equals(findBooleanDeep(result.data(), "hasEvidence"));
    }

    @SuppressWarnings("unchecked")
    private String findStringDeep(Object value, String key) {
        if (value == null) {
            return null;
        }
        Object converted = value;
        if (!(value instanceof Map<?, ?>) && !(value instanceof Iterable<?>)) {
            converted = objectMapper.convertValue(value, Object.class);
        }
        if (converted instanceof Map<?, ?> map) {
            Object direct = map.get(key);
            if (direct != null && !String.valueOf(direct).isBlank()) {
                return String.valueOf(direct);
            }
            for (Object child : map.values()) {
                String found = findStringDeep(child, key);
                if (found != null) {
                    return found;
                }
            }
        }
        if (converted instanceof Iterable<?> values) {
            for (Object child : values) {
                String found = findStringDeep(child, key);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private Boolean findBooleanDeep(Object value, String key) {
        if (value == null) {
            return null;
        }
        Object converted = value;
        if (!(value instanceof Map<?, ?>) && !(value instanceof Iterable<?>)) {
            converted = objectMapper.convertValue(value, Object.class);
        }
        if (converted instanceof Map<?, ?> map) {
            Object direct = map.get(key);
            if (direct instanceof Boolean bool) {
                return bool;
            }
            if (direct != null) {
                return Boolean.valueOf(String.valueOf(direct));
            }
            for (Object child : map.values()) {
                Boolean found = findBooleanDeep(child, key);
                if (found != null) {
                    return found;
                }
            }
        }
        if (converted instanceof Iterable<?> values) {
            for (Object child : values) {
                Boolean found = findBooleanDeep(child, key);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private String firstError(List<StepExecution> executions) {
        return executions.stream()
                .filter(execution -> !execution.success())
                .map(StepExecution::errorMessage)
                .findFirst()
                .orElse(null);
    }

    private AgentRunDetailResponse.AgentRunStepDetail toStepDetail(AgentRunStep step) {
        return new AgentRunDetailResponse.AgentRunStepDetail(
                step.getStepIndex(),
                step.getStepType(),
                step.getToolName(),
                step.getStatus(),
                step.getRequestJson(),
                step.getResponseJson(),
                step.getErrorMessage(),
                step.getStartedAt(),
                step.getFinishedAt()
        );
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw BusinessException.internalError("Agent 运行数据序列化失败");
        }
    }

    private void streamPersistedRun(String runId, AuthPrincipal principal, AgentRunEventSink sink) {
        long deadline = System.currentTimeMillis() + 60_000L;
        String lastRunStatus = null;
        Map<Integer, String> lastStepStatus = new HashMap<>();
        while (System.currentTimeMillis() <= deadline) {
            AgentRun run = loadRun(runId);
            ensureRunOwner(run, principal);
            if (!run.getStatus().equals(lastRunStatus)) {
                emitRun(sink, run);
                lastRunStatus = run.getStatus();
            }
            List<AgentRunStep> steps = agentRunStepMapper.selectList(new LambdaQueryWrapper<AgentRunStep>()
                    .eq(AgentRunStep::getRunId, runId)
                    .eq(AgentRunStep::getDeleted, 0)
                    .orderByAsc(AgentRunStep::getStepIndex));
            if (steps != null) {
                for (AgentRunStep step : steps) {
                    String previous = lastStepStatus.get(step.getStepIndex());
                    if (step.getStatus() == null || step.getStatus().equals(previous)) {
                        continue;
                    }
                    if (STATUS_RUNNING.equals(step.getStatus()) || previous == null && step.getStartedAt() != null) {
                        emitStep(sink, "step_started", step);
                    }
                    if (!STATUS_CREATED.equals(step.getStatus()) && !STATUS_RUNNING.equals(step.getStatus())) {
                        emitStep(sink, "step_finished", step);
                        if (STATUS_WAITING_CONFIRMATION.equals(step.getStatus())) {
                            emitConfirmationRequired(sink, step, null);
                        }
                    }
                    lastStepStatus.put(step.getStepIndex(), step.getStatus());
                }
            }
            if (isTerminalRunStatus(run.getStatus())) {
                if (STATUS_FAILED.equals(run.getStatus())) {
                    emitError(sink, run.getRunId(), run.getErrorMessage());
                } else {
                    emitDone(sink, run);
                }
                return;
            }
            sleepQuietly(1000L);
        }
        emitError(sink, runId, "Agent run stream timeout; please query run detail by runId.");
    }

    private AgentRun loadRun(String runId) {
        AgentRun run = agentRunMapper.selectOne(new LambdaQueryWrapper<AgentRun>()
                .eq(AgentRun::getRunId, runId)
                .eq(AgentRun::getDeleted, 0));
        if (run == null) {
            throw BusinessException.badRequest("Agent run 不存在");
        }
        return run;
    }

    private void ensureRunOwner(AgentRun run, AuthPrincipal principal) {
        if (principal == null || principal.userId() == null) {
            throw BusinessException.unauthorized("用户未登录");
        }
        if (run.getUserId() == null || !run.getUserId().equals(principal.userId())) {
            throw BusinessException.forbidden("无权访问该 Agent run");
        }
    }

    private boolean isTerminalRunStatus(String status) {
        return STATUS_WAITING_CONFIRMATION.equals(status)
                || STATUS_SUCCEEDED.equals(status)
                || STATUS_PARTIAL_SUCCESS.equals(status)
                || STATUS_FAILED.equals(status)
                || "CANCELLED".equals(status);
    }

    private void emitRun(AgentRunEventSink sink, AgentRun run) {
        emit(sink, "run", Map.of(
                "runId", run.getRunId(),
                "conversationId", nullToEmpty(run.getConversationId()),
                "agentType", run.getAgentType(),
                "status", run.getStatus(),
                "startedAt", nullToEmpty(run.getStartedAt()),
                "finishedAt", nullToEmpty(run.getFinishedAt())
        ));
    }

    private void emitStep(AgentRunEventSink sink, String eventName, AgentRunStep step) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("runId", step.getRunId());
        payload.put("stepIndex", step.getStepIndex());
        payload.put("stepType", step.getStepType());
        payload.put("toolName", nullToEmpty(step.getToolName()));
        payload.put("status", step.getStatus());
        payload.put("request", readJsonValue(step.getRequestJson()));
        payload.put("response", readJsonValue(step.getResponseJson()));
        payload.put("errorMessage", nullToEmpty(step.getErrorMessage()));
        payload.put("startedAt", nullToEmpty(step.getStartedAt()));
        payload.put("finishedAt", nullToEmpty(step.getFinishedAt()));
        emit(sink, eventName, payload);
    }

    private void emitConfirmationRequired(AgentRunEventSink sink, AgentRunStep step, AgentToolResult result) {
        Object data = result == null ? readJsonValue(step.getResponseJson()) : extractData(result);
        emit(sink, "confirmation_required", Map.of(
                "runId", step.getRunId(),
                "stepIndex", step.getStepIndex(),
                "toolName", nullToEmpty(step.getToolName()),
                "status", STATUS_WAITING_CONFIRMATION,
                "confirmation", data == null ? Map.of() : data
        ));
    }

    private void emitDone(AgentRunEventSink sink, AgentRun run) {
        emit(sink, "done", Map.of(
                "runId", run.getRunId(),
                "status", run.getStatus(),
                "output", readJsonValue(run.getOutputJson()),
                "errorMessage", nullToEmpty(run.getErrorMessage()),
                "finishedAt", nullToEmpty(run.getFinishedAt())
        ));
    }

    private void emitError(AgentRunEventSink sink, String runId, String errorMessage) {
        emit(sink, "error", Map.of(
                "runId", nullToEmpty(runId),
                "status", STATUS_FAILED,
                "error", sanitizeError(errorMessage)
        ));
    }

    private void emit(AgentRunEventSink sink, String eventName, Object payload) {
        if (sink != null) {
            sink.emit(eventName, payload);
        }
    }

    private void complete(AgentRunEventSink sink) {
        if (sink != null) {
            sink.complete();
        }
    }

    private Object readJsonValue(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception exception) {
            return json;
        }
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private String sanitizeError(String message) {
        String result = message == null || message.isBlank()
                ? ApiErrorCode.INTERNAL_SERVER_ERROR.getDefaultMessage()
                : message;
        result = SECRET_PATTERN.matcher(result).replaceAll("$1=***");
        result = PHONE_PATTERN.matcher(result).replaceAll("1**********");
        result = EMAIL_PATTERN.matcher(result).replaceAll("***@***");
        return result.length() <= MAX_ERROR_LENGTH ? result : result.substring(0, MAX_ERROR_LENGTH);
    }

    private String normalizeRunId(String runId) {
        if (runId == null || runId.isBlank()) {
            throw BusinessException.badRequest("runId 不能为空");
        }
        return runId.strip();
    }

    private String generateRunId() {
        return "run-" + LocalDateTime.now().format(RUN_ID_TIME_FORMAT) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toLowerCase(Locale.ROOT);
    }

    private String normalizedQuery(AgentRunCreateRequest request) {
        return firstNotBlank(request.query(), promptTemplateService.renderOrDefault("agent_default_query", null, "请基于当前信息生成维修开单建议。"));
    }

    private String normalizedInspectionLevel(AgentRunCreateRequest request) {
        return firstNotBlank(request.inspectionLevel(), "A");
    }

    private String resolveWorkOrderPriority(AgentRunCreateRequest request) {
        String level = normalizedInspectionLevel(request).toUpperCase(Locale.ROOT);
        String query = normalizedQuery(request);
        if (level.contains("P0") || level.contains("HIGH") || level.contains("URGENT")
                || containsAny(query, "P0", "紧急", "优先级高", "高优先级", "priority high")) {
            return "高";
        }
        if (level.contains("LOW") || containsAny(query, "优先级低", "低优先级", "priority low")) {
            return "低";
        }
        return "中";
    }

    private String resolveWorkOrderTeam(AgentRunCreateRequest request) {
        if (request.metadata() != null) {
            String metadataTeam = firstNotBlank(
                    stringValue(request.metadata().get("team")),
                    stringValue(request.metadata().get("contact")),
                    stringValue(request.metadata().get("handler"))
            );
            if (!metadataTeam.isBlank()) {
                return metadataTeam;
            }
        }
        String query = normalizedQuery(request);
        java.util.regex.Matcher matcher = TEAM_PATTERN.matcher(query);
        if (matcher.find()) {
            String value = matcher.group(1);
            return value == null || value.isBlank() ? null : value.strip();
        }
        return null;
    }

    private boolean containsAny(String value, String... needles) {
        String normalized = value == null ? "" : value.toLowerCase(Locale.ROOT);
        for (String needle : needles) {
            if (needle != null && normalized.contains(needle.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String generateConversationId() {
        return "agent-" + LocalDateTime.now().format(RUN_ID_TIME_FORMAT) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toLowerCase(Locale.ROOT);
    }

    private String buildConversationTitle(String query) {
        String title = firstNotBlank(query, "Agent work order draft");
        return title.length() <= 60 ? title : title.substring(0, 60);
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        return "";
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String nullToEmpty(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String firstRole(AuthPrincipal principal) {
        return principal.roles() == null || principal.roles().isEmpty() ? null : principal.roles().get(0);
    }

    public interface AgentRunEventSink {
        void emit(String eventName, Object payload);

        void complete();
    }

    private record RunExecutionState(
            String runId,
            AgentRunCreateRequest request,
            AgentRun run,
            List<PlannedStep> plan,
            List<AgentRunStep> steps,
            String planType
    ) {
    }

    private record PlannedStep(Integer stepIndex, String stepType, String toolName, Map<String, Object> request) {
    }

    private record StepExecution(
            PlannedStep plannedStep,
            boolean success,
            Object response,
            String errorMessage,
            boolean confirmationRequired
    ) {
    }
}
