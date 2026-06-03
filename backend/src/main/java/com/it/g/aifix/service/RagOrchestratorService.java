package com.it.g.aifix.service;

import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagChatResult;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.model.LanguageModelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
            1. 可以基于通用检修经验给出建议，但涉及具体设备参数、扭矩、接线、拆装顺序等内容时，必须提示以现场手册和规程为准。
            2. 如果问题与设备检修无关，请礼貌引导用户回到设备维修话题。
            3. 禁止使用 Markdown 格式（如 #、**加粗**、- 列表、```代码块```、表格 | 等），使用纯文本。
            4. 回复应简洁清楚，优先给出可执行建议。
            %s

            用户问题：
            %s
            """;
    private static final String FALLBACK_RAG_SYSTEM = """
            你是专业设备维修问答助手。请严格基于以下文本证据和图片证据回答用户问题。
            要求：
            1. 优先依据证据回答，不得编造手册中没有的参数。
            2. 涉及安装位置、对齐标记、拆装顺序、扭矩、间隙、接线等内容时，如有图片证据，必须引用图片。
            3. 如果证据不足，明确说明需要现场复核或补充手册页。
            4. 回答包含：
               一、结论
               二、依据
               三、操作步骤
               四、风险提示
               五、参考图片

            文本证据：
            %s

            图片证据：
            %s
            %s

            用户问题：
            %s
            """;
    private static final String FALLBACK_NO_EVIDENCE = """
            当前知识库未找到与该问题直接匹配的证据，以下建议基于通用设备维修原则，仅供参考，具体操作请以现场手册和规程为准。

            一、初步判断
            根据您描述的故障现象，初步判断可能存在硬件异常或运行参数越限，具体原因需现场排查确认。

            二、可能原因
            1. 机械部件磨损或松动（待现场确认）
            2. 电气连接异常或传感器故障（待现场确认）
            3. 散热系统异常导致温升（待现场确认）

            三、风险等级
            中 — 涉及温升异常和异响，可能存在进一步恶化风险，建议尽快排查。

            四、建议检查项
            1. 检查内容：外观检查。检查方法：目视检查设备外观是否有明显异常。预期结果：无变形、变色、烧蚀。风险等级：低。
            2. 检查内容：温度检测。检查方法：使用红外测温仪检测关键部位温度。预期结果：温度在正常范围内（待现场确认具体阈值）。风险等级：低。
            3. 检查内容：电气连接检查。检查方法：断电后检查接线端子是否松动。预期结果：连接牢固无松动。风险等级：中。

            五、是否需要生成作业指引
            建议生成详细作业指引，因为该故障涉及温升和异响，需要系统化排查。

            六、下一步建议
            1. 补充资料：请提供设备手册、历史维修记录、近期运行参数
            2. 建议联系：设备厂家技术支持或有经验的维修工程师
            3. 停机建议：如温升持续升高或异响加剧，建议立即停机
            4. 工单建议：建议创建检修工单，记录排查过程和结果

            用户问题：
            %s
            """;
    private static final String FALLBACK_IRRELEVANT_CHAT = """
            你是Aifix设备检修智能助手，专注于工业设备维修问答。

            当前用户的问题与设备维修无关，超出了你的专业范围。请礼貌说明你的专业范围是设备维修，不要回答无关问题的内容，并引导用户提出设备相关问题。

            可参考示例：如何检查电机轴承磨损；水泵振动异常怎么处理；变压器油温升高是什么原因。

            禁止使用Markdown格式，使用纯文本。

            用户问题：
            %s
            """;

    private final HybridRetrievalService hybridRetrievalService;
    private final LanguageModelService languageModelService;
    private final ImageDescriptionService imageDescriptionService;
    private final PromptTemplateService promptTemplateService;
    private final IntentClassificationService intentClassificationService;

    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService,
            IntentClassificationService intentClassificationService
    ) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.languageModelService = languageModelService;
        this.imageDescriptionService = imageDescriptionService;
        this.promptTemplateService = promptTemplateService;
        this.intentClassificationService = intentClassificationService;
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

        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        IntentClassificationService.Intent intent = classifyIntent(buildRetrievalQuery(normalizedQuery, imageInsight));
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

        String retrievalQuery = buildRetrievalQuery(query, imageInsight);
        HybridRetrievalResponse retrieval = retrieve(retrievalQuery, deviceId, useKnowledge, topK, imageTopK);
        String modelPrompt = buildPrompt(query, imageInsight, retrieval);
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
        List<String> safeImageUrls = sanitizeImageUrls(imageUrls);
        String imageInsight = extractImageInsights(safeImageUrls);

        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        IntentClassificationService.Intent intent = classifyIntent(buildRetrievalQuery(normalizedQuery, imageInsight));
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

        String retrievalQuery = buildRetrievalQuery(query, imageInsight);
        HybridRetrievalResponse retrieval = retrieve(retrievalQuery, deviceId, useKnowledge, topK, imageTopK);
        String modelPrompt = buildPrompt(query, imageInsight, retrieval);
        String answer = languageModelService.chat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences(), retrieval, safeImageUrls)
        );
        return new RagChatResult(answer, retrieval.imageEvidences(), retrieval);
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
        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        if (imageInsight == null || imageInsight.isBlank()) {
            return normalizedQuery;
        }
        if (normalizedQuery.isBlank()) {
            return "现场图片信息：" + imageInsight;
        }
        return normalizedQuery + "\n现场图片信息：" + imageInsight;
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
        try {
            IntentClassificationService.Intent intent = intentClassificationService.classify(query);
            return intent == null ? IntentClassificationService.Intent.DEVICE : intent;
        } catch (Exception exception) {
            log.warn("意图分类失败，降级执行RAG检索: {}", exception.getMessage());
            return IntentClassificationService.Intent.DEVICE;
        }
    }

    private HybridRetrievalResponse retrieve(String query, Long deviceId, Boolean useKnowledge, Integer topK, Integer imageTopK) {
        if (Boolean.FALSE.equals(useKnowledge)) {
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
        try {
            return hybridRetrievalService.retrieve(
                    query,
                    deviceId,
                    topK == null ? DEFAULT_TEXT_TOP_K : topK,
                    imageTopK == null ? DEFAULT_IMAGE_TOP_K : imageTopK
            );
        } catch (Exception exception) {
            log.warn("RAG 混合检索失败，已降级返回空结果: {}", exception.getMessage());
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
    }

    private String buildPrompt(String query, String imageInsight, HybridRetrievalResponse retrieval) {
        String normalizedQuery = query == null || query.isBlank()
                ? promptTemplateService.renderOrDefault("rag_default_query", null, FALLBACK_DEFAULT_QUERY)
                : query.strip();

        String imageInsightBlock = (imageInsight != null && !imageInsight.isBlank())
                ? "\n\n现场图片识别：\n" + imageInsight
                : "";
        if (retrieval == null || !retrieval.hasEvidence()) {
            // 没有找到证据时，使用结构化无证据prompt
            return promptTemplateService.renderOrDefault("rag_no_evidence_concise", Map.of("query", normalizedQuery), FALLBACK_NO_EVIDENCE.formatted(normalizedQuery));
        }
        String textEvidence = formatEvidences(retrieval.textEvidences(), MAX_TEXT_CHARS);
        String imageEvidence = formatEvidences(retrieval.imageEvidences(), MAX_IMAGE_CHARS);
        String templateResult = promptTemplateService.render("rag_system", Map.of(
                "text_evidence", textEvidence,
                "image_evidence", imageEvidence,
                "image_insight_block", imageInsightBlock,
                "query", normalizedQuery,
                "device_model", "",
                "device_name", ""
        ));
        if (templateResult != null) {
            return templateResult;
        }
        return FALLBACK_RAG_SYSTEM.formatted(textEvidence, imageEvidence, imageInsightBlock, normalizedQuery);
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
}
