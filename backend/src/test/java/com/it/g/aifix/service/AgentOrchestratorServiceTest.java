package com.it.g.aifix.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.agent.tool.AgentTool;
import com.it.g.aifix.agent.tool.AgentToolContext;
import com.it.g.aifix.agent.tool.AgentToolRegistry;
import com.it.g.aifix.agent.tool.AgentToolResult;
import com.it.g.aifix.agent.tool.DeviceLookupAgentTool;
import com.it.g.aifix.agent.tool.KnowledgeSearchAgentTool;
import com.it.g.aifix.agent.tool.SopLookupAgentTool;
import com.it.g.aifix.agent.tool.WorkOrderSubmitAgentTool;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.AgentRunCreateRequest;
import com.it.g.aifix.dto.AgentRunDetailResponse;
import com.it.g.aifix.dto.AgentRunStartResponse;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.entity.AgentRun;
import com.it.g.aifix.entity.AgentRunStep;
import com.it.g.aifix.entity.AgentToolConfirmation;
import com.it.g.aifix.mapper.AgentRunMapper;
import com.it.g.aifix.mapper.AgentRunStepMapper;
import com.it.g.aifix.mapper.AgentToolConfirmationMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.model.LanguageModelService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AgentOrchestratorServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void createRunPersistsFixedPlanAndSucceedsWhenAllToolsSucceed() throws Exception {
        MapperFixture fixture = new MapperFixture();
        AgentOrchestratorService service = newService(
                fixture,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1"))),
                successTool(DeviceLookupAgentTool.TOOL_NAME, Map.of(
                        "devices", List.of(Map.of("deviceModel", "DX-2025", "deviceName", "控制柜"))
                )),
                successTool(SopLookupAgentTool.TOOL_NAME, Map.of("templateCode", "SOP-DX-A"))
        );

        AgentRunStartResponse response = service.createRun(request(), 7L, "user");

        assertThat(response.runId()).startsWith("run-");
        assertThat(response.status()).isEqualTo("WAITING_CONFIRMATION");
        assertThat(response.degraded()).isFalse();
        assertThat(fixture.insertedSteps).extracting(AgentRunStep::getToolName)
                .containsExactly(
                        KnowledgeSearchAgentTool.TOOL_NAME,
                        DeviceLookupAgentTool.TOOL_NAME,
                        SopLookupAgentTool.TOOL_NAME,
                        null,
                        WorkOrderSubmitAgentTool.TOOL_NAME
                );
        assertThat(latestStepStatuses(fixture.stepUpdates).values())
                .containsExactly("SUCCESS", "SUCCESS", "SUCCESS", "SUCCESS", "WAITING_CONFIRMATION");
        assertThat(fixture.runUpdates.get(fixture.runUpdates.size() - 1).getStatus()).isEqualTo("WAITING_CONFIRMATION");

        Map<String, Object> output = readMap(response.outputJson());
        assertThat(output).containsEntry("planType", "fixed_backend_plan")
                .containsEntry("degraded", false)
                .containsEntry("deviceModel", "DX-2025");
        assertThat((List<?>) output.get("pendingConfirmations")).hasSize(1);
    }

    @Test
    void toolExceptionIsAuditedSanitizedAndDoesNotStopLaterSteps() {
        MapperFixture fixture = new MapperFixture();
        CountingTool deviceTool = successTool(DeviceLookupAgentTool.TOOL_NAME, Map.of(
                "devices", List.of(Map.of("deviceModel", "DX-2025"))
        ));
        CountingTool sopTool = successTool(SopLookupAgentTool.TOOL_NAME, Map.of("templateCode", "SOP-DX-A"));
        AgentOrchestratorService service = newService(
                fixture,
                throwingTool(KnowledgeSearchAgentTool.TOOL_NAME,
                        "apiKey=SECRET-123 failed for 13812345678 and user@example.com " + "x".repeat(700)),
                deviceTool,
                sopTool
        );

        AgentRunStartResponse response = service.createRun(request(), 7L, "user");

        assertThat(response.status()).isEqualTo("WAITING_CONFIRMATION");
        assertThat(response.degraded()).isTrue();
        assertThat(deviceTool.calls).isEqualTo(1);
        assertThat(sopTool.calls).isEqualTo(1);

        Map<Integer, AgentRunStep> latestSteps = latestSteps(fixture.stepUpdates);
        AgentRunStep failedStep = latestSteps.get(1);
        assertThat(failedStep.getStatus()).isEqualTo("FAILED");
        assertThat(failedStep.getErrorMessage())
                .doesNotContain("SECRET-123")
                .doesNotContain("13812345678")
                .doesNotContain("user@example.com");
        assertThat(failedStep.getErrorMessage().length()).isLessThanOrEqualTo(500);
        assertThat(latestSteps.get(2).getStatus()).isEqualTo("SUCCESS");
        assertThat(latestSteps.get(3).getStatus()).isEqualTo("SUCCESS");
        assertThat(latestSteps.get(4).getStatus()).isEqualTo("SUCCESS");
        assertThat(latestSteps.get(5).getStatus()).isEqualTo("WAITING_CONFIRMATION");
    }

    @Test
    void partialFailuresStillGenerateStructuredDegradedOutput() throws Exception {
        MapperFixture fixture = new MapperFixture();
        AgentOrchestratorService service = newService(
                fixture,
                failureTool(KnowledgeSearchAgentTool.TOOL_NAME, "accessToken=abc123 检索不可用"),
                successTool(DeviceLookupAgentTool.TOOL_NAME, Map.of(
                        "devices", List.of(Map.of("deviceModel", "DX-2025"))
                )),
                failureTool(SopLookupAgentTool.TOOL_NAME, "未找到匹配的SOP模板")
        );

        AgentRunStartResponse response = service.createRun(request(), 7L, "user");

        Map<String, Object> output = readMap(response.outputJson());
        assertThat(response.status()).isEqualTo("WAITING_CONFIRMATION");
        assertThat(output).containsEntry("degraded", true);
        assertThat((List<?>) output.get("warnings")).hasSize(2);
        assertThat((List<?>) output.get("toolResults")).hasSize(4);
        assertThat(output.get("summary")).asString().contains("待确认");
        assertThat(fixture.runUpdates.get(fixture.runUpdates.size() - 1).getStatus()).isEqualTo("WAITING_CONFIRMATION");
    }

    @Test
    void getRunDetailReturnsRunAndOrderedSteps() {
        MapperFixture fixture = new MapperFixture();
        AgentOrchestratorService service = newService(fixture);
        AgentRun run = new AgentRun();
        run.setRunId("run-1");
        run.setConversationId("conv-1");
        run.setUserId(7L);
        run.setAgentType("WORK_ORDER_DRAFT");
        run.setStatus("SUCCEEDED");
        run.setStartedAt(LocalDateTime.now());

        AgentRunStep step = new AgentRunStep();
        step.setRunId("run-1");
        step.setStepIndex(1);
        step.setStepType("TOOL_CALL");
        step.setToolName(KnowledgeSearchAgentTool.TOOL_NAME);
        step.setStatus("SUCCESS");
        when(fixture.runMapper.selectOne(any())).thenReturn(run);
        when(fixture.stepMapper.selectList(any())).thenReturn(List.of(step));

        AgentRunDetailResponse detail = service.getRunDetail("run-1");

        assertThat(detail.runId()).isEqualTo("run-1");
        assertThat(detail.steps()).hasSize(1);
        assertThat(detail.steps().get(0).toolName()).isEqualTo(KnowledgeSearchAgentTool.TOOL_NAME);
    }

    @Test
    void getRunDetailForCurrentUserRejectsOtherUsersRun() {
        MapperFixture fixture = new MapperFixture();
        AgentOrchestratorService service = newService(fixture);
        AgentRun run = new AgentRun();
        run.setRunId("run-1");
        run.setUserId(99L);
        run.setAgentType("WORK_ORDER_DRAFT");
        run.setStatus("SUCCEEDED");
        when(fixture.runMapper.selectOne(any())).thenReturn(run);

        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("user")));
        try {
            assertThatThrownBy(() -> service.getRunDetailForCurrentUser("run-1"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("无权访问");
        } finally {
            UserContextHolder.clear();
        }
    }

    @Test
    void cancelRunForCurrentUserMarksRunCancelledIdempotently() {
        MapperFixture fixture = new MapperFixture();
        AgentOrchestratorService service = newService(fixture);
        AgentRun run = new AgentRun();
        run.setRunId("run-9");
        run.setUserId(7L);
        run.setStatus("RUNNING");
        when(fixture.runMapper.selectOne(any())).thenReturn(run);

        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("user")));
        try {
            AgentRunDetailResponse cancelled = service.cancelRunForCurrentUser("run-9");
            assertThat(cancelled.status()).isEqualTo("CANCELLED");
            assertThat(cancelled.finishedAt()).isNotNull();
            assertThat(fixture.runUpdates).isNotEmpty();

            // 幂等：终态再次取消不再更新
            int updates = fixture.runUpdates.size();
            run.setStatus("CANCELLED");
            service.cancelRunForCurrentUser("run-9");
            assertThat(fixture.runUpdates.size()).isEqualTo(updates);
        } finally {
            UserContextHolder.clear();
        }
    }

    @Test
    void listActiveRunsByWorkOrderReturnsOnlyNonTerminalRuns() {
        MapperFixture fixture = new MapperFixture();
        AgentOrchestratorService service = newService(fixture);
        AgentRun active = new AgentRun();
        active.setRunId("run-10");
        active.setUserId(7L);
        active.setStatus("RUNNING");
        AgentRun waiting = new AgentRun();
        waiting.setRunId("run-11");
        waiting.setUserId(7L);
        waiting.setStatus("WAITING_CONFIRMATION");
        when(fixture.runMapper.selectList(any())).thenReturn(List.of(active, waiting));
        when(fixture.stepMapper.selectList(any())).thenReturn(List.of());

        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("user")));
        try {
            List<AgentRunDetailResponse> runs = service.listActiveRunsByWorkOrderForCurrentUser("9");
            assertThat(runs).hasSize(2);
            assertThat(runs).extracting(AgentRunDetailResponse::runId)
                    .containsExactly("run-10", "run-11");
        } finally {
            UserContextHolder.clear();
        }
    }

    @Test
    void streamNewRunEmitsStableAuditableEvents() {
        MapperFixture fixture = new MapperFixture();
        AgentOrchestratorService service = newServiceWithDirectExecutor(
                fixture,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1"))),
                successTool(DeviceLookupAgentTool.TOOL_NAME, Map.of(
                        "devices", List.of(Map.of("deviceModel", "DX-2025"))
                )),
                successTool(SopLookupAgentTool.TOOL_NAME, Map.of("templateCode", "SOP-DX-A"))
        );
        List<String> eventNames = new ArrayList<>();
        List<Object> payloads = new ArrayList<>();

        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("user")));
        try {
            service.streamNewRun(request(), new AgentOrchestratorService.AgentRunEventSink() {
                @Override
                public void emit(String eventName, Object payload) {
                    eventNames.add(eventName);
                    payloads.add(payload);
                }

                @Override
                public void complete() {
                    eventNames.add("complete");
                }
            });
        } finally {
            UserContextHolder.clear();
        }

        assertThat(eventNames).contains("run", "step_started", "step_finished", "confirmation_required", "done", "complete");
        assertThat(eventNames.get(0)).isEqualTo("run");
        assertThat(eventNames).doesNotContain("tool_call", "tool_result", "draft");
        assertThat(payloads).allSatisfy(payload -> assertThat(payload).asString().doesNotContain("Exception", "at com."));
    }

    private AgentOrchestratorService newService(MapperFixture fixture, AgentTool... tools) {
        return newService(fixture, false, tools);
    }

    private AgentOrchestratorService newServiceWithDirectExecutor(MapperFixture fixture, AgentTool... tools) {
        return newService(fixture, true, tools);
    }

    private AgentOrchestratorService newService(MapperFixture fixture, boolean directExecutor, AgentTool... tools) {
        List<AgentTool> registeredTools = new ArrayList<>(List.of(tools));
        registeredTools.add(sideEffectTool(WorkOrderSubmitAgentTool.TOOL_NAME));
        AgentToolRegistry registry = new AgentToolRegistry(registeredTools);
        AgentToolConfirmationService confirmationService = new AgentToolConfirmationService(
                fixture.confirmationMapper,
                fixture.runMapper,
                fixture.stepMapper,
                registry,
                objectMapper
        );
        LanguageModelService mockLlm = mock(LanguageModelService.class);
        when(mockLlm.chat(any(), any())).thenThrow(new RuntimeException("LLM unavailable in test"));
        PromptTemplateService promptTemplateService = mock(PromptTemplateService.class);
        when(promptTemplateService.renderOrDefault(any(), any(), any())).thenAnswer(invocation -> invocation.getArgument(2));
        return new AgentOrchestratorService(
                fixture.runMapper,
                fixture.stepMapper,
                registry,
                confirmationService,
                mockLlm,
                objectMapper,
                directExecutor ? Runnable::run : null,
                promptTemplateService
        );
    }

    private AgentRunCreateRequest request() {
        return new AgentRunCreateRequest(
                "conv-1",
                "E03 温升异常",
                1001L,
                null,
                "A",
                List.of("msg-1"),
                Map.of("source", "test"),
                null
        );
    }

    private CountingTool successTool(String name, Object data) {
        return new CountingTool(name, AgentToolResult.success(name, data), null);
    }

    private CountingTool failureTool(String name, String message) {
        return new CountingTool(name, AgentToolResult.failure(name, 500, message), null);
    }

    private CountingTool throwingTool(String name, String message) {
        return new CountingTool(name, null, new IllegalStateException(message));
    }

    private CountingTool sideEffectTool(String name) {
        return new CountingTool(name, AgentToolResult.success(name, Map.of()), null, true);
    }

    private Map<String, Object> readMap(String json) throws Exception {
        return objectMapper.readValue(json, new TypeReference<>() {
        });
    }

    private Map<Integer, String> latestStepStatuses(List<AgentRunStep> steps) {
        Map<Integer, String> statuses = new LinkedHashMap<>();
        for (AgentRunStep step : steps) {
            statuses.put(step.getStepIndex(), step.getStatus());
        }
        return statuses;
    }

    private Map<Integer, AgentRunStep> latestSteps(List<AgentRunStep> steps) {
        Map<Integer, AgentRunStep> latest = new LinkedHashMap<>();
        for (AgentRunStep step : steps) {
            latest.put(step.getStepIndex(), step);
        }
        return latest;
    }

    @Test
    void malformedLlmPlanOutputFallsBackToFixedPlan() throws Exception {
        MapperFixture fixture = new MapperFixture();
        LanguageModelService garbageLlm = mock(LanguageModelService.class);
        when(garbageLlm.chat(any(), any())).thenReturn("这个任务应该先查知识库再开单，具体步骤你自己看着办。");
        AgentOrchestratorService service = newServiceWithLlm(
                fixture,
                garbageLlm,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1"))),
                successTool(DeviceLookupAgentTool.TOOL_NAME, Map.of("devices", List.of(Map.of("deviceModel", "DX-2025")))),
                successTool(SopLookupAgentTool.TOOL_NAME, Map.of("templateCode", "SOP-DX-A"))
        );

        AgentRunStartResponse response = service.createRun(request(), 7L, "user");

        assertThat(response.status()).isEqualTo("WAITING_CONFIRMATION");
        assertThat(fixture.insertedSteps).extracting(AgentRunStep::getToolName)
                .containsExactly(
                        KnowledgeSearchAgentTool.TOOL_NAME,
                        DeviceLookupAgentTool.TOOL_NAME,
                        SopLookupAgentTool.TOOL_NAME,
                        null,
                        WorkOrderSubmitAgentTool.TOOL_NAME
                );
        Map<String, Object> output = readMap(response.outputJson());
        assertThat(output).containsEntry("planType", "fixed_backend_plan");
    }

    @Test
    void emptyJsonArrayLlmPlanFallsBackToFixedPlan() throws Exception {
        MapperFixture fixture = new MapperFixture();
        LanguageModelService emptyLlm = mock(LanguageModelService.class);
        when(emptyLlm.chat(any(), any())).thenReturn("[]");
        AgentOrchestratorService service = newServiceWithLlm(
                fixture,
                emptyLlm,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1")))
        );

        AgentRunStartResponse response = service.createRun(request(), 7L, "user");

        Map<String, Object> output = readMap(response.outputJson());
        assertThat(output).containsEntry("planType", "fixed_backend_plan");
        assertThat(fixture.insertedSteps).extracting(AgentRunStep::getToolName)
                .containsExactly(
                        KnowledgeSearchAgentTool.TOOL_NAME,
                        DeviceLookupAgentTool.TOOL_NAME,
                        SopLookupAgentTool.TOOL_NAME,
                        null,
                        WorkOrderSubmitAgentTool.TOOL_NAME
                );
    }

    @Test
    void smartCreateModeEnforcesHumanConfirmedSubmitWhenPlannerOmitsWriteTool() throws Exception {
        MapperFixture fixture = new MapperFixture();
        LanguageModelService planner = mock(LanguageModelService.class);
        when(planner.chatWithoutTrace(any(), any())).thenReturn(
                "{\"title\":\"控制柜 E03 温升异常\",\"faultPhenomenon\":\"设备出现 E03 温升告警并持续升温\",\"aiJudgement\":\"疑似散热风道异常，需现场确认风量与温度\",\"priority\":\"高\"}");
        AgentOrchestratorService service = newServiceWithLlm(
                fixture,
                planner,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1")))
        );
        AgentRunCreateRequest smartCreateRequest = new AgentRunCreateRequest(
                "conv-smart-create",
                "请根据当前设备问题智能新建一张维修工单。用户问题：E03 温升异常。检修建议：检查散热风道。",
                1001L,
                "DX-2025",
                "A",
                List.of(),
                Map.of(
                        "mode", "SMART_CREATE_WORK_ORDER",
                        "deviceName", "控制柜",
                        "userQuestion", "E03 温升异常",
                        "assistantAnswer", "检查散热风道并确认温度变化",
                        "sources", List.of(Map.of("title", "设备维修手册", "page", "4"))
                ),
                null
        );

        AgentRunStartResponse response = service.createRun(smartCreateRequest, 7L, "user");

        assertThat(response.status()).isEqualTo("WAITING_CONFIRMATION");
        assertThat(fixture.insertedSteps).extracting(AgentRunStep::getToolName)
                .containsExactly(KnowledgeSearchAgentTool.TOOL_NAME, "smart_create_work_order_draft", null, WorkOrderSubmitAgentTool.TOOL_NAME);
        AgentRunStep submittedStep = latestSteps(fixture.stepUpdates).get(4);
        Map<String, Object> submitRequest = readMap(submittedStep.getRequestJson());
        assertThat(submitRequest).containsEntry("title", "控制柜 E03 温升异常")
                .containsEntry("faultPhenomenon", "设备出现 E03 温升告警并持续升温")
                .containsEntry("aiJudgement", "疑似散热风道异常，需现场确认风量与温度")
                .containsEntry("priority", "高");
        Map<String, Object> output = readMap(response.outputJson());
        assertThat(output).containsEntry("planType", "smart_create_work_order")
                .containsKey("smartCreateDraft");

        ArgumentCaptor<ChatGenerationOptions> optionsCaptor = ArgumentCaptor.forClass(ChatGenerationOptions.class);
        org.mockito.Mockito.verify(planner).chatWithoutTrace(any(), optionsCaptor.capture());
        assertThat(optionsCaptor.getValue().modelPrompt())
                .contains("E03 温升异常", "检查散热风道并确认温度变化", "设备维修手册", "知识库检索证据");
    }

    @Test
    void markdownCodeBlockLlmPlanIsParsedAsDynamicPlan() throws Exception {
        MapperFixture fixture = new MapperFixture();
        LanguageModelService markdownLlm = mock(LanguageModelService.class);
        when(markdownLlm.chatWithoutTrace(any(), any())).thenReturn("""
                好的，我的规划如下：
                ```json
                [{"tool": "knowledge_search", "reason": "查询维修手册"}]
                ```
                """);
        AgentOrchestratorService service = newServiceWithLlm(
                fixture,
                markdownLlm,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1")))
        );

        AgentRunStartResponse response = service.createRun(request(), 7L, "user");

        assertThat(fixture.insertedSteps).extracting(AgentRunStep::getToolName)
                .containsExactly(KnowledgeSearchAgentTool.TOOL_NAME, null);
        Map<String, Object> output = readMap(response.outputJson());
        assertThat(output).containsEntry("planType", "dynamic_llm_plan");
        assertThat(response.status()).isEqualTo("SUCCEEDED");
    }

    @Test
    void unknownToolInLlmPlanIsSkippedWithoutCrash() throws Exception {
        MapperFixture fixture = new MapperFixture();
        LanguageModelService unknownToolLlm = mock(LanguageModelService.class);
        when(unknownToolLlm.chatWithoutTrace(any(), any())).thenReturn(
                "[{\"tool\":\"not_a_real_tool\",\"reason\":\"x\"},{\"tool\":\"knowledge_search\",\"reason\":\"y\"}]");
        AgentOrchestratorService service = newServiceWithLlm(
                fixture,
                unknownToolLlm,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1")))
        );

        AgentRunStartResponse response = service.createRun(request(), 7L, "user");

        assertThat(fixture.insertedSteps).extracting(AgentRunStep::getToolName)
                .containsExactly(KnowledgeSearchAgentTool.TOOL_NAME, null);
        assertThat(response.status()).isEqualTo("SUCCEEDED");
        assertThat(response.degraded()).isFalse();
    }

    @Test
    void draftModeExcludesWorkOrderSubmitFromFixedPlan() throws Exception {
        MapperFixture fixture = new MapperFixture();
        AgentOrchestratorService service = newService(
                fixture,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1"))),
                successTool(DeviceLookupAgentTool.TOOL_NAME, Map.of("device", Map.of("id", 1001L))),
                successTool(SopLookupAgentTool.TOOL_NAME, Map.of("content", List.of(Map.of("id", "s1", "title", "停机断电"))))
        );
        AgentRunCreateRequest draftRequest = new AgentRunCreateRequest(
                "conv-2", "工单 9，请生成该工单的 SOP 检修步骤", 1001L, null, "A",
                List.of("msg-1"), Map.of("workOrderId", "9", "source", "work-order-detail", "mode", "draft"), "9");

        AgentRunStartResponse response = service.createRun(draftRequest, 7L, "user");

        assertThat(fixture.insertedSteps).extracting(AgentRunStep::getToolName)
                .doesNotContain(WorkOrderSubmitAgentTool.TOOL_NAME)
                .contains(KnowledgeSearchAgentTool.TOOL_NAME, SopLookupAgentTool.TOOL_NAME, null);
        assertThat(response.status()).isEqualTo("SUCCEEDED");
        assertThat(response.degraded()).isFalse();
        Map<String, Object> output = readMap(response.outputJson());
        assertThat(output).containsEntry("draftMode", "DRAFT_SOP").containsEntry("workOrderId", "9");
        assertThat(response.workOrderId()).isEqualTo("9");
        assertThat(fixture.runUpdates.get(fixture.runUpdates.size() - 1).getWorkOrderId()).isEqualTo("9");
    }

    @Test
    void disposalDraftModeRunsDraftGenerateStepAndProducesStructuredDraft() throws Exception {
        MapperFixture fixture = new MapperFixture();
        LanguageModelService llm = mock(LanguageModelService.class);
        when(llm.chatWithoutTrace(any(), any())).thenReturn("""
                {"cause":"密封垫圈老化失效","steps":[{"title":"停机断电","content":"断开主电源","risk":"高","required":true,"safetyChecks":["设备已停机"]}],"materials":"密封垫圈","riskReminder":"断电后作业"}
                """);
        AgentOrchestratorService service = newServiceWithLlm(
                fixture,
                llm,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1"))),
                successTool(DeviceLookupAgentTool.TOOL_NAME, Map.of("devices", List.of(Map.of("deviceModel", "DX-2025")))),
                successTool(SopLookupAgentTool.TOOL_NAME, Map.of("templateCode", "SOP-DX-A"))
        );
        AgentRunCreateRequest draftRequest = new AgentRunCreateRequest(
                "conv-3", "请把以上建议整理成处置草案", 1001L, null, "A",
                List.of(), Map.of("mode", "DRAFT_DISPOSAL", "workOrderId", "9", "sources", List.of(Map.of("title", "维修手册", "page", "3"))), "9");

        AgentRunStartResponse response = service.createRun(draftRequest, 7L, "user");

        assertThat(fixture.insertedSteps).extracting(AgentRunStep::getToolName)
                .doesNotContain(WorkOrderSubmitAgentTool.TOOL_NAME);
        assertThat(fixture.insertedSteps)
                .anySatisfy(step -> assertThat(step.getStepType()).isEqualTo("DRAFT_GENERATE"));
        Map<String, Object> output = readMap(response.outputJson());
        assertThat(output).containsEntry("draftMode", "DRAFT_DISPOSAL")
                .containsEntry("workOrderId", "9")
                .containsKey("outputSummary")
                .containsKey("draftId");
        assertThat(String.valueOf(output.get("draftId"))).startsWith("draft-");
        Object draft = output.get("draft");
        assertThat(draft).isInstanceOf(Map.class);
        assertThat((Map<String, Object>) draft).containsKey("cause").containsKey("steps").containsKey("materials").containsKey("riskReminder");
    }

    @Test
    void sopLookupMissingBaselineTriggersAiDraftGeneration() throws Exception {
        MapperFixture fixture = new MapperFixture();
        LanguageModelService llm = mock(LanguageModelService.class);
        when(llm.chatWithoutTrace(any(), any())).thenReturn("""
                [{"id":"ai-1","title":"AI 生成步骤","content":"按证据检查","risk":"中","required":true,"safetyChecks":[],"measurementFields":[],"acceptanceCriteria":[]}]
                """);
        AgentOrchestratorService service = newServiceWithLlm(
                fixture,
                llm,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1"))),
                successTool(DeviceLookupAgentTool.TOOL_NAME, Map.of("devices", List.of(Map.of("deviceModel", "DX-2025")))),
                successTool(SopLookupAgentTool.TOOL_NAME, Map.of(
                        "missing", true,
                        "sourceLabel", "通用安全兜底",
                        "sourceLevel", 5,
                        "content", List.of(Map.of("id", "baseline-1", "title", "停机与安全隔离确认"))
                ))
        );
        AgentRunCreateRequest draftRequest = new AgentRunCreateRequest(
                "conv-5", "请生成该工单的 SOP", 1001L, null, "A",
                List.of(), Map.of("mode", "DRAFT_SOP", "workOrderId", "9"), "9");

        AgentRunStartResponse response = service.createRun(draftRequest, 7L, "user");

        assertThat(response.status()).isEqualTo("SUCCEEDED");
        Map<String, Object> output = readMap(response.outputJson());
        assertThat((List<?>) output.get("toolResults")).anySatisfy(item -> {
            Map<?, ?> result = (Map<?, ?>) item;
            if ("sop_lookup".equals(result.get("toolName"))) {
                Map<?, ?> data = (Map<?, ?>) result.get("data");
                // 模板缺失：AI 在基线之上生成建议草案，而不是直接返回基线
                assertThat(data.get("source")).isEqualTo("llm_generated");
                assertThat(data.get("baselineMissing")).isEqualTo(true);
                assertThat(data.get("baselineSteps")).isNotNull();
            }
        });
    }

    @Test
    void draftSopModeWithExistingTemplateGeneratesAiReviewDraft() throws Exception {
        MapperFixture fixture = new MapperFixture();
        LanguageModelService llm = mock(LanguageModelService.class);
        when(llm.chatWithoutTrace(any(), any())).thenReturn("""
                [{"id":"ai-1","title":"AI 复核步骤","content":"按证据优化","risk":"中","required":true,"safetyChecks":[],"measurementFields":[],"acceptanceCriteria":[]}]
                """);
        AgentOrchestratorService service = newServiceWithLlm(
                fixture,
                llm,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1"))),
                successTool(DeviceLookupAgentTool.TOOL_NAME, Map.of("devices", List.of(Map.of("deviceModel", "DX-2025")))),
                successTool(SopLookupAgentTool.TOOL_NAME, Map.of(
                        "templateId", 2L,
                        "sourceLabel", "模板 v1.0",
                        "sourceLevel", 1,
                        "missing", false,
                        "content", List.of(Map.of("id", "t1", "title", "停机、断电与挂牌隔离", "risk", "高"))
                ))
        );
        AgentRunCreateRequest draftRequest = new AgentRunCreateRequest(
                "conv-6", "请复核并更新该工单的 SOP", 1001L, null, "A",
                List.of(), Map.of("mode", "DRAFT_SOP", "workOrderId", "9"), "9");

        AgentRunStartResponse response = service.createRun(draftRequest, 7L, "user");

        assertThat(response.status()).isEqualTo("SUCCEEDED");
        Map<String, Object> output = readMap(response.outputJson());
        assertThat((List<?>) output.get("toolResults")).anySatisfy(item -> {
            Map<?, ?> result = (Map<?, ?>) item;
            if ("sop_lookup".equals(result.get("toolName"))) {
                Map<?, ?> data = (Map<?, ?>) result.get("data");
                // 有正式模板时：AI 复核更新，仍产出 AI 草案（不直接透传模板）
                assertThat(data.get("source")).isEqualTo("llm_generated");
                assertThat(data.get("baselineMissing")).isEqualTo(false);
                assertThat(data.get("templateSteps")).isNotNull();
            }
        });
    }

    @Test
    void maintenanceEventDraftModeRunsDraftGenerateStepWithoutWorkOrderSubmit() throws Exception {
        MapperFixture fixture = new MapperFixture();
        LanguageModelService llm = mock(LanguageModelService.class);
        when(llm.chatWithoutTrace(any(), any())).thenReturn("""
                {"failureMode":"轴承振动","failureComponent":"水泵总成","rootCause":"轴承润滑不足","repairAction":"更换轴承并复测","effectiveness":"RESOLVED","repeatFailure":false}
                """);
        AgentOrchestratorService service = newServiceWithLlm(
                fixture,
                llm,
                successTool(KnowledgeSearchAgentTool.TOOL_NAME, Map.of("evidences", List.of("manual-1"))),
                successTool(SopLookupAgentTool.TOOL_NAME, Map.of("templateCode", "SOP-DX-A"))
        );
        AgentRunCreateRequest draftRequest = new AgentRunCreateRequest(
                "conv-4", "请生成维修历史草案", 1001L, null, "A",
                List.of(), Map.of("mode", "DRAFT_MAINTENANCE_EVENT", "workOrderId", "9"), "9");

        AgentRunStartResponse response = service.createRun(draftRequest, 7L, "user");

        assertThat(fixture.insertedSteps).extracting(AgentRunStep::getToolName)
                .doesNotContain(WorkOrderSubmitAgentTool.TOOL_NAME);
        Map<String, Object> output = readMap(response.outputJson());
        assertThat(output).containsEntry("draftMode", "DRAFT_MAINTENANCE_EVENT");
        Object draft = output.get("draft");
        assertThat(draft).isInstanceOf(Map.class);
        assertThat((Map<String, Object>) draft).containsKey("failureMode").containsKey("rootCause");
    }

    private AgentOrchestratorService newServiceWithLlm(
            MapperFixture fixture, LanguageModelService llm, AgentTool... tools) {
        List<AgentTool> registeredTools = new ArrayList<>(List.of(tools));
        registeredTools.add(sideEffectTool(WorkOrderSubmitAgentTool.TOOL_NAME));
        AgentToolRegistry registry = new AgentToolRegistry(registeredTools);
        AgentToolConfirmationService confirmationService = new AgentToolConfirmationService(
                fixture.confirmationMapper,
                fixture.runMapper,
                fixture.stepMapper,
                registry,
                objectMapper
        );
        PromptTemplateService promptTemplateService = mock(PromptTemplateService.class);
        when(promptTemplateService.renderOrDefault(any(), any(), any())).thenAnswer(invocation -> invocation.getArgument(2));
        return new AgentOrchestratorService(
                fixture.runMapper,
                fixture.stepMapper,
                registry,
                confirmationService,
                llm,
                objectMapper,
                true ? Runnable::run : null,
                promptTemplateService
        );
    }

    private AgentRun copyRun(AgentRun source) {
        AgentRun copy = new AgentRun();
        copy.setId(source.getId());
        copy.setRunId(source.getRunId());
        copy.setWorkOrderId(source.getWorkOrderId());
        copy.setStatus(source.getStatus());
        copy.setOutputJson(source.getOutputJson());
        copy.setErrorMessage(source.getErrorMessage());
        copy.setStartedAt(source.getStartedAt());
        copy.setFinishedAt(source.getFinishedAt());
        return copy;
    }

    private AgentRunStep copyStep(AgentRunStep source) {
        AgentRunStep copy = new AgentRunStep();
        copy.setId(source.getId());
        copy.setRunId(source.getRunId());
        copy.setStepIndex(source.getStepIndex());
        copy.setStepType(source.getStepType());
        copy.setToolName(source.getToolName());
        copy.setStatus(source.getStatus());
        copy.setRequestJson(source.getRequestJson());
        copy.setResponseJson(source.getResponseJson());
        copy.setErrorMessage(source.getErrorMessage());
        copy.setStartedAt(source.getStartedAt());
        copy.setFinishedAt(source.getFinishedAt());
        return copy;
    }

    private class MapperFixture {
        private final AgentRunMapper runMapper = mock(AgentRunMapper.class);
        private final AgentRunStepMapper stepMapper = mock(AgentRunStepMapper.class);
        private final AgentToolConfirmationMapper confirmationMapper = mock(AgentToolConfirmationMapper.class);
        private final List<AgentRun> runUpdates = new ArrayList<>();
        private final List<AgentRunStep> insertedSteps = new ArrayList<>();
        private final List<AgentRunStep> stepUpdates = new ArrayList<>();

        MapperFixture() {
            AtomicLong stepIds = new AtomicLong(1);
            when(runMapper.insert(any(AgentRun.class))).thenAnswer(invocation -> {
                AgentRun run = invocation.getArgument(0, AgentRun.class);
                run.setId(1L);
                return 1;
            });
            when(runMapper.updateById(any(AgentRun.class))).thenAnswer(invocation -> {
                runUpdates.add(copyRun(invocation.getArgument(0, AgentRun.class)));
                return 1;
            });
            when(stepMapper.insert(any(AgentRunStep.class))).thenAnswer(invocation -> {
                AgentRunStep step = invocation.getArgument(0, AgentRunStep.class);
                step.setId(stepIds.getAndIncrement());
                insertedSteps.add(copyStep(step));
                return 1;
            });
            when(stepMapper.updateById(any(AgentRunStep.class))).thenAnswer(invocation -> {
                stepUpdates.add(copyStep(invocation.getArgument(0, AgentRunStep.class)));
                return 1;
            });
            when(confirmationMapper.insert(any(AgentToolConfirmation.class))).thenAnswer(invocation -> 1);
        }
    }

    private static class CountingTool implements AgentTool {
        private final String name;
        private final AgentToolResult result;
        private final RuntimeException exception;
        private final boolean requiresConfirmation;
        private int calls;

        private CountingTool(String name, AgentToolResult result, RuntimeException exception) {
            this(name, result, exception, false);
        }

        private CountingTool(String name, AgentToolResult result, RuntimeException exception, boolean requiresConfirmation) {
            this.name = name;
            this.result = result;
            this.exception = exception;
            this.requiresConfirmation = requiresConfirmation;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public String description() {
            return name;
        }

        @Override
        public boolean requiresConfirmation() {
            return requiresConfirmation;
        }

        @Override
        public AgentToolResult execute(AgentToolContext context, Map<String, Object> input) {
            calls++;
            if (exception != null) {
                throw exception;
            }
            return result;
        }
    }
}
