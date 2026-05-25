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
    private static final String FALLBACK_NO_EVIDENCE_PREFIX = "未命中知识库证据。请先明确说明该情况，然后仅基于通用设备维修原则给出保守建议。";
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

    private final HybridRetrievalService hybridRetrievalService;
    private final LanguageModelService languageModelService;
    private final ImageDescriptionService imageDescriptionService;
    private final PromptTemplateService promptTemplateService;

    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService
    ) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.languageModelService = languageModelService;
        this.imageDescriptionService = imageDescriptionService;
        this.promptTemplateService = promptTemplateService;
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
            String noEvidencePrompt = promptTemplateService.renderOrDefault(
                    "rag_no_evidence",
                    Map.of("image_insight_block", imageInsightBlock, "query", normalizedQuery),
                    FALLBACK_NO_EVIDENCE_PREFIX + imageInsightBlock + "\n\n用户问题：\n" + normalizedQuery);
            return noEvidencePrompt;
        }
        String textEvidence = formatEvidences(retrieval.textEvidences(), MAX_TEXT_CHARS);
        String imageEvidence = formatEvidences(retrieval.imageEvidences(), MAX_IMAGE_CHARS);
        String templateResult = promptTemplateService.render("rag_system", Map.of(
                "text_evidence", textEvidence,
                "image_evidence", imageEvidence,
                "image_insight_block", imageInsightBlock,
                "query", normalizedQuery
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
