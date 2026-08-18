package com.it.g.aifix.service;

import com.it.g.aifix.dto.*;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.model.ConversationContextService;
import com.it.g.aifix.service.model.LanguageModelService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RagOrchestratorServiceTest {

    private static RagOrchestratorService buildService(PromptTemplateService promptTemplateService,
                                                       HybridRetrievalService hybridRetrievalService,
                                                       LanguageModelService languageModelService,
                                                       ImageDescriptionService imageDescriptionService,
                                                       IntentClassificationService intentClassificationService) {
        return new RagOrchestratorService(
                hybridRetrievalService,
                languageModelService,
                imageDescriptionService,
                promptTemplateService,
                intentClassificationService,
                mock(DeviceMapper.class)
        );
    }

    private static RagOrchestratorService buildService(PromptTemplateService promptTemplateService,
                                                       HybridRetrievalService hybridRetrievalService,
                                                       LanguageModelService languageModelService,
                                                       ImageDescriptionService imageDescriptionService,
                                                       IntentClassificationService intentClassificationService,
                                                       DeviceMapper deviceMapper) {
        return new RagOrchestratorService(
                hybridRetrievalService,
                languageModelService,
                imageDescriptionService,
                promptTemplateService,
                intentClassificationService,
                deviceMapper
        );
    }

    @Test
    @DisplayName("simple greeting should use template and skip retrieval")
    void simpleQuestion_shouldUseTemplate_andSkipRetrieval() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("rag_default_query"), ArgumentMatchers.isNull(), anyString()))
                .thenReturn("query");
        when(templates.renderOrDefault(eq("conversation_simple_chat"),
                ArgumentMatchers.<Map<String, String>>any(), anyString()))
                .thenReturn("hello reply");

        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("hello answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.GREETING);

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents);
        RagChatResult result = service.chat("conv-1", "hello", null, true, null, null);

        assertEquals("hello answer", result.answer());
        assertTrue(result.images().isEmpty());
        assertNull(result.retrieval());
        verify(retrieval, never()).retrieve(anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("device context must not turn a greeting into a maintenance query")
    void greetingWithDeviceContext_shouldClassifyUserQuestionOnly() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("conversation_simple_chat"),
                ArgumentMatchers.<Map<String, String>>any(), anyString()))
                .thenReturn("hello reply");

        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("hello answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.GREETING);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        when(deviceMapper.selectById(11L)).thenReturn(device("DX-2025", "DX-2025 control cabinet"));

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents, deviceMapper);
        RagChatResult result = service.chat("conv-greeting", "hello", 11L, true, null, null);

        assertEquals("hello answer", result.answer());
        ArgumentCaptor<String> classifiedQuery = ArgumentCaptor.forClass(String.class);
        verify(intents).classify(classifiedQuery.capture());
        assertEquals("hello", classifiedQuery.getValue());
        verify(retrieval, never()).retrieve(anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("irrelevant question should use irrelevant template and skip retrieval")
    void irrelevantQuestion_shouldUseTemplate_andSkipRetrieval() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("conversation_irrelevant"),
                ArgumentMatchers.<Map<String, String>>any(), anyString()))
                .thenReturn("irrelevant reply");

        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("scope answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.IRRELEVANT);

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents);
        RagChatResult result = service.chat("conv-irrelevant", "帮我写一篇关于春天的散文，要求800字", null, true, null, null);

        assertEquals("scope answer", result.answer());
        assertTrue(result.images().isEmpty());
        assertNull(result.retrieval());
        verify(retrieval, never()).retrieve(anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt());
        verify(model).chat(eq("conv-irrelevant"), anyString(), argThat(options ->
                options.effectivePrompt("x").contains("irrelevant reply")));
    }

    @Test
    @DisplayName("with evidence should use rag_system template with device variables")
    void withEvidence_shouldUseRagSystemTemplate() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("rag_default_query"), ArgumentMatchers.isNull(), anyString()))
                .thenReturn("query");
        when(templates.render(eq("rag_system"), ArgumentMatchers.<Map<String, String>>any()))
                .thenReturn("rendered template");

        RagEvidence text = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 10L, null,
                "title", "content", null, 1, 1.0, Map.of());
        RagEvidence image = new RagEvidence(
                RagEvidenceType.IMAGE, 2L, null, 100L,
                "img", "desc", "http://img", 2, 0.9, Map.of());

        HybridRetrievalResponse retrievalResponse = new HybridRetrievalResponse(
                "query", List.of(text), List.of(image), List.of(text, image));

        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(retrievalResponse);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("final answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.DEVICE);

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents);
        RagChatResult result = service.chat("conv-2", "vibration high", 1L, true, 5, 3);

        assertEquals("final answer", result.answer());
        assertEquals(retrievalResponse, result.retrieval());
        verify(templates).render(eq("rag_system"), argThat(vars ->
                vars.containsKey("text_evidence") &&
                        vars.containsKey("image_evidence") &&
                        vars.containsKey("device_model") &&
                        vars.containsKey("device_name") &&
                        vars.containsKey("query")));
    }

    @Test
    @DisplayName("contest chain: device model and fault image return traceable multimodal evidence")
    void deviceModelAndFaultImage_shouldReturnTraceableMultimodalEvidence() {
        String imageUrl = "https://example.test/fault-fan.jpg";
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.render(eq("rag_system"), ArgumentMatchers.<Map<String, String>>any()))
                .thenReturn("evidence-only prompt");

        RagEvidence text = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 10L, null,
                "DX-2025 maintenance manual", "E03: inspect the cooling fan before continuing.", null,
                4, 0.97, Map.of("source", "DX-2025 maintenance manual", "matchReason", "device model + E03"));
        RagEvidence image = new RagEvidence(
                RagEvidenceType.IMAGE, 1L, null, 100L,
                "Fault image annotation", "Fan blade damage is visible in the uploaded image.", imageUrl,
                4, 0.91, Map.of("source", "field fault image", "matchReason", "fan blade damage"));
        HybridRetrievalResponse retrievalResponse = new HybridRetrievalResponse(
                "DX-2025 E03", List.of(text), List.of(image), List.of(text, image));

        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), anyString(), eq(11L), eq(5), eq(3)))
                .thenReturn(retrievalResponse);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("Inspect the cooling fan according to the cited manual.");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        when(images.describe(imageUrl, null)).thenReturn("fault image: fan blade damage");
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.DEVICE);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        when(deviceMapper.selectById(11L)).thenReturn(device("DX-2025", "DX-2025 control cabinet"));

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents, deviceMapper);
        RagChatResult result = service.chat(
                "contest-evidence",
                "DX-2025 E03 fault diagnosis",
                11L,
                true,
                5,
                3,
                List.of(imageUrl)
        );

        assertEquals(retrievalResponse, result.retrieval());
        assertEquals(2, result.retrieval().mergedEvidences().size());
        assertEquals("DX-2025 maintenance manual", result.retrieval().mergedEvidences().get(0).metadata().get("source"));
        assertEquals("device model + E03", result.retrieval().mergedEvidences().get(0).metadata().get("matchReason"));
        verify(retrieval).retrieve(
                argThat(query -> query.contains("DX-2025")
                        && query.contains("fault image: fan blade damage")
                        && query.contains("E03")),
                argThat(constraint -> constraint.contains("DX-2025")
                        && constraint.contains("fault image: fan blade damage")
                        && constraint.contains("E03")),
                eq(11L), eq(5), eq(3));
        verify(templates).render(eq("rag_system"), argThat(vars ->
                vars.get("device_model").contains("DX-2025")
                        && vars.get("text_evidence").contains("maintenance manual")
                        && vars.get("image_evidence").contains("Fault image annotation")));
    }

    @Test
    @DisplayName("no evidence should return an explicit safe degradation without invoking the model")
    void noEvidence_shouldReturnSafeDegradationWithoutInvokingModel() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("rag_default_query"), ArgumentMatchers.isNull(), anyString()))
                .thenReturn("query");

        HybridRetrievalResponse empty = new HybridRetrievalResponse(
                "query", List.of(), List.of(), List.of());
        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(empty);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("no-evidence");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.DEVICE);

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents);
        RagChatResult result = service.chat("conv-3", "pump noise", null, true, null, null);

        assertTrue(result.answer().contains("未检索到可核验的维修依据"));
        assertTrue(result.answer().contains("未生成维修结论"));
        assertEquals(empty, result.retrieval());
        verify(model, never()).chat(any(), any(), any());
    }

    @Test
    @DisplayName("no evidence stream should emit a safe degradation without invoking the model")
    void noEvidenceStream_shouldAvoidModelInvocation() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        HybridRetrievalResponse empty = new HybridRetrievalResponse(
                "query", List.of(), List.of(), List.of());
        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(empty);
        LanguageModelService model = mock(LanguageModelService.class);
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.DEVICE);

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents);
        var emitter = service.streamChat("conv-stream", "pump noise", null, true, null, null);

        assertNotNull(emitter);
        verify(model, never()).streamChat(any(), any(), any());
    }

    @Test
    @DisplayName("device id should append model to retrieval query without whole-library fallback")
    void deviceId_shouldAppendDeviceModel_andNotFallbackToWholeLibrary() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("rag_default_query"), ArgumentMatchers.isNull(), anyString()))
                .thenReturn("query");

        HybridRetrievalResponse empty = new HybridRetrievalResponse(
                "query", List.of(), List.of(), List.of());
        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(empty);

        LanguageModelService model = mock(LanguageModelService.class);
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.DEVICE);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        when(deviceMapper.selectById(11L)).thenReturn(device("DX-2025", "DX-2025 电机控制柜"));

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents, deviceMapper);
        service.chat("conv-device", "风扇螺钉扭矩是多少？", 11L, true, 5, 3);

        verify(retrieval).retrieve(
                argThat(query -> query.contains("风扇螺钉扭矩是多少？")
                        && query.contains("设备型号：DX-2025")),
                eq("风扇螺钉扭矩是多少？"),
                eq(11L),
                eq(5),
                eq(3)
        );
        verify(retrieval, never()).retrieve(anyString(), isNull(Long.class), anyInt(), anyInt());
    }

    @Test
    @DisplayName("final prompt must use merged evidences, never pre-rerank textEvidences")
    void buildPrompt_usesMergedEvidences_notPreRerankTextEvidences() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("rag_default_query"), ArgumentMatchers.isNull(), anyString()))
                .thenReturn("query");
        when(templates.render(eq("rag_system"), ArgumentMatchers.<Map<String, String>>any()))
                .thenReturn("rendered template");

        RagEvidence preRerank = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 10L, null,
                "manual", "pre-rerank text evidence content", null, 3, 0.9D, Map.of());
        RagEvidence finalEvidence = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 11L, null,
                "manual", "final merged evidence content", null, 8, 0.95D, Map.of());
        RagEvidence finalImage = new RagEvidence(
                RagEvidenceType.IMAGE, 1L, null, 200L,
                "manual", "final merged image description", "http://img", 8, 0.8D, Map.of());
        HybridRetrievalResponse retrievalResponse = new HybridRetrievalResponse(
                "query",
                List.of(preRerank),
                List.of(finalImage),
                List.of(finalEvidence, finalImage)
        );

        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(retrievalResponse);
        when(retrieval.retrieve(anyString(), anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(retrievalResponse);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.DEVICE);

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents);
        service.chat("conv-merged", "如何安装发动机？", null, true, 5, 3);

        ArgumentCaptor<Map<String, String>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(templates).render(eq("rag_system"), varsCaptor.capture());
        Map<String, String> vars = varsCaptor.getValue();
        assertThat(vars.get("text_evidence"))
                .contains("final merged evidence content")
                .doesNotContain("pre-rerank text evidence content");
        assertThat(vars.get("image_evidence")).contains("final merged image description");
    }

    @Test
    @DisplayName("首条消息的短无关问题即使有设备上下文也不能自动当作设备问题")
    void firstTurnShortIrrelevantQuestion_withDeviceContext_shouldUseIrrelevantPathWithoutRetrieval() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("conversation_irrelevant"),
                ArgumentMatchers.<Map<String, String>>any(), anyString()))
                .thenReturn("irrelevant reply");

        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("scope answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.IRRELEVANT);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        when(deviceMapper.selectById(10L)).thenReturn(device("MOTO-001", "摩托车发动机"));

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents, deviceMapper);
        RagChatResult result = service.chat("", "一加一等于多少", 10L, true, 5, 3);

        assertEquals("scope answer", result.answer());
        assertNull(result.retrieval());
        assertTrue(result.images().isEmpty());
        // 无关问题不得触发 RAG 检索，因此不会产生引用手册。
        verifyNoInteractions(retrieval);
        verify(model).chat(eq(""), anyString(), argThat(options ->
                options.effectivePrompt("x").contains("irrelevant reply")
                        && options.safeTextEvidences().isEmpty()
                        && options.finalReferences(3).isEmpty()));
    }

    @Test
    @DisplayName("已有会话中的短追问仍按设备问题处理")
    void ongoingConversationShortFollowUp_shouldStayDevice() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("rag_default_query"), ArgumentMatchers.isNull(), anyString()))
                .thenReturn("query");
        when(templates.render(eq("rag_system"), ArgumentMatchers.<Map<String, String>>any()))
                .thenReturn("rendered template");

        HybridRetrievalResponse retrievalResponse = new HybridRetrievalResponse(
                "query", List.of(), List.of(), List.of());
        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(retrievalResponse);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.IRRELEVANT);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        when(deviceMapper.selectById(10L)).thenReturn(device("MOTO-001", "摩托车发动机"));

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents, deviceMapper);
        service.chat("conv-existing", "间隙是多少？", 10L, true, 5, 3);

        // 已有会话 + 短问句 → 仍走 DEVICE（RAG），不咨询意图模型。
        verify(intents, never()).classify(anyString());
        verify(retrieval).retrieve(anyString(), anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("短追问应带上上一轮主题进行 RAG 召回，避免无证据保守降级")
    void shortFollowUp_shouldRewriteRetrievalQueryWithConversationAnchor() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.render(eq("rag_system"), ArgumentMatchers.<Map<String, String>>any()))
                .thenReturn("rendered");

        RagEvidence text = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 10L, null, "manual", "漏油排查依据", null, 3, 0.92D, Map.of());
        HybridRetrievalResponse retrievalResponse = new HybridRetrievalResponse(
                "query", List.of(text), List.of(), List.of(text));
        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(retrievalResponse);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        ConversationContextService context = mock(ConversationContextService.class);
        when(context.recentMessagesForRetrieval("conv-follow-up")).thenReturn(List.of(
                Map.of("role", "user", "content", "摩托车发动机漏油怎么排查？"),
                Map.of("role", "assistant", "content", "先停机并检查密封部位。")));

        RagOrchestratorService service = new RagOrchestratorService(
                retrieval, model, images, templates, intents, mock(DeviceMapper.class), null, context);
        service.chat("conv-follow-up", "然后呢？", null, true, 5, 3);

        verify(retrieval).retrieve(
                argThat(query -> query.contains("上一轮用户问题：摩托车发动机漏油怎么排查？")
                        && query.contains("当前用户追问：然后呢？")),
                eq("然后呢？"),
                ArgumentMatchers.<Long>isNull(),
                eq(5),
                eq(3)
        );
        verify(context).recentMessagesForRetrieval("conv-follow-up");
    }

    @Test
    @DisplayName("引用工单应注入检索 query 与 rag 提示词，且不进 constraint 短语")
    void referencedWorkOrder_shouldInjectIntoRetrievalAndPrompt() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("rag_default_query"), ArgumentMatchers.isNull(), anyString()))
                .thenReturn("query");
        when(templates.render(eq("rag_system"), ArgumentMatchers.<Map<String, String>>any()))
                .thenReturn("rendered");

        RagEvidence text = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 10L, null, "manual", "content", null, 3, 1.0D, Map.of());
        HybridRetrievalResponse retrievalResponse = new HybridRetrievalResponse(
                "query", List.of(text), List.of(), List.of(text));

        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(retrievalResponse);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.DEVICE);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        when(deviceMapper.selectById(10L)).thenReturn(device("MOTO-001", "摩托车发动机"));
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(5L);
        workOrder.setWorkOrderNo("WO-005");
        workOrder.setProblemDesc("火花塞点火不良，启动困难");
        workOrder.setDeleted(0);
        when(workOrderMapper.selectById(5L)).thenReturn(workOrder);

        RagOrchestratorService service = buildService(
                templates, retrieval, model, images, intents, deviceMapper, workOrderMapper);
        service.chat("conv-wo", "如何排查启动困难？", 10L, true, 5, 3, List.of(), 5L);

        // 检索侧：引用工单进入召回 query，但 constraint 只用用户问题本身。
        verify(retrieval).retrieve(
                argThat(query -> query.contains("如何排查启动困难？")
                        && query.contains("现场工单：WO-005，故障现象：火花塞点火不良，启动困难")),
                eq("如何排查启动困难？"),
                eq(10L),
                eq(5),
                eq(3)
        );
        // 提示词侧：rag_system 变量携带现场工单块。
        ArgumentCaptor<Map<String, String>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(templates).render(eq("rag_system"), varsCaptor.capture());
        assertThat(varsCaptor.getValue().get("work_order_block"))
                .contains("WO-005")
                .contains("火花塞点火不良");
    }

    @Test
    @DisplayName("未引用工单时 rag 提示词不含现场工单块")
    void noWorkOrderId_shouldKeepPromptClean() {
        PromptTemplateService templates = mock(PromptTemplateService.class);
        when(templates.renderOrDefault(eq("rag_default_query"), ArgumentMatchers.isNull(), anyString()))
                .thenReturn("query");
        when(templates.render(eq("rag_system"), ArgumentMatchers.<Map<String, String>>any()))
                .thenReturn("rendered");

        RagEvidence text = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 10L, null, "manual", "content", null, 3, 1.0D, Map.of());
        HybridRetrievalResponse retrievalResponse = new HybridRetrievalResponse(
                "query", List.of(text), List.of(), List.of(text));

        HybridRetrievalService retrieval = mock(HybridRetrievalService.class);
        when(retrieval.retrieve(anyString(), ArgumentMatchers.<Long>any(), anyInt(), anyInt()))
                .thenReturn(retrievalResponse);
        LanguageModelService model = mock(LanguageModelService.class);
        when(model.chat(any(), any(), any())).thenReturn("answer");
        ImageDescriptionService images = mock(ImageDescriptionService.class);
        IntentClassificationService intents = mock(IntentClassificationService.class);
        when(intents.classify(anyString())).thenReturn(IntentClassificationService.Intent.DEVICE);

        RagOrchestratorService service = buildService(templates, retrieval, model, images, intents);
        service.chat("conv-plain", "如何更换火花塞？", null, true, 5, 3);

        ArgumentCaptor<Map<String, String>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(templates).render(eq("rag_system"), varsCaptor.capture());
        assertThat(varsCaptor.getValue().get("work_order_block")).isBlank();
    }

    private static RagOrchestratorService buildService(PromptTemplateService promptTemplateService,
                                                       HybridRetrievalService hybridRetrievalService,
                                                       LanguageModelService languageModelService,
                                                       ImageDescriptionService imageDescriptionService,
                                                       IntentClassificationService intentClassificationService,
                                                       DeviceMapper deviceMapper,
                                                       WorkOrderMapper workOrderMapper) {
        return new RagOrchestratorService(
                hybridRetrievalService,
                languageModelService,
                imageDescriptionService,
                promptTemplateService,
                intentClassificationService,
                deviceMapper,
                workOrderMapper
        );
    }

    private Device device(String model, String name) {
        Device device = new Device();
        device.setId(11L);
        device.setDeviceModel(model);
        device.setDeviceName(name);
        device.setDeleted(0);
        return device;
    }
}
