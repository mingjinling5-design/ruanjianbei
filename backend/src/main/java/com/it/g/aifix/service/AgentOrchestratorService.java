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
    /** 草案模式（只读 Agent，禁止任何落库写工具）：与前端 metadata.mode 保持一致。 */
    private static final String DRAFT_MODE_SOP = "DRAFT_SOP";
    private static final String DRAFT_MODE_DISPOSAL = "DRAFT_DISPOSAL";
    private static final String DRAFT_MODE_MAINTENANCE_EVENT = "DRAFT_MAINTENANCE_EVENT";
    /** Chat 无工单引用时的智能新建工单模式：必须走 work_order_submit 的人工确认链路。 */
    private static final String SMART_CREATE_WORK_ORDER_MODE = "SMART_CREATE_WORK_ORDER";
    /** 草案生成步骤：非注册工具，由编排器内联 LLM 生成并作为步骤输出持久化。 */
    private static final String STEP_TYPE_DRAFT_GENERATE = "DRAFT_GENERATE";
    /** 智能新建工单的结构化字段生成步骤：根据完整上下文由模型判断标题、故障描述和优先级。 */
    private static final String STEP_TYPE_SMART_CREATE_DRAFT = "SMART_CREATE_DRAFT";
    private static final String ACTIVITY_DISPOSAL_DRAFT = "disposal_draft_generate";
    private static final String ACTIVITY_MAINTENANCE_EVENT_DRAFT = "maintenance_event_draft_generate";
    private static final String ACTIVITY_SMART_CREATE_DRAFT = "smart_create_work_order_draft";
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
    private final WorkOrderService workOrderService;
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
            WorkOrderService workOrderService,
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
        this.workOrderService = workOrderService;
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
                languageModelService, objectMapper, agentRunExecutor, promptTemplateService, null,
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
        return new AgentRunStartResponse(state.runId(), STATUS_CREATED, false, null, state.workOrderId(), null);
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
                ? new AgentRunCreateRequest(null, null, null, null, null, List.of(), Map.of(), null)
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
        return new RunExecutionState(runId, normalized, run, plan, steps, planType, resolveWorkOrderId(normalized));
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
            String outputSummary = extractOutputSummary(output);
            updateRunStatus(run, status, outputJson, firstError(executions), waitingConfirmation ? null : LocalDateTime.now());
            emitDone(sink, run);
            log.info("Agent run finished: runId={}, status={}, degraded={}, latencyMs={}",
                    state.runId(), status, degraded, (System.nanoTime() - startedNanos) / 1_000_000L);
            return new AgentRunStartResponse(state.runId(), status, degraded, outputJson, state.workOrderId(), outputSummary);
        } catch (Exception exception) {
            String error = sanitizeError(exception.getMessage());
            updateRunStatus(run, STATUS_FAILED, null, error, LocalDateTime.now());
            emitError(sink, run.getRunId(), error);
            log.warn("Agent run failed: runId={}, latencyMs={}, error={}",
                    state.runId(), (System.nanoTime() - startedNanos) / 1_000_000L, error);
            if (sink != null) {
                return new AgentRunStartResponse(state.runId(), STATUS_FAILED, true, null, state.workOrderId(), null);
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

    /**
     * 取消 Agent run（幂等）：置为 CANCELLED 终态并记录结束时间。
     * 用于用户显式取消；离开页面不自动取消（后台可继续，重进后恢复订阅）。
     */
    public AgentRunDetailResponse cancelRunForCurrentUser(String runId) {
        AuthPrincipal principal = UserContextHolder.get();
        AgentRun run = loadRun(normalizeRunId(runId));
        ensureRunOwner(run, principal);
        if (!isTerminalRunStatus(run.getStatus())) {
            LocalDateTime now = LocalDateTime.now();
            run.setStatus("CANCELLED");
            run.setFinishedAt(now);
            run.setUpdatedAt(now);
            agentRunMapper.updateById(run);
            log.info("Agent run cancelled by user: runId={}", run.getRunId());
        }
        return buildRunDetail(run);
    }

    /** 查询当前用户某个工单进行中的 Agent run（重进详情页时恢复订阅）。 */
    public List<AgentRunDetailResponse> listActiveRunsByWorkOrderForCurrentUser(String workOrderId) {
        AuthPrincipal principal = UserContextHolder.get();
        if (principal == null || principal.userId() == null) {
            throw BusinessException.unauthorized("用户未登录");
        }
        if (workOrderId == null || workOrderId.isBlank()) {
            throw BusinessException.badRequest("workOrderId 不能为空");
        }
        List<AgentRun> runs = agentRunMapper.selectList(new LambdaQueryWrapper<AgentRun>()
                .eq(AgentRun::getDeleted, 0)
                .eq(AgentRun::getUserId, principal.userId())
                .eq(AgentRun::getWorkOrderId, workOrderId.strip())
                .in(AgentRun::getStatus, List.of(STATUS_CREATED, STATUS_RUNNING, STATUS_WAITING_CONFIRMATION))
                .orderByDesc(AgentRun::getCreatedAt)
                .last("LIMIT 5"));
        if (runs == null || runs.isEmpty()) {
            return List.of();
        }
        return runs.stream().map(this::buildRunDetail).toList();
    }

    private AgentRunDetailResponse buildRunDetail(AgentRun run) {
        List<AgentRunStep> steps = agentRunStepMapper.selectList(new LambdaQueryWrapper<AgentRunStep>()
                .eq(AgentRunStep::getRunId, run.getRunId())
                .eq(AgentRunStep::getDeleted, 0)
                .orderByAsc(AgentRunStep::getStepIndex));
        Map<String, Object> output = readJsonMap(run.getOutputJson());
        return new AgentRunDetailResponse(
                run.getRunId(),
                run.getConversationId(),
                run.getWorkOrderId(),
                run.getUserId(),
                run.getAgentType(),
                run.getStatus(),
                run.getInputJson(),
                run.getOutputJson(),
                nullToEmpty(output.get("outputSummary")),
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
        run.setWorkOrderId(blankToNull(resolveWorkOrderId(request)));
        run.setUserId(userId);
        run.setAgentType(AGENT_TYPE_WORK_ORDER_DRAFT);
        run.setStatus(STATUS_CREATED);
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("conversationId", nullToEmpty(request.conversationId()));
        input.put("workOrderId", nullToEmpty(resolveWorkOrderId(request)));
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
        String draftMode = resolveDraftMode(request);
        if (draftMode != null) {
            // 草案模式（详情页/工作台 Chat）：只生成当前工单的草案，禁止 work_order_submit，避免误建新工单或自动落库。
            List<PlannedStep> steps = new ArrayList<>();
            int index = 1;
            steps.add(new PlannedStep(index++, "TOOL_CALL", KnowledgeSearchAgentTool.TOOL_NAME, knowledgeInput(request)));
            steps.add(new PlannedStep(index++, "TOOL_CALL", DeviceLookupAgentTool.TOOL_NAME, deviceInput(request)));
            steps.add(new PlannedStep(index++, "TOOL_CALL", SopLookupAgentTool.TOOL_NAME, sopInput(request, null)));
            String activity = draftActivityName(draftMode);
            if (activity != null) {
                steps.add(new PlannedStep(index++, STEP_TYPE_DRAFT_GENERATE, activity, Map.of("source", "fixed_backend_plan_draft")));
            }
            steps.add(new PlannedStep(index, "RESULT_SUMMARY", null, Map.of("source", "fixed_backend_plan_draft")));
            return steps;
        }
        if (isSmartCreateWorkOrderMode(request)) {
            return smartCreatePlan(request);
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
            // 智能新建工单需要稳定地把检索结果交给字段判断步骤，不能让规划模型漏掉
            // knowledge/device/SOP 上下文，也不能把 work_order_submit 提前到模型判断之前。
            if (isSmartCreateWorkOrderMode(request)) {
                return smartCreatePlan(request);
            }
            String query = normalizedQuery(request);
            String deviceModel = firstNotBlank(request.deviceModel(), "");
            String planPrompt = renderPlanningPrompt(query, deviceModel);
            String draftMode = resolveDraftMode(request);
            if (draftMode != null) {
                planPrompt += "\n重要：本次为工单草案模式（仅为现有工单生成检修草案），禁止选择 work_order_submit。";
            } else if (isSmartCreateWorkOrderMode(request)) {
                planPrompt += "\n重要：本次是用户点击智能新建工单，必须包含 work_order_submit；该工具只创建待人工确认的操作，不能绕过确认直接落库。";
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
            boolean draftOnly = draftMode != null;
            if (draftOnly) {
                // 草案模式：动态规划即使选择 work_order_submit 也强制剔除，只保留只读规划。
                toolSteps = toolSteps.stream()
                        .filter(step -> !WorkOrderSubmitAgentTool.TOOL_NAME.equals(step.toolName()))
                        .toList();
                if (toolSteps.isEmpty()) {
                    return fixedPlan(request);
                }
            } else if (isSmartCreateWorkOrderMode(request)
                    && toolSteps.stream().noneMatch(step -> WorkOrderSubmitAgentTool.TOOL_NAME.equals(step.toolName()))) {
                // 智能新建不能依赖规划模型是否准确复述按钮意图，缺少写工具时由后端补入，仍然必须人工确认。
                List<PlannedStep> enforcedSteps = new ArrayList<>(toolSteps);
                enforcedSteps.add(new PlannedStep(enforcedSteps.size() + 1,
                        "TOOL_CALL", WorkOrderSubmitAgentTool.TOOL_NAME, workOrderSubmitInput(request, null)));
                toolSteps = enforcedSteps;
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
                String activity = draftActivityName(draftMode);
                if (activity != null) {
                    fullPlan.add(new PlannedStep(stepIndex++, STEP_TYPE_DRAFT_GENERATE, activity, Map.of("source", "dynamic_llm_plan_draft")));
                }
                fullPlan.add(new PlannedStep(stepIndex, "RESULT_SUMMARY", null, Map.of("source", "dynamic_llm_plan")));
            }
            return fullPlan;
        } catch (Exception e) {
            log.warn("动态规划失败，降级为固定计划: {}", sanitizeError(e.getMessage()));
            return fixedPlan(request);
        }
    }

    /**
     * 智能新建工单的固定编排：只读上下文 → AI 结构化判断 → 摘要 → 人工确认提交。
     * 测试场景中如果某个只读工具未注册则跳过，生产环境会完整执行三类上下文检索。
     */
    private List<PlannedStep> smartCreatePlan(AgentRunCreateRequest request) {
        List<PlannedStep> steps = new ArrayList<>();
        int index = 1;
        if (validToolNames.contains(KnowledgeSearchAgentTool.TOOL_NAME)) {
            steps.add(new PlannedStep(index++, "TOOL_CALL", KnowledgeSearchAgentTool.TOOL_NAME, knowledgeInput(request)));
        }
        if (validToolNames.contains(DeviceLookupAgentTool.TOOL_NAME)) {
            steps.add(new PlannedStep(index++, "TOOL_CALL", DeviceLookupAgentTool.TOOL_NAME, deviceInput(request)));
        }
        if (validToolNames.contains(SopLookupAgentTool.TOOL_NAME)) {
            steps.add(new PlannedStep(index++, "TOOL_CALL", SopLookupAgentTool.TOOL_NAME, sopInput(request, null)));
        }
        steps.add(new PlannedStep(index++, STEP_TYPE_SMART_CREATE_DRAFT, ACTIVITY_SMART_CREATE_DRAFT,
                Map.of("source", "smart_create_work_order")));
        steps.add(new PlannedStep(index++, "RESULT_SUMMARY", null, Map.of("source", "smart_create_work_order")));
        steps.add(new PlannedStep(index, "TOOL_CALL", WorkOrderSubmitAgentTool.TOOL_NAME,
                workOrderSubmitInput(request, null)));
        return steps;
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

    private Map<String, Object> parseJsonObject(String raw) {
        if (raw == null || raw.isBlank()) {
            return Map.of();
        }
        String trimmed = raw.strip();
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(trimmed.substring(start, end + 1), new TypeReference<>() {
            });
        } catch (Exception exception) {
            log.warn("解析智能新建工单字段 JSON 失败: {}", exception.getClass().getSimpleName());
            return Map.of();
        }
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
                if ("smart_create_work_order".equals(source)) {
                    return "smart_create_work_order";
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
        if (STEP_TYPE_DRAFT_GENERATE.equals(plannedStep.stepType())) {
            // 草案生成步骤：内联 LLM 生成并持久化到步骤输出，全程只读，不触碰工单数据。
            Map<String, Object> draftOutput = generateDraftForActivity(context, request, plannedStep.toolName(), previousExecutions);
            markStepSuccess(step, draftOutput);
            emitStep(sink, "step_finished", step);
            return new StepExecution(plannedStep, true, draftOutput, null, false);
        }
        if (STEP_TYPE_SMART_CREATE_DRAFT.equals(plannedStep.stepType())) {
            // 智能新建工单先由模型基于完整上下文生成字段，之后才创建待确认写操作。
            Map<String, Object> draftOutput = generateSmartCreateDraft(request, previousExecutions);
            markStepSuccess(step, draftOutput);
            emitStep(sink, "step_finished", step);
            return new StepExecution(plannedStep, true, draftOutput, null, false);
        }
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
            input = workOrderSubmitInput(
                    request,
                    findDeviceModel(previousExecutions),
                    findSmartCreateDraft(previousExecutions)
            );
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
            // SOP 草案模式（DRAFT_SOP，详情页「AI 生成/更新 SOP」）：
            // - 模板缺失（回退通用安全基线）→ AI 在基线之上生成建议草案；
            // - 已有正式模板 → AI 基于模板步骤 + RAG 证据执行复核更新，产出 AI 复核草案；
            // 仅 DRAFT_SOP 触发 SOP 生成；DRAFT_DISPOSAL/DRAFT_MAINTENANCE_EVENT 的 sop_lookup
            // 只作为模板/基线查询，不在处置/维修历史 run 内重复生成 SOP 草案。
            if (plannedStep.toolName().equals(SopLookupAgentTool.TOOL_NAME) && isDraftSopMode(request)) {
                boolean missing = isSopResultMissing(result);
                AgentToolResult generated = generateSopSteps(request, previousExecutions, result);
                if (generated != null) {
                    Map<String, Object> data = generated.data() instanceof Map<?, ?> map
                            ? new LinkedHashMap<>(mapValue(map))
                            : new LinkedHashMap<>();
                    data.put("baselineMissing", missing);
                    if (missing) {
                        data.put("baselineSteps", extractData(result));
                        data.put("message", "未找到正式模板，已启用通用安全基线；以下为 AI 在基线之上生成的建议草案（不发布）");
                    } else {
                        data.put("templateSteps", extractData(result));
                        data.put("message", "已载入正式模板；以下为 AI 复核更新后的建议草案（不发布），请预览差异后应用");
                    }
                    result = AgentToolResult.success(SopLookupAgentTool.TOOL_NAME,
                            missing ? "模板缺失，已生成 AI 建议草案" : "模板已载入，已生成 AI 复核草案", data);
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

    /** SOP 模板查询结果是否处于"模板缺失→通用安全基线"状态（missing=true）。 */
    private boolean isSopResultMissing(AgentToolResult result) {
        if (result == null || !result.success()) {
            return false;
        }
        Object data = extractData(result);
        if (!(data instanceof Map<?, ?> map)) {
            return false;
        }
        return Boolean.TRUE.equals(map.get("missing"));
    }

    /** 草案模式是否为 DRAFT_SOP（详情页「AI 生成/更新 SOP」）。 */
    private boolean isDraftSopMode(AgentRunCreateRequest request) {
        return DRAFT_MODE_SOP.equals(resolveDraftMode(request));
    }

    /** SOP 模板缺失时：由 LLM 根据设备型号、故障描述与 knowledge_search 的 RAG 证据生成 SOP 步骤清单。 */
    private AgentToolResult generateSopSteps(AgentRunCreateRequest request, List<StepExecution> previousExecutions) {
        return generateSopSteps(request, previousExecutions, null);
    }

    private AgentToolResult generateSopSteps(AgentRunCreateRequest request, List<StepExecution> previousExecutions, AgentToolResult referenceResult) {
        String deviceModel = firstNotBlank(request.deviceModel(), findDeviceModel(previousExecutions), "");
        String query = normalizedQuery(request);
        String evidenceBlock = buildRagEvidenceBlock(previousExecutions);
        String referenceBlock = buildSopReferenceBlock(referenceResult);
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
                - acceptanceCriteria: 验收标准数组（如 ["复测温升低于 40K"]，无则空数组）
                要求：生成 3-6 步；第 1 步必须是停机、断电与安全隔离；中间步骤按故障排查与处理逻辑展开；最后一步必须是复测、试运行与归档。
                检索证据只能作为依据，不得编造证据中不存在的具体参数；证据为空时按通用检修规范生成。
                %s
                设备型号：%s
                故障描述：%s
                检索到的维修知识证据：
                %s
                """.formatted(
                referenceBlock.isBlank() ? "" : "参考现有 SOP 步骤（请复核其安全要求并在此基础上优化、补充，不得删除必要的安全隔离步骤）：\n" + referenceBlock + "\n",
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

    /** 从 sop_lookup 结果中提取现有模板/基线步骤文本，作为 AI 复核的参考上下文。 */
    private String buildSopReferenceBlock(AgentToolResult referenceResult) {
        if (referenceResult == null || !referenceResult.success()) {
            return "";
        }
        Object data = extractData(referenceResult);
        Object content = null;
        if (data instanceof Map<?, ?> map) {
            content = map.get("content");
        }
        if (!(content instanceof List<?> steps) || steps.isEmpty()) {
            return "";
        }
        StringBuilder block = new StringBuilder();
        int index = 1;
        for (Object rawStep : steps) {
            if (!(rawStep instanceof Map<?, ?> step)) {
                continue;
            }
            String title = step.get("title") == null ? "" : String.valueOf(step.get("title"));
            String stepContent = step.get("content") == null ? "" : String.valueOf(step.get("content"));
            Object risk = step.get("risk");
            if (title.isBlank() && stepContent.isBlank()) {
                continue;
            }
            if (block.length() > 0) {
                block.append("\n");
            }
            block.append(index++).append(". ");
            if (!title.isBlank()) {
                block.append(title);
            }
            if (!stepContent.isBlank()) {
                block.append("：").append(stepContent.length() > 200 ? stepContent.substring(0, 200) : stepContent);
            }
            if (risk != null && !String.valueOf(risk).isBlank()) {
                block.append("（风险：").append(risk).append("）");
            }
        }
        return block.toString();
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
                step.put("acceptanceCriteria", item.get("acceptanceCriteria") instanceof List<?> criteria ? criteria : List.of());
                steps.add(step);
            }
            return steps;
        } catch (Exception exception) {
            log.warn("解析 LLM 生成的 SOP JSON 失败: {}", sanitizeError(exception.getMessage()));
            return List.of();
        }
    }

    /** 按草案活动分发内联 LLM 生成：处置说明草案 / 维修历史结构化草案。 */
    private Map<String, Object> generateDraftForActivity(
            AgentToolContext context,
            AgentRunCreateRequest request,
            String activity,
            List<StepExecution> previousExecutions
    ) {
        if (ACTIVITY_DISPOSAL_DRAFT.equals(activity)) {
            AgentToolResult result = generateDisposalDraft(request, previousExecutions);
            return Map.of(
                    "toolName", activity,
                    "success", true,
                    "data", result == null ? Map.of() : result.data()
            );
        }
        if (ACTIVITY_MAINTENANCE_EVENT_DRAFT.equals(activity)) {
            AgentToolResult result = generateMaintenanceEventDraft(request, previousExecutions);
            return Map.of(
                    "toolName", activity,
                    "success", true,
                    "data", result == null ? Map.of() : result.data()
            );
        }
        return Map.of("toolName", nullToEmpty(activity), "success", true, "data", Map.of());
    }

    /**
     * 生成智能新建工单的字段草稿。这里传给模型的是“上下文”，而不是前端拼好的标题/故障字段；
     * work_order_submit 只消费本步骤的结构化输出，避免把用户的“请开单”指令误当成故障现象。
     */
    private Map<String, Object> generateSmartCreateDraft(
            AgentRunCreateRequest request,
            List<StepExecution> previousExecutions
    ) {
        String userQuestion = smartCreateUserQuestion(request);
        String assistantAnswer = smartCreateAssistantAnswer(request);
        String deviceModel = firstNotBlank(request.deviceModel(), findDeviceModel(previousExecutions), "");
        String deviceName = metadataText(request, "deviceName", "未知设备");
        String evidenceBlock = buildRagEvidenceBlock(previousExecutions);
        String deviceLookupBlock = buildExecutionContextBlock(previousExecutions, DeviceLookupAgentTool.TOOL_NAME);
        String sopLookupBlock = buildExecutionContextBlock(previousExecutions, SopLookupAgentTool.TOOL_NAME);
        String sourceBlock = buildSmartCreateSourceBlock(request);
        String prompt = """
                你是设备维修工单字段判断 Agent。用户刚刚在维修助手中请求新建工单。
                请根据“用户问题、助手分析、设备信息、知识库证据和 SOP 上下文”判断工单字段。

                硬性规则：
                1. 只输出一个合法 JSON 对象，不要 Markdown、不要解释文字。
                2. title 是给维修人员看的简短工单标题，优先包含设备/部件和核心故障，不要写“智能新建工单”“请创建工单”等操作指令。
                3. faultPhenomenon 只写用户实际描述或回答中明确提到的现象、故障码、告警和可观察症状；不能把检修建议冒充已经发生的现象。
                4. aiJudgement 写基于证据的初步判断和判断边界；没有证据的地方明确写“待现场确认”，不得编造参数或结论。
                5. priority 只能是“低”“中”或“高”。涉及人身/设备安全、冒烟、过热、高压、无法运行等明确风险时可判为“高”，否则默认“中”。
                6. 设备型号、知识证据和 SOP 只能作为判断依据，不能凭空扩展故障事实。

                输出字段：
                {"title":"...","faultPhenomenon":"...","aiJudgement":"...","priority":"低|中|高"}

                用户问题：
                %s

                助手分析回答：
                %s

                当前设备：名称=%s，型号=%s

                设备检索上下文：
                %s

                知识库检索证据：
                %s

                SOP 上下文：
                %s

                本轮引用来源：
                %s

                JSON：
                """.formatted(
                truncateForPrompt(userQuestion, 4000),
                truncateForPrompt(assistantAnswer, 6000),
                truncateForPrompt(deviceName, 200),
                truncateForPrompt(deviceModel, 200),
                truncateForPrompt(deviceLookupBlock, 3000),
                truncateForPrompt(evidenceBlock.isBlank() ? "无" : evidenceBlock, 5000),
                truncateForPrompt(sopLookupBlock, 3000),
                truncateForPrompt(sourceBlock, 2500)
        );

        Map<String, Object> draft;
        String generationMode;
        try {
            String raw = languageModelService.chatWithoutTrace(userQuestion,
                    new ChatGenerationOptions(prompt, List.of()));
            Map<String, Object> parsed = parseJsonObject(raw);
            draft = normalizeSmartCreateDraft(parsed, request, previousExecutions);
            generationMode = isCompleteSmartCreateDraft(parsed) ? "LLM" : "FALLBACK";
        } catch (Exception exception) {
            log.warn("智能新建工单字段判断失败，使用上下文降级草稿: {}", sanitizeError(exception.getMessage()));
            draft = fallbackSmartCreateDraft(request, previousExecutions);
            generationMode = "FALLBACK";
        }
        draft.put("generationMode", generationMode);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("draft", draft);
        data.put("source", generationMode);
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("toolName", ACTIVITY_SMART_CREATE_DRAFT);
        output.put("success", true);
        output.put("data", data);
        return output;
    }

    private boolean isCompleteSmartCreateDraft(Map<String, Object> parsed) {
        return parsed != null
                && !text(parsed, "title", "").isBlank()
                && !text(parsed, "faultPhenomenon", "").isBlank()
                && !text(parsed, "aiJudgement", "").isBlank();
    }

    private Map<String, Object> normalizeSmartCreateDraft(
            Map<String, Object> parsed,
            AgentRunCreateRequest request,
            List<StepExecution> previousExecutions
    ) {
        Map<String, Object> fallback = fallbackSmartCreateDraft(request, previousExecutions);
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("title", firstNotBlank(text(parsed, "title", ""), text(fallback, "title", "")));
        draft.put("faultPhenomenon", firstNotBlank(
                text(parsed, "faultPhenomenon", ""),
                text(parsed, "problemDesc", ""),
                text(fallback, "faultPhenomenon", "")
        ));
        draft.put("aiJudgement", firstNotBlank(
                text(parsed, "aiJudgement", ""),
                text(parsed, "judgement", ""),
                text(fallback, "aiJudgement", "")
        ));
        draft.put("priority", normalizePriority(firstNotBlank(text(parsed, "priority", ""), text(fallback, "priority", "中"))));
        return draft;
    }

    private Map<String, Object> fallbackSmartCreateDraft(
            AgentRunCreateRequest request,
            List<StepExecution> previousExecutions
    ) {
        String deviceName = metadataText(request, "deviceName", "");
        String deviceModel = firstNotBlank(request.deviceModel(), findDeviceModel(previousExecutions), "");
        String deviceLabel = firstNotBlank(deviceName, deviceModel, "设备");
        String question = smartCreateUserQuestion(request);
        String answer = smartCreateAssistantAnswer(request);
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("title", deviceLabel + " 故障检修");
        draft.put("faultPhenomenon", firstNotBlank(question, "当前设备存在待确认故障"));
        draft.put("aiJudgement", firstNotBlank(answer, "已完成上下文整理，具体故障原因待现场确认。"));
        draft.put("priority", "中");
        return draft;
    }

    private String smartCreateUserQuestion(AgentRunCreateRequest request) {
        return firstNotBlank(metadataText(request, "userQuestion", ""), normalizedQuery(request));
    }

    private String smartCreateAssistantAnswer(AgentRunCreateRequest request) {
        return metadataText(request, "assistantAnswer", "");
    }

    private String metadataText(AgentRunCreateRequest request, String key, String defaultValue) {
        if (request == null || request.metadata() == null) {
            return defaultValue;
        }
        Object value = request.metadata().get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            return defaultValue;
        }
        return String.valueOf(value).strip();
    }

    private String normalizePriority(String value) {
        if ("高".equals(value) || "HIGH".equalsIgnoreCase(value)) return "高";
        if ("低".equals(value) || "LOW".equalsIgnoreCase(value)) return "低";
        return "中";
    }

    private String buildExecutionContextBlock(List<StepExecution> executions, String toolName) {
        for (StepExecution execution : executions) {
            if (!toolName.equals(execution.plannedStep().toolName()) || !execution.success()) {
                continue;
            }
            Object data = extractData(execution.response());
            String json = writeJson(data);
            return json.isBlank() ? "无" : json;
        }
        return "无";
    }

    private String buildSmartCreateSourceBlock(AgentRunCreateRequest request) {
        if (request == null || request.metadata() == null) {
            return "无";
        }
        Object sources = request.metadata().get("sources");
        if (!(sources instanceof List<?> list) || list.isEmpty()) {
            sources = request.metadata().get("sourceReferences");
        }
        if (!(sources instanceof List<?> list) || list.isEmpty()) {
            return "无";
        }
        return writeJson(list);
    }

    private String truncateForPrompt(String value, int maxLength) {
        if (value == null || value.isBlank()) return "无";
        return value.length() <= maxLength ? value : value.substring(0, maxLength) + "\n（上下文已截断）";
    }

    /** 生成"采纳到工单"结构化回填草案（DRAFT_DISPOSAL）：cause/steps/materials/riskReminder。 */
    private AgentToolResult generateDisposalDraft(AgentRunCreateRequest request, List<StepExecution> previousExecutions) {
        String content = normalizedQuery(request);
        Map<String, Object> workOrder = loadWorkOrderInfo(request);
        String evidenceBlock = buildRagEvidenceBlock(previousExecutions);
        String prompt = buildDisposalDraftPrompt(workOrder, content, adoptSources(request), evidenceBlock);
        try {
            String raw = languageModelService.chatWithoutTrace(content, new ChatGenerationOptions(prompt, List.of()));
            Map<String, Object> draft = parseAdoptDraft(raw);
            if (draft == null) {
                log.warn("采纳草案解析失败，降级返回原文");
                return AgentToolResult.success(ACTIVITY_DISPOSAL_DRAFT, Map.of(
                        "draft", fallbackAdoptDraft(content), "source", "fallback", "raw", true));
            }
            return AgentToolResult.success(ACTIVITY_DISPOSAL_DRAFT, Map.of(
                    "draft", draft, "source", "llm_generated", "raw", false));
        } catch (Exception exception) {
            log.warn("采纳草案生成失败，降级返回原文: {}", exception.getClass().getSimpleName());
            return AgentToolResult.success(ACTIVITY_DISPOSAL_DRAFT, Map.of(
                    "draft", fallbackAdoptDraft(content), "source", "fallback", "raw", true));
        }
    }

    /** 生成维修历史结构化草案（DRAFT_MAINTENANCE_EVENT）：failureMode/failureComponent/rootCause/repairAction 等。 */
    private AgentToolResult generateMaintenanceEventDraft(AgentRunCreateRequest request, List<StepExecution> previousExecutions) {
        String content = normalizedQuery(request);
        Map<String, Object> workOrder = loadWorkOrderInfo(request);
        String evidenceBlock = buildRagEvidenceBlock(previousExecutions);
        String phenomenon = firstNonBlankText(workOrder.get("problemDesc"), workOrder.get("faultPhenomenon"), "");
        StringBuilder prompt = new StringBuilder("""
                你是设备维修历史归档助手。请基于工单故障信息与检索证据，输出维修历史结构化草案，用于人工核对后归档。
                输出严格的 JSON 对象（不要 Markdown 代码块，不要解释文字），字段：
                - "failureMode": 故障模式（如轴承振动、密封泄漏）
                - "failureComponent": 故障部件（如水泵总成）
                - "rootCause": 根本原因（结论式，1-3 句）
                - "repairAction": 维修动作与复测结果（1-3 句）
                - "effectiveness": "RESOLVED" | "PARTIAL" | "MONITORING" | "FAILED"
                - "repeatFailure": boolean（是否属于重复故障）
                检索证据只能作为依据，不得编造参数。

                工单信息：单号 %s，标题 %s，故障现象：%s

                检索到的维修知识证据：
                %s

                JSON:
                """.formatted(
                nullToText(workOrder.get("code")),
                nullToText(workOrder.get("title")),
                phenomenon,
                evidenceBlock.isBlank() ? "无" : evidenceBlock
        ));
        if (!content.isBlank()) {
            prompt.append("\n\n补充处置内容（供提炼根因与维修动作参考）：\n").append(content);
        }
        try {
            String raw = languageModelService.chatWithoutTrace(content, new ChatGenerationOptions(prompt.toString(), List.of()));
            Map<String, Object> draft = parseMaintenanceEventDraft(raw);
            return AgentToolResult.success(ACTIVITY_MAINTENANCE_EVENT_DRAFT, Map.of(
                    "draft", draft, "source", "llm_generated", "raw", false));
        } catch (Exception exception) {
            log.warn("维修历史草案生成失败，返回空草案: {}", exception.getClass().getSimpleName());
            return AgentToolResult.success(ACTIVITY_MAINTENANCE_EVENT_DRAFT, Map.of(
                    "draft", Map.of(), "source", "fallback", "raw", true));
        }
    }

    /** 工单详情（标题/单号/故障现象）读取失败只降级为空，不阻断草案生成。 */
    private Map<String, Object> loadWorkOrderInfo(AgentRunCreateRequest request) {
        String workOrderId = resolveWorkOrderId(request);
        if (workOrderService == null || workOrderId.isBlank()) {
            return Map.of();
        }
        try {
            return workOrderService.detail(workOrderId);
        } catch (Exception exception) {
            log.warn("草案模式读取工单信息失败（继续生成）: workOrderId={}, error={}",
                    workOrderId, sanitizeError(exception.getMessage()));
            return Map.of();
        }
    }

    private List<Object> adoptSources(AgentRunCreateRequest request) {
        if (request == null || request.metadata() == null) {
            return List.of();
        }
        Object sources = request.metadata().get("sources");
        return sources instanceof List<?> list ? new ArrayList<>(list) : List.of();
    }

    private String buildDisposalDraftPrompt(Map<String, Object> workOrder, String content, List<Object> sources, String evidenceBlock) {
        StringBuilder evidence = new StringBuilder();
        if (sources != null && !sources.isEmpty()) {
            int index = 1;
            for (Object item : sources) {
                Map<String, Object> source = mapValue(item);
                String title = text(source, "title", "");
                String page = text(source, "page", "");
                String section = text(source, "sectionTitle", "");
                evidence.append("[").append(index++).append("] ")
                        .append(title.isBlank() ? "知识库资料" : title)
                        .append(page.isBlank() ? "" : " 第" + page + "页")
                        .append(section.isBlank() ? "" : " " + section)
                        .append("\n");
            }
        }
        if (evidence.length() == 0) {
            evidence.append("无\n");
        }
        if (!evidenceBlock.isBlank()) {
            evidence.append("（Agent 知识库检索证据摘要：）\n")
                    .append(evidenceBlock.length() > 800 ? evidenceBlock.substring(0, 800) : evidenceBlock)
                    .append("\n");
        }
        String phenomenon = firstNonBlankText(workOrder.get("problemDesc"), workOrder.get("faultPhenomenon"), "");
        return """
                你是工单处置内容整理助手。请基于用户提供的"检修建议"与"引用证据"生成结构化工单回填草稿。
                硬性要求：
                1. 只允许使用检修建议与引用证据中的内容，不得编造参数、步骤、材料或结论。
                2. 输出严格的 JSON 对象（不要 Markdown 代码块，不要任何解释文字），字段：
                   - "cause": 故障根本原因分析（结论式，1-3 句）
                   - "steps": 排查与处置步骤数组（可为空数组），每个元素为对象：
                     - "title": 步骤标题
                     - "content": 步骤执行说明（1-2 句，含安全与测量要求）
                     - "risk": 风险等级（高/中/低）；涉及停机断电、挂牌上锁、高压、登高、受限空间等作业必须为"高"
                     - "required": 是否必填（boolean，安全类步骤必须为 true）
                     - "safetyChecks": 安全确认项数组（高风险步骤必须包含，如 ["设备已停机","主电源已断开"]，其余为空数组）
                     - "measurementFields": 实测参数数组（无则空数组）
                     - "acceptanceCriteria": 验收标准数组（无则空数组）
                   - "materials": 更换配件与耗材建议（没有则空字符串）
                   - "riskReminder": 安全风险提醒（没有则空字符串）
                3. 引用证据中的内容可在字段内标注来源编号（如 [1]），编号必须来自引用证据列表。

                工单信息：单号 %s，标题 %s，故障现象：%s

                引用证据：
                %s
                检修建议：
                %s

                JSON:
                """.formatted(
                nullToText(workOrder.get("code")),
                nullToText(workOrder.get("title")),
                phenomenon,
                evidence,
                content
        );
    }

    private Map<String, Object> parseAdoptDraft(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String json = raw.strip();
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(json.substring(start, end + 1), new TypeReference<>() {
            });
            Map<String, Object> draft = new LinkedHashMap<>();
            draft.put("cause", text(parsed, "cause", ""));
            draft.put("steps", normalizeAdoptDraftSteps(parsed.get("steps")));
            draft.put("materials", text(parsed, "materials", ""));
            draft.put("riskReminder", text(parsed, "riskReminder", ""));
            if (isEmptyDraftSteps(parsed.get("steps")) && text(parsed, "cause", "").isBlank()) {
                return null;
            }
            return draft;
        } catch (Exception exception) {
            log.warn("采纳草案 JSON 解析失败: {}", exception.getClass().getSimpleName());
            return null;
        }
    }

    /** 兼容旧版字符串步骤与新版结构化步骤数组：字符串原样保留，数组归一化为结构化步骤对象。 */
    private Object normalizeAdoptDraftSteps(Object stepsValue) {
        if (stepsValue instanceof String stepText) {
            return stepText.isBlank() ? "" : stepText;
        }
        if (!(stepsValue instanceof List<?> stepList)) {
            return "";
        }
        List<Map<String, Object>> normalized = new ArrayList<>();
        for (Object item : stepList) {
            Map<String, Object> step = item instanceof Map<?, ?> map
                    ? mapValue(map)
                    : new LinkedHashMap<>(Map.of("title", String.valueOf(item)));
            String title = text(step, "title", "");
            if (title.isBlank()) {
                continue;
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", text(step, "id", "step-" + (normalized.size() + 1)));
            out.put("title", title);
            out.put("content", text(step, "content", ""));
            out.put("risk", text(step, "risk", "中"));
            Object required = step.get("required");
            out.put("required", required == null || Boolean.TRUE.equals(required));
            out.put("safetyChecks", step.get("safetyChecks") instanceof List<?> checks ? checks : List.of());
            out.put("measurementFields", step.get("measurementFields") instanceof List<?> fields ? fields : List.of());
            out.put("acceptanceCriteria", step.get("acceptanceCriteria") instanceof List<?> criteria ? criteria : List.of());
            normalized.add(out);
        }
        return normalized;
    }

    private boolean isEmptyDraftSteps(Object stepsValue) {
        if (stepsValue == null) return true;
        if (stepsValue instanceof String stepText) return stepText.isBlank();
        return !(stepsValue instanceof List<?> stepList) || stepList.isEmpty();
    }

    private Map<String, Object> fallbackAdoptDraft(String content) {
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("cause", "");
        draft.put("steps", content);
        draft.put("materials", "");
        draft.put("riskReminder", "");
        return draft;
    }

    private Map<String, Object> parseMaintenanceEventDraft(String raw) {
        if (raw == null || raw.isBlank()) {
            return Map.of();
        }
        String json = raw.strip();
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(json.substring(start, end + 1), new TypeReference<>() {
            });
            Map<String, Object> draft = new LinkedHashMap<>();
            draft.put("failureMode", text(parsed, "failureMode", ""));
            draft.put("failureComponent", text(parsed, "failureComponent", ""));
            draft.put("rootCause", text(parsed, "rootCause", ""));
            draft.put("repairAction", text(parsed, "repairAction", ""));
            draft.put("effectiveness", text(parsed, "effectiveness", "RESOLVED"));
            draft.put("repeatFailure", Boolean.TRUE.equals(parsed.get("repeatFailure")));
            return draft;
        } catch (Exception exception) {
            log.warn("维修历史草案 JSON 解析失败: {}", exception.getClass().getSimpleName());
            return Map.of();
        }
    }

    private String firstNonBlankText(Object... values) {
        for (Object value : values) {
            if (value != null && !String.valueOf(value).isBlank()) {
                return String.valueOf(value).strip();
            }
        }
        return "";
    }

    private String nullToText(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String text(Map<String, Object> body, String key, String defaultValue) {
        Object value = body.get(key);
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? defaultValue : text.strip();
    }

    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> rawMap)) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        rawMap.forEach((key, item) -> {
            if (key != null) {
                result.put(String.valueOf(key), item);
            }
        });
        return result;
    }

    /** 读取工单字段（Map 或 JSON 字符串）为 Map。 */
    private Map<String, Object> readJsonMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            Object parsed = objectMapper.readValue(json, Object.class);
            return parsed instanceof Map<?, ?> map ? mapValue(map) : Map.of();
        } catch (Exception exception) {
            return Map.of();
        }
    }

    private String extractOutputSummary(Map<String, Object> output) {
        Object summary = output.get("summary");
        return summary == null ? "" : String.valueOf(summary);
    }

    /**
     * 生成"采纳到工单"结构化回填草案（真实 AgentRun，DRAFT_DISPOSAL 模式，仅预览不落库）。
     * 返回字段：draft/raw/runId/workOrderId/conversationId/status/outputSummary/errorMessage。
     */
    public Map<String, Object> generateAdoptDraft(String idOrNo, Map<String, Object> body) {
        Map<String, Object> request = body == null ? Map.of() : body;
        String content = text(request, "content", "").strip();
        if (content.isBlank()) {
            throw BusinessException.badRequest("回填内容不能为空");
        }
        // 权限与存在性校验：无权限访问该工单时直接拒绝。
        workOrderService.detail(idOrNo);
        String conversationId = text(request, "conversationId", "");
        Object sourcesValue = request.get("sources");
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("mode", DRAFT_MODE_DISPOSAL);
        metadata.put("workOrderId", idOrNo);
        metadata.put("source", "work-order-adopt");
        metadata.put("constraintQuery", content);
        metadata.put("sources", sourcesValue instanceof List<?> list ? list : List.of());
        AgentRunCreateRequest agentRequest = new AgentRunCreateRequest(
                blankToNull(conversationId),
                content,
                null,
                null,
                "A",
                List.of(),
                metadata,
                idOrNo
        );
        try {
            AgentRunStartResponse response = createRun(agentRequest);
            Map<String, Object> output = readJsonMap(response.outputJson());
            Object draftValue = output.get("draft");
            Map<String, Object> draft = draftValue instanceof Map<?, ?> map ? mapValue(map) : null;
            boolean raw = draft == null;
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("draft", raw ? fallbackAdoptDraft(content) : draft);
            result.put("raw", raw);
            result.put("runId", response.runId());
            result.put("draftId", "draft-" + response.runId());
            result.put("workOrderId", idOrNo);
            result.put("conversationId", blankToNull(conversationId));
            result.put("status", response.status());
            result.put("outputSummary", firstNotBlank(response.outputSummary(), extractOutputSummary(output), ""));
            result.put("errorMessage", "");
            return result;
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            log.warn("采纳草案 Agent 运行失败: {}", exception.getClass().getSimpleName());
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("draft", fallbackAdoptDraft(content));
            result.put("raw", true);
            result.put("runId", "");
            result.put("draftId", "");
            result.put("workOrderId", idOrNo);
            result.put("conversationId", blankToNull(conversationId));
            result.put("status", STATUS_FAILED);
            result.put("outputSummary", "");
            result.put("errorMessage", sanitizeError(exception.getMessage()));
            return result;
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

    /** 草案模式：详情页/工作台 Chat 仅生成当前工单草案，禁止任何落库写工具。旧 mode=draft / source=work-order-detail 兼容为 DRAFT_SOP。 */
    private String resolveDraftMode(AgentRunCreateRequest request) {
        if (request == null || request.metadata() == null) {
            return null;
        }
        Object mode = request.metadata().get("mode");
        String rawMode = mode == null ? "" : String.valueOf(mode).strip();
        if (DRAFT_MODE_DISPOSAL.equalsIgnoreCase(rawMode)) {
            return DRAFT_MODE_DISPOSAL;
        }
        if (DRAFT_MODE_MAINTENANCE_EVENT.equalsIgnoreCase(rawMode)) {
            return DRAFT_MODE_MAINTENANCE_EVENT;
        }
        if (DRAFT_MODE_SOP.equalsIgnoreCase(rawMode) || "draft".equalsIgnoreCase(rawMode)) {
            return DRAFT_MODE_SOP;
        }
        Object source = request.metadata().get("source");
        if (source != null && "work-order-detail".equalsIgnoreCase(String.valueOf(source).strip())) {
            return DRAFT_MODE_SOP;
        }
        return null;
    }

    private boolean isSmartCreateWorkOrderMode(AgentRunCreateRequest request) {
        if (request == null || request.metadata() == null) {
            return false;
        }
        Object mode = request.metadata().get("mode");
        return mode != null && SMART_CREATE_WORK_ORDER_MODE.equalsIgnoreCase(String.valueOf(mode).strip());
    }

    /** 草案模式下需要内联 LLM 生成的步骤活动名；DRAFT_SOP 由 sop_lookup 工具内回退生成，无需额外步骤。 */
    private String draftActivityName(String draftMode) {
        if (DRAFT_MODE_DISPOSAL.equals(draftMode)) {
            return ACTIVITY_DISPOSAL_DRAFT;
        }
        if (DRAFT_MODE_MAINTENANCE_EVENT.equals(draftMode)) {
            return ACTIVITY_MAINTENANCE_EVENT_DRAFT;
        }
        return null;
    }

    /** 工单 ID 解析：优先请求顶层字段，其次 metadata（兼容旧前端只传 metadata.workOrderId）。 */
    private String resolveWorkOrderId(AgentRunCreateRequest request) {
        if (request == null) {
            return "";
        }
        String direct = firstNotBlank(request.workOrderId(), "");
        if (!direct.isBlank()) {
            return direct;
        }
        if (request.metadata() == null) {
            return "";
        }
        Object metadataWorkOrderId = request.metadata().get("workOrderId");
        if (metadataWorkOrderId == null) {
            return "";
        }
        return String.valueOf(metadataWorkOrderId).strip();
    }

    private Map<String, Object> workOrderSubmitInput(AgentRunCreateRequest request, String discoveredDeviceModel) {
        return workOrderSubmitInput(request, discoveredDeviceModel, null);
    }

    private Map<String, Object> workOrderSubmitInput(
            AgentRunCreateRequest request,
            String discoveredDeviceModel,
            Map<String, Object> smartCreateDraft
    ) {
        Map<String, Object> input = new LinkedHashMap<>();
        Map<String, Object> metadata = new LinkedHashMap<>();
        if (request.metadata() != null) {
            metadata.putAll(request.metadata());
        }
        input.put("deviceId", request.deviceId());
        input.put("deviceModel", firstNotBlank(request.deviceModel(), discoveredDeviceModel, ""));
        input.put("deviceName", text(metadata, "deviceName", ""));
        if (isSmartCreateWorkOrderMode(request)) {
            Map<String, Object> draft = smartCreateDraft == null
                    ? fallbackSmartCreateDraft(request, List.of())
                    : smartCreateDraft;
            input.put("title", firstNotBlank(text(draft, "title", ""), "设备故障检修"));
            input.put("faultPhenomenon", firstNotBlank(
                    text(draft, "faultPhenomenon", ""),
                    smartCreateUserQuestion(request),
                    "当前设备存在待确认故障"
            ));
            input.put("aiJudgement", firstNotBlank(
                    text(draft, "aiJudgement", ""),
                    "已完成上下文整理，具体故障原因待现场确认。"
            ));
            input.put("priority", normalizePriority(text(draft, "priority", "中")));
            metadata.put("smartCreateDraft", draft);
        } else {
            String faultPhenomenon = firstNotBlank(
                    text(metadata, "faultPhenomenon", ""),
                    normalizedQuery(request));
            String aiJudgement = firstNotBlank(
                    text(metadata, "aiJudgement", ""),
                    promptTemplateService.renderOrDefault("agent_judgement", null, "Agent 已完成知识、设备和 SOP 查询，请人工确认后提交正式工单。"));
            input.put("faultPhenomenon", faultPhenomenon);
            input.put("aiJudgement", aiJudgement);
            input.put("priority", firstNotBlank(text(metadata, "priority", ""), "中"));
            String title = text(metadata, "workOrderTitle", "");
            if (!title.isBlank()) {
                input.put("title", title);
            }
        }
        Object sources = metadata.get("sources");
        if (sources != null) {
            input.put("knowledgeSources", sources);
        }
        input.put("source", "AI Agent 待确认提交");
        metadata.put("conversationId", nullToEmpty(request.conversationId()));
        metadata.put("selectedMessageIds", request.selectedMessageIds() == null ? List.of() : request.selectedMessageIds());
        input.put("metadata", metadata);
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
        output.put("workOrderId", nullToEmpty(resolveWorkOrderId(request)));
        output.put("agentType", AGENT_TYPE_WORK_ORDER_DRAFT);
        output.put("planType", planType == null ? "fixed_backend_plan" : planType);
        output.put("draftMode", nullToEmpty(resolveDraftMode(request)));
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
        String summary = buildDynamicSummary(request, executions, degraded);
        output.put("summary", summary);
        output.put("outputSummary", summary);
        Object draft = extractDraft(executions);
        if (draft != null) {
            output.put("draft", draft);
        }
        Map<String, Object> smartCreateDraft = findSmartCreateDraft(executions);
        if (smartCreateDraft != null) {
            output.put("smartCreateDraft", smartCreateDraft);
        }
        if (DRAFT_MODE_DISPOSAL.equals(resolveDraftMode(request))) {
            // 处置草案统一标识：Chat 与详情页用同一 draftId 追踪同一份草案
            output.put("draftId", "draft-" + runId);
        }
        return output;
    }

    /** 从智能开单字段判断步骤中提取模型生成的标题/故障描述，供提交步骤和最终输出复用。 */
    private Map<String, Object> findSmartCreateDraft(List<StepExecution> executions) {
        for (StepExecution execution : executions) {
            if (!STEP_TYPE_SMART_CREATE_DRAFT.equals(execution.plannedStep().stepType()) || !execution.success()) {
                continue;
            }
            Object response = extractData(execution.response());
            if (!(response instanceof Map<?, ?> responseMap)) {
                continue;
            }
            Object data = responseMap.get("data");
            if (data instanceof Map<?, ?> dataMap && dataMap.get("draft") instanceof Map<?, ?> draftMap) {
                return mapValue(draftMap);
            }
            if (responseMap.get("draft") instanceof Map<?, ?> draftMap) {
                return mapValue(draftMap);
            }
        }
        return null;
    }

    /** 从 DRAFT_GENERATE 步骤输出中提取草案对象（处置草案/维修历史草案）。 */
    private Object extractDraft(List<StepExecution> executions) {
        for (StepExecution execution : executions) {
            if (!STEP_TYPE_DRAFT_GENERATE.equals(execution.plannedStep().stepType()) || !execution.success()) {
                continue;
            }
            Object data = extractData(execution.response());
            if (data instanceof Map<?, ?> map && map.get("draft") != null) {
                return map.get("draft");
            }
            // 兼容编排器包装结构 {toolName, success, data:{draft,...}}
            if (data instanceof Map<?, ?> wrapper && wrapper.get("data") instanceof Map<?, ?> nested
                    && nested.get("draft") != null) {
                return nested.get("draft");
            }
        }
        return null;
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
                "workOrderId", nullToEmpty(run.getWorkOrderId()),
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
        Map<String, Object> output = readJsonMap(run.getOutputJson());
        emit(sink, "done", Map.of(
                "runId", run.getRunId(),
                "workOrderId", nullToEmpty(run.getWorkOrderId()),
                "status", run.getStatus(),
                "output", output,
                "outputSummary", nullToEmpty(output.get("outputSummary")),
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
            String planType,
            String workOrderId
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
