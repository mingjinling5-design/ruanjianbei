package com.it.g.aifix.service;

import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagChatResult;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.model.LanguageModelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
public class RagOrchestratorService {
    private static final Logger log = LoggerFactory.getLogger(RagOrchestratorService.class);

    private static final int DEFAULT_TEXT_TOP_K = 5;
    private static final int DEFAULT_IMAGE_TOP_K = 3;
    private static final int MAX_TEXT_CHARS = 1200;
    private static final int MAX_IMAGE_CHARS = 800;

    private static final String FALLBACK_DEFAULT_QUERY = "请给出设备维修建议。";
    private static final String FALLBACK_DIRECT_CHAT = """
            你是专业设备检修问答助手。当前用户未启用知识库检索，请直接回答用户问题。
            要求：
            1. 可以基于通用检修经验给出建议；涉及具体设备参数、扭矩、接线、拆装顺序时，必须提示以现场手册和规程为准。
            2. 如果问题与设备检修无关，请礼貌引导用户回到设备维修话题。
            3. 禁止使用 Markdown 格式，使用纯文本。
            4. 回复要简洁、清楚、可执行。
            %s

            用户问题：
            %s
            """;
    private static final String FALLBACK_RAG_SYSTEM = """
            你是专业设备维修问答助手。请严格基于下面的文本证据和图片证据回答用户问题；回答对象是一线检修人员，语言要直接、短句、可执行。
            核心要求：
            1. 不得编造手册中没有的参数、规格或操作步骤。
            2. 正文不要输出 [TXT-...]、{IMG:...}、依据、参考图片、证据清单；证据由前端“引用知识库”按钮展示。
            3. 如果证据不足，只用一句话说明“该设备型号需现场手册复核”。
            4. 如果设备正在运行、带电、高温或有运动部件，第一句必须提醒停机、断电或熄火、冷却、防误启动。
            5. 全文建议不超过 350 字。
            6. 不要输出“初步判断、可能原因、风险等级、建议检查项、是否生成作业指导”等模板标题。

            文本证据：
            %s

            图片证据：
            %s
            %s

            现场工单：
            %s

            用户问题：
            %s
            """;
    private static final String NO_EVIDENCE_DEGRADED_ANSWER = """
            当前知识库未检索到可核验的维修依据，系统已进入保守降级模式，未生成维修结论。
            请补充设备型号、故障现象、铭牌或现场图片；涉及带电、运转或高温设备时，先停机、断电并完成安全许可，再以现场手册和具备资质人员复核为准。
            """;
    private static final String FALLBACK_IRRELEVANT_CHAT = """
            你是 Aifix 设备检修智能助手，专注于工业设备维修问答。
            当前问题与设备维修无关。请礼貌说明你的专业范围是设备维修，不要回答无关内容，并引导用户提出设备相关问题。
            可参考的问题：如何检查电机轴承磨损；水泵振动异常怎么处理；变压器油温升高是什么原因。
            禁止使用 Markdown 格式，使用纯文本。

            用户问题：
            %s
            """;
    private final HybridRetrievalService hybridRetrievalService;
    private final LanguageModelService languageModelService;
    private final ImageDescriptionService imageDescriptionService;
    private final PromptTemplateService promptTemplateService;
    private final IntentClassificationService intentClassificationService;
    private final DeviceMapper deviceMapper;
    private final WorkOrderMapper workOrderMapper;

    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService,
            IntentClassificationService intentClassificationService,
            DeviceMapper deviceMapper
    ) {
        this(hybridRetrievalService, languageModelService, imageDescriptionService,
                promptTemplateService, intentClassificationService, deviceMapper, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService,
            IntentClassificationService intentClassificationService,
            DeviceMapper deviceMapper,
            WorkOrderMapper workOrderMapper
    ) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.languageModelService = languageModelService;
        this.imageDescriptionService = imageDescriptionService;
        this.promptTemplateService = promptTemplateService;
        this.intentClassificationService = intentClassificationService;
        this.deviceMapper = deviceMapper;
        this.workOrderMapper = workOrderMapper;
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK) {
        return streamChat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, List.of());
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK,
                                 List<String> imageUrls) {
        return streamChat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, imageUrls, null);
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK,
                                 List<String> imageUrls, Long workOrderId) {
        List<String> safeImageUrls = sanitizeImageUrls(imageUrls);
        String imageInsight = extractImageInsights(safeImageUrls);
        DeviceContext deviceContext = resolveDeviceContext(deviceId);
        WorkOrderContext workOrderContext = resolveWorkOrderContext(workOrderId);

        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        IntentClassificationService.Intent intent = classifyIntent(
                // Classify only the user's question. Device metadata is retrieval context,
                // not user intent; including it makes every workbench message look like DEVICE.
                buildRetrievalQuery(normalizedQuery, imageInsight),
                conversationId,
                deviceContext
        );
        if (intent == IntentClassificationService.Intent.GREETING) {
            log.info("检测到问候/简单闲聊，跳过RAG检索: {}", normalizedQuery);
            String simplePrompt = promptTemplateService.renderOrDefault("conversation_simple_chat", Map.of("query", normalizedQuery), "你好，我是设备检修助手。");
            return languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(simplePrompt, List.of(), null, safeImageUrls)
            );
        }
        if (intent == IntentClassificationService.Intent.IRRELEVANT) {
            log.info("检测到非设备检修问题，跳过RAG检索: {}", normalizedQuery);
            String irrelevantPrompt = buildIrrelevantPrompt(normalizedQuery);
            return languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(irrelevantPrompt, List.of(), null, safeImageUrls)
            );
        }
        if (Boolean.FALSE.equals(useKnowledge)) {
            log.info("用户关闭知识库检索，使用直连对话prompt: {}", normalizedQuery);
            String directPrompt = buildDirectPrompt(normalizedQuery, imageInsight);
            return languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(directPrompt, List.of(), null, safeImageUrls)
            );
        }

        String constraintQuery = buildRetrievalQuery(query, imageInsight);
        String retrievalQuery = buildRetrievalQuery(query, imageInsight, deviceContext, workOrderContext);
        HybridRetrievalResponse retrieval = retrieve(
                retrievalQuery, constraintQuery, deviceId, useKnowledge, topK, imageTopK);
        if (!hasEvidence(retrieval)) {
            return streamNoEvidenceDegradation();
        }
        String modelPrompt = buildPrompt(query, imageInsight, retrieval, deviceContext, workOrderContext);
        return languageModelService.streamChat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences(), retrieval, safeImageUrls)
        );
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK) {
        return chat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, List.of());
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK,
                              List<String> imageUrls) {
        return chat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, imageUrls, null);
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK,
                              List<String> imageUrls, Long workOrderId) {
        List<String> safeImageUrls = sanitizeImageUrls(imageUrls);
        String imageInsight = extractImageInsights(safeImageUrls);
        DeviceContext deviceContext = resolveDeviceContext(deviceId);
        WorkOrderContext workOrderContext = resolveWorkOrderContext(workOrderId);

        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        IntentClassificationService.Intent intent = classifyIntent(
                // Keep device context out of intent classification for the same reason as streamChat.
                buildRetrievalQuery(normalizedQuery, imageInsight),
                conversationId,
                deviceContext
        );
        if (intent == IntentClassificationService.Intent.GREETING) {
            log.info("检测到问候/简单闲聊，跳过RAG检索: {}", normalizedQuery);
            String simplePrompt = promptTemplateService.renderOrDefault("conversation_simple_chat", Map.of("query", normalizedQuery), "你好，我是设备检修助手。");
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(simplePrompt, List.of(), null, safeImageUrls)
            );
            return new RagChatResult(answer, List.of(), null);
        }
        if (intent == IntentClassificationService.Intent.IRRELEVANT) {
            log.info("检测到非设备检修问题，跳过RAG检索: {}", normalizedQuery);
            String irrelevantPrompt = buildIrrelevantPrompt(normalizedQuery);
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(irrelevantPrompt, List.of(), null, safeImageUrls)
            );
            return new RagChatResult(answer, List.of(), null);
        }
        if (Boolean.FALSE.equals(useKnowledge)) {
            log.info("用户关闭知识库检索，使用直连对话prompt: {}", normalizedQuery);
            String directPrompt = buildDirectPrompt(normalizedQuery, imageInsight);
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(directPrompt, List.of(), null, safeImageUrls)
            );
            return new RagChatResult(answer, List.of(), null);
        }

        String constraintQuery = buildRetrievalQuery(query, imageInsight);
        String retrievalQuery = buildRetrievalQuery(query, imageInsight, deviceContext, workOrderContext);
        HybridRetrievalResponse retrieval = retrieve(
                retrievalQuery, constraintQuery, deviceId, useKnowledge, topK, imageTopK);
        if (!hasEvidence(retrieval)) {
            return new RagChatResult(noEvidenceDegradedAnswer(), List.of(), retrieval);
        }
        String modelPrompt = buildPrompt(query, imageInsight, retrieval, deviceContext, workOrderContext);
        String answer = languageModelService.chat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences(), retrieval, safeImageUrls)
        );
        return new RagChatResult(answer, retrieval.imageEvidences(), retrieval);
    }

    public RagChatResult retrieveOnly(String query, Long deviceId, Boolean useKnowledge, Integer topK, Integer imageTopK) {
        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        DeviceContext deviceContext = resolveDeviceContext(deviceId);
        String constraintQuery = buildRetrievalQuery(normalizedQuery, "");
        String retrievalQuery = buildRetrievalQuery(normalizedQuery, "", deviceContext);
        HybridRetrievalResponse retrieval = retrieve(
                retrievalQuery, constraintQuery, deviceId, useKnowledge, topK, imageTopK);
        return new RagChatResult("", retrieval.imageEvidences(), retrieval);
    }

    private List<String> sanitizeImageUrls(List<String> imageUrls) {
        if (imageUrls == null) {
            return List.of();
        }
        return imageUrls.stream()
                .filter(url -> url != null && !url.isBlank())
                .map(String::strip)
                .distinct()
                .toList();
    }

    /**
     * 用视觉模型提取现场图片中的设备信息、故障现象，失败时返回空字符串（降级不阻断）。
     */
    private String extractImageInsights(List<String> imageUrls) {
        if (imageUrls.isEmpty()) {
            return "";
        }
        List<String> insights = new ArrayList<>();
        for (String imageUrl : imageUrls) {
            try {
                String insight = imageDescriptionService.describe(imageUrl, null);
                if (insight != null && !insight.isBlank()) {
                    insights.add(insight);
                }
            } catch (Exception exception) {
                log.warn("现场图片识别失败，已降级跳过: url={}, error={}", imageUrl, exception.getMessage());
            }
        }
        return String.join("\n---\n", insights);
    }

    /**
     * 将用户原始 query 与图片识别结果合并为检索 query。
     */
    private String buildRetrievalQuery(String query, String imageInsight) {
        String normalizedQuery = normalizeRetrievalQuestion(query);
        if (imageInsight == null || imageInsight.isBlank()) {
            return normalizedQuery;
        }
        if (normalizedQuery.isBlank()) {
            return "现场图片信息：" + imageInsight;
        }
        return normalizedQuery + "\n现场图片信息：" + imageInsight;
    }

    private String buildRetrievalQuery(String query, String imageInsight, DeviceContext deviceContext) {
        return buildRetrievalQuery(query, imageInsight, deviceContext, WorkOrderContext.empty());
    }

    private String buildRetrievalQuery(String query, String imageInsight, DeviceContext deviceContext, WorkOrderContext workOrderContext) {
        String retrievalQuery = buildRetrievalQuery(query, imageInsight);
        String deviceBlock = buildDeviceContextBlock(deviceContext, retrievalQuery);
        if (!deviceBlock.isBlank()) {
            retrievalQuery = retrievalQuery.isBlank() ? deviceBlock : retrievalQuery + "\n" + deviceBlock;
        }
        if (workOrderContext != null && !workOrderContext.isBlank()) {
            // 引用工单只进召回，不作为“动作+对象”短语约束，避免稀释用户问题本身。
            retrievalQuery = retrievalQuery.isBlank()
                    ? "现场工单：" + workOrderContext.text()
                    : retrievalQuery + "\n现场工单：" + workOrderContext.text();
        }
        return retrievalQuery;
    }

    /**
     * 加载引用工单上下文：单号 + 故障现象，缺省/不存在时返回空上下文，行为与旧版一致。
     */
    private WorkOrderContext resolveWorkOrderContext(Long workOrderId) {
        if (workOrderId == null || workOrderMapper == null) {
            return WorkOrderContext.empty();
        }
        try {
            WorkOrder workOrder = workOrderMapper.selectById(workOrderId);
            if (workOrder == null || Integer.valueOf(1).equals(workOrder.getDeleted())) {
                return WorkOrderContext.empty();
            }
            String orderNo = firstNonBlankText(workOrder.getWorkOrderNo(), String.valueOf(workOrder.getId()));
            String problem = firstNonBlankText(
                    workOrder.getProblemDesc(),
                    workOrder.getFaultPhenomenon(),
                    workOrder.getTitle()
            );
            if (problem == null || problem.isBlank()) {
                problem = "现场问题待核实";
            }
            return new WorkOrderContext(orderNo, problem);
        } catch (Exception exception) {
            log.warn("引用工单上下文加载失败，已降级忽略: workOrderId={}, error={}", workOrderId, exception.getMessage());
            return WorkOrderContext.empty();
        }
    }

    private String firstNonBlankText(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        return null;
    }

    private String buildDeviceContextBlock(DeviceContext deviceContext, String existingQuery) {
        if (deviceContext == null || deviceContext.isEmpty()) {
            return "";
        }
        List<String> lines = new ArrayList<>();
        if (hasText(deviceContext.model()) && !containsIgnoreCase(existingQuery, deviceContext.model())) {
            lines.add("设备型号：" + deviceContext.model());
        }
        if (hasText(deviceContext.name()) && !containsIgnoreCase(existingQuery, deviceContext.name())) {
            lines.add("设备名称：" + deviceContext.name());
        }
        return String.join("\n", lines);
    }

    private String normalizeRetrievalQuestion(String query) {
        if (query == null || query.isBlank()) {
            return "";
        }
        String normalized = query.strip();
        int markerIndex = normalized.lastIndexOf("现场问题：");
        if (markerIndex >= 0) {
            String question = normalized.substring(markerIndex + "现场问题：".length()).strip();
            if (!question.isBlank()) {
                return question;
            }
        }
        markerIndex = normalized.toLowerCase().lastIndexOf("site question:");
        if (markerIndex >= 0) {
            String question = normalized.substring(markerIndex + "site question:".length()).strip();
            if (!question.isBlank()) {
                return question;
            }
        }
        return normalized;
    }

    private String buildDirectPrompt(String query, String imageInsight) {
        String normalizedQuery = query == null || query.isBlank()
                ? promptTemplateService.renderOrDefault("rag_default_query", null, FALLBACK_DEFAULT_QUERY)
                : query.strip();
        String imageInsightBlock = (imageInsight != null && !imageInsight.isBlank())
                ? "\n现场图片识别：\n" + imageInsight
                : "";
        String templateResult = promptTemplateService.render("conversation_direct_chat", Map.of(
                "query", normalizedQuery,
                "image_insight_block", imageInsightBlock
        ));
        if (templateResult != null) {
            return templateResult;
        }
        return FALLBACK_DIRECT_CHAT.formatted(imageInsightBlock, normalizedQuery);
    }

    private String buildIrrelevantPrompt(String query) {
        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        return promptTemplateService.renderOrDefault(
                "conversation_irrelevant",
                Map.of("query", normalizedQuery),
                FALLBACK_IRRELEVANT_CHAT.formatted(normalizedQuery)
        );
    }

    private IntentClassificationService.Intent classifyIntent(
            String query,
            String conversationId,
            DeviceContext deviceContext
    ) {
        if (looksLikeDeviceMaintenanceQuery(query)) {
            return IntentClassificationService.Intent.DEVICE;
        }
        if (hasConversationContext(conversationId, deviceContext) && !isGreetingQuery(query)) {
            // 代词式追问（这/那/怎么/多少…）任何时候都按设备追问处理；
            // 仅靠“短问句”兜底只允许在已有会话中生效，避免首条消息把
            // “一加一等于多少”这类无关问题误判为设备问题并挂上检索引用。
            if (isFollowUpPronounQuery(query)) {
                return IntentClassificationService.Intent.DEVICE;
            }
            if (hasOngoingConversation(conversationId) && isShortFollowUp(query)) {
                return IntentClassificationService.Intent.DEVICE;
            }
        }
        try {
            IntentClassificationService.Intent intent = intentClassificationService.classify(query);
            return intent == null ? IntentClassificationService.Intent.DEVICE : intent;
        } catch (Exception exception) {
            log.warn("意图分类失败，降级执行RAG检索: {}", exception.getMessage());
            return IntentClassificationService.Intent.DEVICE;
        }
    }

    private boolean hasOngoingConversation(String conversationId) {
        return conversationId != null && !conversationId.isBlank();
    }

    /** 代词/承接式追问前缀，视为对当前设备与话题的延续。 */
    private boolean isFollowUpPronounQuery(String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String normalized = query.strip();
        return normalized.matches("^(这|那|它|该|还|是否|多少|哪里|怎么|呢|如果|然后|继续|还有).*");
    }

    private boolean hasConversationContext(String conversationId, DeviceContext deviceContext) {
        return (conversationId != null && !conversationId.isBlank())
                || (deviceContext != null && !deviceContext.isEmpty());
    }

    private boolean isShortFollowUp(String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String normalized = query.strip();
        return normalized.length() <= 12
                || normalized.matches("^(这|那|它|该|还|是否|多少|哪里|怎么|呢|如果|然后|继续|还有).*" );
    }

    private boolean isGreetingQuery(String query) {
        return query != null && query.strip().matches("(?i)^(你好|您好|嗨|hi|hello|hey|谢谢|感谢|好的|明白|知道了|ok)$");
    }

    private boolean looksLikeDeviceMaintenanceQuery(String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String normalized = query.toLowerCase();
        return List.of(
                "设备", "检修", "维修", "故障", "异常", "报警", "巡检", "保养", "停机", "断电",
                "水泵", "泵", "电机", "轴承", "联轴器", "风机", "变频器", "变压器",
                "振动", "温升", "温度", "过热", "异响", "漏油", "润滑",
                "pump", "motor", "bearing", "vibration", "temperature", "maintenance", "repair", "fault", "alarm"
        ).stream().anyMatch(normalized::contains);
    }

    private HybridRetrievalResponse retrieve(
            String query,
            String constraintQuery,
            Long deviceId,
            Boolean useKnowledge,
            Integer topK,
            Integer imageTopK
    ) {
        if (Boolean.FALSE.equals(useKnowledge)) {
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
        try {
            int resolvedTopK = topK == null ? DEFAULT_TEXT_TOP_K : topK;
            int resolvedImageTopK = imageTopK == null ? DEFAULT_IMAGE_TOP_K : imageTopK;
            HybridRetrievalResponse retrieval = query.equals(constraintQuery)
                    ? hybridRetrievalService.retrieve(query, deviceId, resolvedTopK, resolvedImageTopK)
                    : hybridRetrievalService.retrieve(
                            query, constraintQuery, deviceId, resolvedTopK, resolvedImageTopK);
            return retrieval;
        } catch (Exception exception) {
            log.warn("RAG 混合检索失败，已降级返回空结果: {}", exception.getMessage());
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
    }

    private String buildPrompt(String query, String imageInsight, HybridRetrievalResponse retrieval, DeviceContext deviceContext) {
        return buildPrompt(query, imageInsight, retrieval, deviceContext, WorkOrderContext.empty());
    }

    private String buildPrompt(String query, String imageInsight, HybridRetrievalResponse retrieval, DeviceContext deviceContext, WorkOrderContext workOrderContext) {
        String normalizedQuery = query == null || query.isBlank()
                ? promptTemplateService.renderOrDefault("rag_default_query", null, FALLBACK_DEFAULT_QUERY)
                : query.strip();

        String imageInsightBlock = (imageInsight != null && !imageInsight.isBlank())
                ? "\n\n现场图片识别：\n" + imageInsight
                : "";
        String workOrderBlock = (workOrderContext != null && !workOrderContext.isBlank())
                ? "\n当前引用工单：" + workOrderContext.text()
                : "";
        // 最终提示词只使用 mergedEvidences 的最终顺序，按 evidenceType 分组，不得再使用重排前列表。
        List<RagEvidence> merged = retrieval.mergedEvidences() == null ? List.of() : retrieval.mergedEvidences();
        List<RagEvidence> textMerged = merged.stream()
                .filter(evidence -> evidence != null && evidence.evidenceType() == RagEvidenceType.TEXT)
                .toList();
        List<RagEvidence> imageMerged = merged.stream()
                .filter(evidence -> evidence != null && evidence.evidenceType() == RagEvidenceType.IMAGE)
                .toList();
        String textEvidence = formatEvidences(textMerged, MAX_TEXT_CHARS);
        String imageEvidence = formatEvidences(imageMerged, MAX_IMAGE_CHARS);
        String templateResult = promptTemplateService.render("rag_system", Map.of(
                "text_evidence", textEvidence,
                "image_evidence", imageEvidence,
                "image_insight_block", imageInsightBlock,
                "work_order_block", workOrderBlock,
                "query", normalizedQuery,
                "device_model", deviceContext == null ? "" : nullToText(deviceContext.model()),
                "device_name", deviceContext == null ? "" : nullToText(deviceContext.name())
        ));
        if (templateResult != null) {
            return templateResult;
        }
        return FALLBACK_RAG_SYSTEM.formatted(textEvidence, imageEvidence, imageInsightBlock, workOrderBlock, normalizedQuery);
    }

    private String formatEvidences(List<RagEvidence> evidences, int maxContentChars) {
        if (evidences == null || evidences.isEmpty()) {
            return "无";
        }
        return evidences.stream()
                .map(evidence -> formatEvidence(evidence, maxContentChars))
                .collect(Collectors.joining("\n\n"));
    }

    private boolean hasEvidence(HybridRetrievalResponse retrieval) {
        return retrieval != null && retrieval.hasEvidence();
    }

    private String noEvidenceDegradedAnswer() {
        return NO_EVIDENCE_DEGRADED_ANSWER.strip();
    }

    private SseEmitter streamNoEvidenceDegradation() {
        SseEmitter emitter = new SseEmitter();
        String answer = noEvidenceDegradedAnswer();
        CompletableFuture.runAsync(() -> {
            try {
                emitter.send(SseEmitter.event().name("message").data(Map.of("content", answer)));
                emitter.send(SseEmitter.event().name("done").data(Map.of(
                        "answer", answer,
                        "references", List.of(),
                        "images", List.of()
                )));
                emitter.complete();
            } catch (Exception exception) {
                emitter.completeWithError(exception);
            }
        });
        return emitter;
    }

    private String formatEvidence(RagEvidence evidence, int maxContentChars) {
        String label = evidence.evidenceType() == RagEvidenceType.IMAGE
                ? "IMG-" + nullToText(evidence.imageId())
                : "TXT-" + nullToText(evidence.chunkId());
        StringBuilder builder = new StringBuilder();
        builder.append("[").append(label).append("] ");
        if (evidence.title() != null && !evidence.title().isBlank()) {
            builder.append(evidence.title()).append(" ");
        }
        if (evidence.pageNo() != null) {
            builder.append("page=").append(evidence.pageNo()).append(" ");
        }
        if (evidence.imageUrl() != null && !evidence.imageUrl().isBlank()) {
            builder.append("imageUrl=").append(evidence.imageUrl()).append(" ");
        }
        builder.append("score=").append(evidence.score() == null ? 0.0D : evidence.score()).append("\n");
        builder.append(truncate(evidence.content(), maxContentChars));
        return builder.toString();
    }

    private String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }

    private String nullToText(Object value) {
        return value == null ? "NA" : String.valueOf(value);
    }

    private DeviceContext resolveDeviceContext(Long deviceId) {
        if (deviceId == null || deviceMapper == null) {
            return DeviceContext.empty();
        }
        try {
            Device device = deviceMapper.selectById(deviceId);
            if (device == null || Integer.valueOf(1).equals(device.getDeleted())) {
                return DeviceContext.empty();
            }
            return new DeviceContext(device.getDeviceModel(), device.getDeviceName());
        } catch (Exception exception) {
            log.warn("设备上下文加载失败，已降级不追加设备型号: deviceId={}, error={}", deviceId, exception.getMessage());
            return DeviceContext.empty();
        }
    }

    private boolean containsIgnoreCase(String text, String needle) {
        if (!hasText(text) || !hasText(needle)) {
            return false;
        }
        return text.toLowerCase(java.util.Locale.ROOT).contains(needle.toLowerCase(java.util.Locale.ROOT));
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private record DeviceContext(String model, String name) {
        static DeviceContext empty() {
            return new DeviceContext("", "");
        }

        boolean isEmpty() {
            return (model == null || model.isBlank()) && (name == null || name.isBlank());
        }
    }

    private record WorkOrderContext(String orderNo, String problem) {

        static WorkOrderContext empty() {
            return new WorkOrderContext("", "");
        }

        boolean isBlank() {
            return (orderNo == null || orderNo.isBlank()) && (problem == null || problem.isBlank());
        }

        String text() {
            String orderText = orderNo == null || orderNo.isBlank() ? "" : orderNo;
            String problemText = problem == null || problem.isBlank() ? "" : problem;
            if (orderText.isBlank()) {
                return problemText;
            }
            if (problemText.isBlank()) {
                return orderText;
            }
            return orderText + "，故障现象：" + problemText;
        }
    }
}
