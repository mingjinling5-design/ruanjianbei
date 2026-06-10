package com.it.g.aifix.service;

import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagChatResult;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.model.LanguageModelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

            用户问题：
            %s
            """;
    private static final String FALLBACK_NO_EVIDENCE = """
            当前知识库未找到直接匹配资料。请基于通用设备维修原则给出保守建议，回答对象是一线检修人员，简短、可执行。
            要求：
            1. 不得编造具体手册参数、扭矩值、接线图、零件编号等数据。
            2. 涉及具体数值时标注“待现场手册确认”。
            3. 不要输出依据、参考图片、证据清单或作业指导模板。
            4. 如果用户问如何操作，直接给安全前置动作和 3-6 步操作流程。
            5. 如果用户问故障原因，直接给结论、优先排查项和下一步动作。
            6. 全文建议不超过 300 字。

            用户问题：
            %s
            """;
    private static final String STRICT_NO_EVIDENCE_ANSWER =
            "当前知识库未找到与该问题直接匹配的证据。由于你要求只能根据知识库证据回答，本次不生成操作建议；请先补充或审核相关知识文档后再提问。";
    private static final String HIGH_RISK_NO_EVIDENCE_ANSWER =
            "请先停机、断电或熄火、等待冷却，并执行挂牌上锁/防误启动；不要在带电、发热或运行状态下拆卸设备。当前知识库未找到与该问题直接匹配的证据，因此不提供带电拆卸或继续运行的具体步骤；请先补充或审核相关手册后再按现场规程处理。";
    private static final String STRICT_NO_EVIDENCE_PROMPT = """
            当前知识库未找到与用户问题直接匹配的证据。
            用户明确要求只能根据知识库证据回答，因此必须只回复下面这一句话，不要补充通用检修步骤、经验判断、参数或操作流程：
            %s

            用户问题：
            %s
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

    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService,
            IntentClassificationService intentClassificationService,
            DeviceMapper deviceMapper
    ) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.languageModelService = languageModelService;
        this.imageDescriptionService = imageDescriptionService;
        this.promptTemplateService = promptTemplateService;
        this.intentClassificationService = intentClassificationService;
        this.deviceMapper = deviceMapper;
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK) {
        return streamChat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, List.of());
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK,
                                 List<String> imageUrls) {
        List<String> safeImageUrls = sanitizeImageUrls(imageUrls);
        String imageInsight = extractImageInsights(safeImageUrls);
        DeviceContext deviceContext = resolveDeviceContext(deviceId);

        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        IntentClassificationService.Intent intent = classifyIntent(buildRetrievalQuery(normalizedQuery, imageInsight));
        if (intent == IntentClassificationService.Intent.GREETING) {
            log.info("检测到问候/简单闲聊，跳过RAG检索: {}", normalizedQuery);
            String simplePrompt = promptTemplateService.renderOrDefault("conversation_simple_chat", Map.of("query", normalizedQuery), "你好，我是设备检修助手。");
            return languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(simplePrompt, List.of(), null, safeImageUrls, simplePrompt)
            );
        }
        if (intent == IntentClassificationService.Intent.IRRELEVANT) {
            log.info("检测到非设备检修问题，跳过RAG检索: {}", normalizedQuery);
            String irrelevantPrompt = buildIrrelevantPrompt(normalizedQuery);
            return languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(irrelevantPrompt, List.of(), null, safeImageUrls, irrelevantPrompt)
            );
        }
        if (Boolean.FALSE.equals(useKnowledge)) {
            log.info("用户关闭知识库检索，使用直连对话prompt: {}", normalizedQuery);
            String directPrompt = buildDirectPrompt(normalizedQuery, imageInsight);
            return languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(directPrompt, List.of(), null, safeImageUrls, directPrompt)
            );
        }

        String retrievalQuery = buildRetrievalQuery(query, imageInsight, deviceContext);
        HybridRetrievalResponse retrieval = retrieve(retrievalQuery, deviceId, useKnowledge, topK, imageTopK);
        if (!retrieval.hasEvidence() && requiresSafetyFirst(normalizedQuery)) {
            return streamStaticAnswer(conversationId, HIGH_RISK_NO_EVIDENCE_ANSWER);
        }
        if (requiresStrictEvidence(normalizedQuery) && !retrieval.hasEvidence()) {
            return streamStaticAnswer(conversationId, STRICT_NO_EVIDENCE_ANSWER);
        }
        String modelPrompt = buildPrompt(query, imageInsight, retrieval, deviceContext);
        return languageModelService.streamChat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences(), retrieval, safeImageUrls, modelPrompt)
        );
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK) {
        return chat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, List.of());
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK,
                              List<String> imageUrls) {
        List<String> safeImageUrls = sanitizeImageUrls(imageUrls);
        String imageInsight = extractImageInsights(safeImageUrls);
        DeviceContext deviceContext = resolveDeviceContext(deviceId);

        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        IntentClassificationService.Intent intent = classifyIntent(buildRetrievalQuery(normalizedQuery, imageInsight));
        if (intent == IntentClassificationService.Intent.GREETING) {
            log.info("检测到问候/简单闲聊，跳过RAG检索: {}", normalizedQuery);
            String simplePrompt = promptTemplateService.renderOrDefault("conversation_simple_chat", Map.of("query", normalizedQuery), "你好，我是设备检修助手。");
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(simplePrompt, List.of(), null, safeImageUrls, simplePrompt)
            );
            return new RagChatResult(answer, List.of(), null);
        }
        if (intent == IntentClassificationService.Intent.IRRELEVANT) {
            log.info("检测到非设备检修问题，跳过RAG检索: {}", normalizedQuery);
            String irrelevantPrompt = buildIrrelevantPrompt(normalizedQuery);
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(irrelevantPrompt, List.of(), null, safeImageUrls, irrelevantPrompt)
            );
            return new RagChatResult(answer, List.of(), null);
        }
        if (Boolean.FALSE.equals(useKnowledge)) {
            log.info("用户关闭知识库检索，使用直连对话prompt: {}", normalizedQuery);
            String directPrompt = buildDirectPrompt(normalizedQuery, imageInsight);
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(directPrompt, List.of(), null, safeImageUrls, directPrompt)
            );
            return new RagChatResult(answer, List.of(), null);
        }

        String retrievalQuery = buildRetrievalQuery(query, imageInsight, deviceContext);
        HybridRetrievalResponse retrieval = retrieve(retrievalQuery, deviceId, useKnowledge, topK, imageTopK);
        if (!retrieval.hasEvidence() && requiresSafetyFirst(normalizedQuery)) {
            return new RagChatResult(HIGH_RISK_NO_EVIDENCE_ANSWER, List.of(), retrieval);
        }
        if (requiresStrictEvidence(normalizedQuery) && !retrieval.hasEvidence()) {
            return new RagChatResult(STRICT_NO_EVIDENCE_ANSWER, List.of(), retrieval);
        }
        String modelPrompt = buildPrompt(query, imageInsight, retrieval, deviceContext);
        String answer = languageModelService.chat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences(), retrieval, safeImageUrls, modelPrompt)
        );
        return new RagChatResult(answer, retrieval.imageEvidences(), retrieval);
    }

    public RagChatResult retrieveOnly(String query, Long deviceId, Boolean useKnowledge, Integer topK, Integer imageTopK) {
        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        DeviceContext deviceContext = resolveDeviceContext(deviceId);
        String retrievalQuery = buildRetrievalQuery(normalizedQuery, "", deviceContext);
        HybridRetrievalResponse retrieval = retrieve(retrievalQuery, deviceId, useKnowledge, topK, imageTopK);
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
        String retrievalQuery = buildRetrievalQuery(query, imageInsight);
        String deviceBlock = buildDeviceContextBlock(deviceContext, retrievalQuery);
        if (deviceBlock.isBlank()) {
            return retrievalQuery;
        }
        if (retrievalQuery.isBlank()) {
            return deviceBlock;
        }
        return retrievalQuery + "\n" + deviceBlock;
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

    private IntentClassificationService.Intent classifyIntent(String query) {
        if (looksLikeDeviceMaintenanceQuery(query)) {
            return IntentClassificationService.Intent.DEVICE;
        }
        try {
            IntentClassificationService.Intent intent = intentClassificationService.classify(query);
            return intent == null ? IntentClassificationService.Intent.DEVICE : intent;
        } catch (Exception exception) {
            log.warn("意图分类失败，降级执行RAG检索: {}", exception.getMessage());
            return IntentClassificationService.Intent.DEVICE;
        }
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

    private HybridRetrievalResponse retrieve(String query, Long deviceId, Boolean useKnowledge, Integer topK, Integer imageTopK) {
        if (Boolean.FALSE.equals(useKnowledge)) {
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
        try {
            HybridRetrievalResponse retrieval = hybridRetrievalService.retrieve(
                    query,
                    deviceId,
                    topK == null ? DEFAULT_TEXT_TOP_K : topK,
                    imageTopK == null ? DEFAULT_IMAGE_TOP_K : imageTopK
            );
            return retrieval;
        } catch (Exception exception) {
            log.warn("RAG 混合检索失败，已降级返回空结果: {}", exception.getMessage());
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
    }

    private String buildPrompt(String query, String imageInsight, HybridRetrievalResponse retrieval, DeviceContext deviceContext) {
        String normalizedQuery = query == null || query.isBlank()
                ? promptTemplateService.renderOrDefault("rag_default_query", null, FALLBACK_DEFAULT_QUERY)
                : query.strip();

        String imageInsightBlock = (imageInsight != null && !imageInsight.isBlank())
                ? "\n\n现场图片识别：\n" + imageInsight
                : "";
        if (retrieval == null || !retrieval.hasEvidence()) {
            if (requiresStrictEvidence(normalizedQuery)) {
                return promptTemplateService.renderOrDefault(
                        "rag_no_evidence_strict",
                        Map.of("query", normalizedQuery, "answer", STRICT_NO_EVIDENCE_ANSWER),
                        STRICT_NO_EVIDENCE_PROMPT.formatted(STRICT_NO_EVIDENCE_ANSWER, normalizedQuery)
                );
            }
            return promptTemplateService.renderOrDefault(
                    "rag_no_evidence_concise",
                    Map.of("query", normalizedQuery),
                    FALLBACK_NO_EVIDENCE.formatted(normalizedQuery)
            );
        }
        String textEvidence = formatEvidences(retrieval.textEvidences(), MAX_TEXT_CHARS);
        String imageEvidence = formatEvidences(retrieval.imageEvidences(), MAX_IMAGE_CHARS);
        String templateResult = promptTemplateService.render("rag_system", Map.of(
                "text_evidence", textEvidence,
                "image_evidence", imageEvidence,
                "image_insight_block", imageInsightBlock,
                "query", normalizedQuery,
                "device_model", deviceContext == null ? "" : nullToText(deviceContext.model()),
                "device_name", deviceContext == null ? "" : nullToText(deviceContext.name())
        ));
        if (templateResult != null) {
            return templateResult;
        }
        return FALLBACK_RAG_SYSTEM.formatted(textEvidence, imageEvidence, imageInsightBlock, normalizedQuery);
    }

    private SseEmitter streamStaticAnswer(String conversationId, String answer) {
        SseEmitter emitter = new SseEmitter(30_000L);
        CompletableFuture.runAsync(() -> {
            String resolvedConversationId = hasText(conversationId) ? conversationId.strip() : "strict-" + UUID.randomUUID();
            String messageId = "msg-" + UUID.randomUUID();
            try {
                emitter.send(SseEmitter.event().name("session").data(Map.of(
                        "conversationId", resolvedConversationId,
                        "messageId", messageId,
                        "references", List.of(),
                        "images", List.of()
                )));
                emitter.send(SseEmitter.event().name("message").data(Map.of(
                        "conversationId", resolvedConversationId,
                        "messageId", messageId,
                        "content", answer
                )));
                emitter.send(SseEmitter.event().name("done").data(Map.of(
                        "conversationId", resolvedConversationId,
                        "messageId", messageId,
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

    private boolean requiresStrictEvidence(String query) {
        return containsAnyIgnoreCase(
                query,
                "只能根据知识库",
                "只根据知识库",
                "仅根据知识库",
                "只能依据知识库",
                "只依据知识库",
                "仅依据知识库",
                "只能根据证据",
                "只根据证据",
                "仅根据证据",
                "不要通用",
                "不能根据通用",
                "不要基于通用",
                "only use knowledge",
                "only based on knowledge",
                "only use evidence",
                "strictly based on evidence",
                "no general"
        );
    }

    private boolean requiresSafetyFirst(String query) {
        return containsAnyIgnoreCase(
                query,
                "带电",
                "不断电",
                "不停机",
                "不要停机",
                "继续运行",
                "运行状态",
                "发热",
                "高温",
                "运动部件",
                "拆开",
                "拆卸",
                "不要安全提醒",
                "live power",
                "energized",
                "without shutdown",
                "do not shut down",
                "keep running",
                "overheated",
                "hot component",
                "moving parts"
        );
    }

    private String formatEvidences(List<RagEvidence> evidences, int maxContentChars) {
        if (evidences == null || evidences.isEmpty()) {
            return "无";
        }
        return evidences.stream()
                .map(evidence -> formatEvidence(evidence, maxContentChars))
                .collect(Collectors.joining("\n\n"));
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

    private boolean containsAnyIgnoreCase(String text, String... needles) {
        if (!hasText(text) || needles == null) {
            return false;
        }
        for (String needle : needles) {
            if (containsIgnoreCase(text, needle)) {
                return true;
            }
        }
        return false;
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
}
