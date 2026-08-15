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
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.entity.AgentRun;
import com.it.g.aifix.entity.AgentRunStep;
import com.it.g.aifix.mapper.AgentRunMapper;
import com.it.g.aifix.mapper.AgentRunStepMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.model.LanguageModelService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.it.g.aifix.service.PromptTemplateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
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
    private static final int MAX_ERROR_LENGTH = 500;
    private static final int MAX_DYNAMIC_PLAN_STEPS = 10;
    private static final long DEFAULT_STREAM_TIMEOUT_SECONDS = 300L;
    private static final long DEFAULT_STREAM_POLL_INTERVAL_MILLIS = 1000L;
    private static final int DEFAULT_MAX_ACTIVE_RUNS_PER_USER = 3;
    private static final DateTimeFormatter RUN_ID_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(?i)(api[-_ ]?key|access[-_ ]?token|authorization|bearer|password|secret)\\s*[:=]\\s*[^\\s,;]+"
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private final AgentRunMapper agentRunMapper;
    private final AgentRunStepMapper agentRunStepMapper;
    private final AgentToolRegistry agentToolRegistry;
    private final AgentToolConfirmationService agentToolConfirmationService;
    private final LanguageModelService languageModelService;
    private final ObjectMapper objectMapper;
    private final Executor agentRunExecutor;
    private final Set<String> validToolNames;
    private final PromptTemplateService promptTemplateService;
    private final long streamTimeoutMillis;
    private final long streamPollIntervalMillis;
    private final int maxActiveRunsPerUser;

    @Autowired
    public AgentOrchestratorService(
            AgentRunMapper agentRunMapper,
            AgentRunStepMapper agentRunStepMapper,
            AgentToolRegistry agentToolRegistry,
            AgentToolConfirmationService agentToolConfirmationService,
            LanguageModelService languageModelService,
            ObjectMapper objectMapper,
            @Qualifier("agentRunExecutor") Executor agentRunExecutor,
            PromptTemplateService promptTemplateService,
            @Value("${aifix.agent.stream.timeout-seconds:300}") long streamTimeoutSeconds,
            @Value("${aifix.agent.stream.poll-interval-ms:1000}") long streamPollIntervalMillis,
            @Value("${aifix.agent.max-active-runs-per-user:3}") int maxActiveRunsPerUser
    ) {
        this.agentRunMapper = agentRunMapper;
        this.agentRunStepMapper = agentRunStepMapper;
        this.agentToolRegistry = agentToolRegistry;
        this.agentToolConfirmationService = agentToolConfirmationService;
        this.languageModelService = languageModelService;
        this.objectMapper = objectMapper;
        this.agentRunExecutor = agentRunExecutor == null ? Runnable::run : agentRunExecutor;
        this.promptTemplateService = promptTemplateService;
        this.streamTimeoutMillis = Math.max(1L, streamTimeoutSeconds) * 1000L;
        this.streamPollIntervalMillis = Math.max(100L, streamPollIntervalMillis);
        this.maxActiveRunsPerUser = Math.max(1, maxActiveRunsPerUser);
        this.validToolNames = agentToolRegistry.listTools().stream()
                .map(AgentToolDescriptor::name)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    AgentOrchestratorService(
            AgentRunMapper agentRunMapper,
            AgentRunStepMapper agentRunStepMapper,
            AgentToolRegistry agentToolRegistry,
            AgentToolConfirmationService agentToolConfirmationService,
            LanguageModelService languageModelService,
            ObjectMapper objectMapper,
            Executor agentRunExecutor,
            PromptTemplateService promptTemplateService
    ) {
        this(agentRunMapper, agentRunStepMapper, agentToolRegistry, agentToolConfirmationService,
                languageModelService, objectMapper, agentRunExecutor, promptTemplateService,
                DEFAULT_STREAM_TIMEOUT_SECONDS, DEFAULT_STREAM_POLL_INTERVAL_MILLIS,
                DEFAULT_MAX_ACTIVE_RUNS_PER_USER);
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
        Long activeRuns = agentRunMapper.selectCount(new LambdaQueryWrapper<AgentRun>()
                .eq(AgentRun::getUserId, userId)
                .eq(AgentRun::getDeleted, 0)
                .in(AgentRun::getStatus, List.of(STATUS_CREATED, STATUS_RUNNING, STATUS_WAITING_CONFIRMATION)));
        if (activeRuns != null && activeRuns >= maxActiveRunsPerUser) {
            throw BusinessException.badRequest("当前用户已有过多未完成的 Agent run，请先完成或取消旧任务");
        }
        String runId = generateRunId();
        AgentRun run = insertRun(runId, normalized, userId);
        List<PlannedStep> plan = dynamicPlan(normalized);
        String planType = detectPlanType(plan);
        List<AgentRunStep> steps = insertPlannedSteps(runId, plan);
        return new RunExecutionState(runId, normalized, run, plan, steps, planType);
    }

    private AgentRunStartResponse executeRun(RunExecutionState state, Long userId, String role, AgentRunEventSink sink) {
        long startedNanos = System.nanoTime();
        AgentRun run = state.run();
        AgentRunCreateRequest normalized = state.request();
        List<PlannedStep> plan = state.plan();
        List<AgentRunStep> steps = state.steps();
        updateRunStatus(run, STATUS_RUNNING, null, null, null);
        emitRun(sink, run);
        AgentToolContext context = new AgentToolContext(
                userId,
                role,
                normalized.conversationId(),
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
            log.info("Agent run finished: runId={}, status={}, degraded={}, latencyMs={}",
                    state.runId(), status, degraded, (System.nanoTime() - startedNanos) / 1_000_000L);
            return new AgentRunStartResponse(state.runId(), status, degraded, outputJson);
        } catch (Exception exception) {
            String error = sanitizeError(exception.getMessage());
            updateRunStatus(run, STATUS_FAILED, null, error, LocalDateTime.now());
            emitError(sink, run.getRunId(), error);
            log.warn("Agent run failed: runId={}, latencyMs={}, error={}",
                    state.runId(), (System.nanoTime() - startedNanos) / 1_000_000L, error);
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
        AgentRun run = new AgentRun();
        run.setRunId(runId);
        run.setConversationId(blankToNull(request.conversationId()));
        run.setUserId(userId);
        run.setAgentType(AGENT_TYPE_WORK_ORDER_DRAFT);
        run.setStatus(STATUS_CREATED);
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("conversationId", nullToEmpty(request.conversationId()));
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

    private List<PlannedStep> fixedPlan(AgentRunCreateRequest request) {
        if (isDraftOnlyMode(request)) {
            // 草案模式（详情页 AI 开工规划）：只生成 SOP 草案，禁止 work_order_submit，避免误建新工单。
            return List.of(
                    new PlannedStep(1, "TOOL_CALL", KnowledgeSearchAgentTool.TOOL_NAME, knowledgeInput(request)),
                    new PlannedStep(2, "TOOL_CALL", DeviceLookupAgentTool.TOOL_NAME, deviceInput(request)),
                    new PlannedStep(3, "TOOL_CALL", SopLookupAgentTool.TOOL_NAME, sopInput(request, null)),
                    new PlannedStep(4, "RESULT_SUMMARY", null, Map.of("source", "fixed_backend_plan_draft"))
            );
        }
        return List.of(
                new PlannedStep(1, "TOOL_CALL", KnowledgeSearchAgentTool.TOOL_NAME, knowledgeInput(request)),
                new PlannedStep(2, "TOOL_CALL", DeviceLookupAgentTool.TOOL_NAME, deviceInput(request)),
                new PlannedStep(3, "TOOL_CALL", SopLookupAgentTool.TOOL_NAME, sopInput(request, null)),
                new PlannedStep(4, "RESULT_SUMMARY", null, Map.of("source", "fixed_backend_plan")),
                new PlannedStep(5, "TOOL_CALL", WorkOrderSubmitAgentTool.TOOL_NAME, workOrderSubmitInput(request, null))
        );
    }

    private List<PlannedStep> dynamicPlan(AgentRunCreateRequest request) {
        try {
            String query = normalizedQuery(request);
            String deviceModel = firstNotBlank(request.deviceModel(), "");
            String planPrompt = renderPlanningPrompt(query, deviceModel);
            if (isDraftOnlyMode(request)) {
                planPrompt += "\n重要：本次为工单草案模式（仅为现有工单生成 SOP 检修草案），禁止选择 work_order_submit。";
            }
            String llmResponse = languageModelService.chatWithoutTrace(planPrompt, ChatGenerationOptions.none());
            if (llmResponse == null || llmResponse.isBlank()) {
                log.warn("动态规划返回空响应，降级为固定计划");
                return fixedPlan(request);
            }
            List<PlannedStep> toolSteps = parsePlanFromLlm(request, llmResponse);
            if (toolSteps.isEmpty()) {
                String retryResponse = languageModelService.chatWithoutTrace(
                        planPrompt + "\n上一次输出无法解析。请严格只返回合法 JSON 数组，不要 Markdown 代码块或解释文字。\n",
                ChatGenerationOptions.none());
                toolSteps = parsePlanFromLlm(request, retryResponse);
            }
            if (toolSteps.isEmpty()) {
                log.warn("动态规划未解析出有效工具步骤，降级为固定计划");
                return fixedPlan(request);
            }
            boolean draftOnly = isDraftOnlyMode(request);
            if (draftOnly) {
                // 草案模式：动态规划即使选择 work_order_submit 也强制剔除，只保留只读规划。
                toolSteps = toolSteps.stream()
                        .filter(step -> !WorkOrderSubmitAgentTool.TOOL_NAME.equals(step.toolName()))
                        .toList();
                if (toolSteps.isEmpty()) {
                    return fixedPlan(request);
                }
            }
            List<PlannedStep> fullPlan = new ArrayList<>();
            int stepIndex = 1;
            boolean hasConfirmationTool = toolSteps.stream().anyMatch(step ->
                    WorkOrderSubmitAgentTool.TOOL_NAME.equals(step.toolName()));
            // 稳定重排：knowledge_search 必须先于 sop_lookup 执行，
            // 否则 SOP 模板缺失回退 LLM 生成时拿不到 RAG 证据（0 条）。
            List<PlannedStep> orderedSteps = new ArrayList<>(toolSteps.stream()
                    .filter(step -> KnowledgeSearchAgentTool.TOOL_NAME.equals(step.toolName())).toList());
            for (PlannedStep step : toolSteps) {
                if (!KnowledgeSearchAgentTool.TOOL_NAME.equals(step.toolName())) {
                    orderedSteps.add(step);
                }
            }
            for (PlannedStep step : orderedSteps) {
                if (hasConfirmationTool && WorkOrderSubmitAgentTool.TOOL_NAME.equals(step.toolName())) {
                    continue;
                }
                fullPlan.add(new PlannedStep(stepIndex++, step.stepType(), step.toolName(), step.request()));
            }
            if (hasConfirmationTool && !draftOnly) {
                fullPlan.add(new PlannedStep(stepIndex++, "RESULT_SUMMARY", null, Map.of("source", "dynamic_llm_plan")));
                fullPlan.add(new PlannedStep(stepIndex, "TOOL_CALL", WorkOrderSubmitAgentTool.TOOL_NAME, workOrderSubmitInput(request, null)));
            } else {
                fullPlan.add(new PlannedStep(stepIndex, "RESULT_SUMMARY", null, Map.of("source", "dynamic_llm_plan")));
            }
            return fullPlan;
        } catch (Exception e) {
            log.warn("动态规划失败，降级为固定计划: {}", sanitizeError(e.getMessage()));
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
            log.warn("解析 LLM 规划 JSON 失败: {}", sanitizeError(e.getMessage()));
            return List.of();
        }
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
            // SOP 模板缺失时，由 LLM 根据设备型号与故障描述生成步骤，避免降级后无任何输出
            if (!result.success() && plannedStep.toolName().equals(SopLookupAgentTool.TOOL_NAME)) {
                AgentToolResult generated = generateSopSteps(request, previousExecutions);
                if (generated != null) {
                    result = generated;
                }
            }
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

    /** SOP 模板缺失时：由 LLM 根据设备型号、故障描述与 knowledge_search 的 RAG 证据生成 SOP 步骤清单。 */
    private AgentToolResult generateSopSteps(AgentRunCreateRequest request, List<StepExecution> previousExecutions) {
        String deviceModel = firstNotBlank(request.deviceModel(), findDeviceModel(previousExecutions), "");
        String query = normalizedQuery(request);
        String evidenceBlock = buildRagEvidenceBlock(previousExecutions);
        String prompt = """
                你是设备检修 SOP 生成助手。根据设备型号、故障描述与下方检索到的维修知识证据，生成一份可直接执行的 SOP 检修步骤清单。
                输出严格的 JSON 数组（不要 Markdown 代码块，不要解释文字），每个元素包含：
                - id: 唯一标识（英文小写短横线）
                - title: 步骤标题
                - content: 步骤执行说明（1-2 句，含安全与测量要求，优先采用检索证据中的标准值与公差）
                - risk: 风险等级（高/中/低）
                - required: 是否必填（boolean，安全类步骤必须为 true）
                - safetyChecks: 安全确认项数组（涉及停机断电等高风险操作时必须包含，否则为空数组）
                - measurementFields: 实测参数数组，元素为 {"name":"参数名","unit":"单位","required":true}（无则空数组）
                要求：生成 3-6 步；第 1 步必须是停机、断电与安全隔离；中间步骤按故障排查与处理逻辑展开；最后一步必须是复测、试运行与归档。
                检索证据只能作为依据，不得编造证据中不存在的具体参数；证据为空时按通用检修规范生成。

                设备型号：%s
                故障描述：%s
                检索到的维修知识证据：
                %s
                """.formatted(
                deviceModel.isBlank() ? "未指定" : deviceModel,
                query.isBlank() ? "未提供" : query,
                evidenceBlock
        );
        try {
            String raw = languageModelService.chatWithoutTrace(query, new ChatGenerationOptions(prompt, List.of()));
            List<Map<String, Object>> steps = parseSopSteps(raw);
            if (steps == null || steps.isEmpty()) {
                log.warn("LLM 生成 SOP 步骤为空，保留原失败结果");
                return null;
            }
            log.info("Agent SOP 模板缺失，已由 LLM 生成 {} 个步骤（携带 RAG 证据 {} 条）", steps.size(), evidenceBlock.isBlank() ? 0 : evidenceBlock.split("\\n").length);
            return AgentToolResult.success(SopLookupAgentTool.TOOL_NAME, Map.of(
                    "source", "llm_generated",
                    "templateFound", false,
                    "ragEvidenceUsed", !evidenceBlock.isBlank(),
                    "message", "未找到现有 SOP 模板，已由 AI 根据故障描述与知识库证据生成",
                    "content", steps
            ));
        } catch (Exception exception) {
            log.warn("LLM 生成 SOP 步骤失败: {}", sanitizeError(exception.getMessage()));
            return null;
        }
    }

    /** 从 knowledge_search 步骤的成功结果中提取 RAG 证据文本，供 LLM 生成 SOP 使用。 */
    private String buildRagEvidenceBlock(List<StepExecution> previousExecutions) {
        for (StepExecution execution : previousExecutions) {
            if (!KnowledgeSearchAgentTool.TOOL_NAME.equals(execution.plannedStep().toolName()) || !execution.success()) {
                continue;
            }
            Object data = extractData(execution.response());
            Map<?, ?> dataMap;
            if (data instanceof Map<?, ?> map) {
                dataMap = map;
            } else if (data != null) {
                try {
                    dataMap = objectMapper.convertValue(data, Map.class);
                } catch (IllegalArgumentException exception) {
                    continue;
                }
            } else {
                continue;
            }
            Object evidencesValue = dataMap.get("evidences");
            if (!(evidencesValue instanceof List<?> evidences) || evidences.isEmpty()) {
                continue;
            }
            StringBuilder block = new StringBuilder();
            int index = 1;
            for (Object evidence : evidences) {
                if (!(evidence instanceof Map<?, ?> item)) {
                    continue;
                }
                String title = item.get("title") == null ? "" : String.valueOf(item.get("title"));
                String content = item.get("content") == null ? "" : String.valueOf(item.get("content"));
                if (title.isBlank() && content.isBlank()) {
                    continue;
                }
                if (block.length() > 0) {
                    block.append("\n");
                }
                block.append("[").append(index++).append("] ");
                if (!title.isBlank()) {
                block.append("《").append(title).append("》");
                }
                if (!content.isBlank()) {
                    block.append(content.length() > 400 ? content.substring(0, 400) : content);
                }
            }
            return block.toString();
        }
        return "";
    }

    private List<Map<String, Object>> parseSopSteps(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String json = extractJsonArray(raw);
        if (json == null) {
            return List.of();
        }
        try {
            List<Map<String, Object>> items = objectMapper.readValue(json, new TypeReference<>() {});
            if (items == null) {
                return List.of();
            }
            List<Map<String, Object>> steps = new ArrayList<>();
            for (Map<String, Object> item : items) {
                String title = item.get("title") == null ? "" : String.valueOf(item.get("title")).strip();
                if (title.isBlank()) {
                    continue;
                }
                Map<String, Object> step = new LinkedHashMap<>();
                step.put("id", item.get("id") == null || String.valueOf(item.get("id")).isBlank()
                        ? "llm-step-" + steps.size()
                        : String.valueOf(item.get("id")).strip());
                step.put("title", title);
                step.put("content", item.get("content") == null ? "" : String.valueOf(item.get("content")));
                step.put("risk", item.get("risk") == null ? "中" : String.valueOf(item.get("risk")));
                step.put("required", item.get("required") == null || Boolean.TRUE.equals(item.get("required")));
                step.put("safetyChecks", item.get("safetyChecks") instanceof List<?> list ? list : List.of());
                step.put("measurementFields", item.get("measurementFields") instanceof List<?> fields ? fields : List.of());
                steps.add(step);
            }
            return steps;
        } catch (Exception exception) {
            log.warn("解析 LLM 生成的 SOP JSON 失败: {}", sanitizeError(exception.getMessage()));
            return List.of();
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
        // 技术约束查询只取纯故障问题（前端经 metadata.constraintQuery 传入），
        // 避免工单编号/指令后缀等运行时字段把知识库证据误过滤为空。
        Object constraintValue = request.metadata() == null ? null : request.metadata().get("constraintQuery");
        if (constraintValue != null && String.valueOf(constraintValue).strip().length() > 0) {
            input.put("constraintQuery", String.valueOf(constraintValue).strip());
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

    /** 草案模式：详情页"AI 开工规划"仅生成当前工单的 SOP 草案，禁止任何落库写工具。 */
    private boolean isDraftOnlyMode(AgentRunCreateRequest request) {
        if (request == null || request.metadata() == null) {
            return false;
        }
        Object mode = request.metadata().get("mode");
        if (mode != null && "draft".equalsIgnoreCase(String.valueOf(mode).strip())) {
            return true;
        }
        Object source = request.metadata().get("source");
        return source != null && "work-order-detail".equalsIgnoreCase(String.valueOf(source).strip());
    }

    private Map<String, Object> workOrderSubmitInput(AgentRunCreateRequest request, String discoveredDeviceModel) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("deviceId", request.deviceId());
        input.put("deviceModel", firstNotBlank(request.deviceModel(), discoveredDeviceModel, ""));
        input.put("faultPhenomenon", normalizedQuery(request));
        input.put("aiJudgement", promptTemplateService.renderOrDefault("agent_judgement", null, "Agent 已完成知识、设备和 SOP 查询，请人工确认后提交正式工单。"));
        input.put("priority", "中");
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
                .anyMatch(e -> e.success() && e.response() instanceof AgentToolResult result 
                        && result.data() instanceof Map<?, ?> map 
                        && Boolean.TRUE.equals(map.get("hasEvidence")));
        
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
            String model = findDeviceModelFromToolOutput(data);
            if (model != null) {
                return model;
            }
        }
        return null;
    }

    private String findDeviceModelFromToolOutput(Object value) {
        if (value == null) {
            return null;
        }
        Map<?, ?> output;
        try {
            output = value instanceof Map<?, ?> map ? map : objectMapper.convertValue(value, Map.class);
        } catch (IllegalArgumentException exception) {
            return null;
        }
        String direct = firstNotBlank(output.get("deviceModel") == null ? null : String.valueOf(output.get("deviceModel")), null);
        if (!direct.isBlank()) {
            return direct;
        }
        Object devices = output.get("devices");
        if (devices instanceof Iterable<?> iterable) {
            for (Object device : iterable) {
                if (device instanceof Map<?, ?> deviceMap) {
                    String model = firstNotBlank(deviceMap.get("deviceModel") == null ? null : String.valueOf(deviceMap.get("deviceModel")), null);
                    if (!model.isBlank()) {
                        return model;
                    }
                }
                break;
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
        long deadline = System.currentTimeMillis() + streamTimeoutMillis;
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
            sleepQuietly(streamPollIntervalMillis);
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
