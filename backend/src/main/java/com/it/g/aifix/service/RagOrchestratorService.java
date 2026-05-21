package com.it.g.aifix.service;

import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagChatResult;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.service.model.LanguageModelService;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class RagOrchestratorService {

    private static final int DEFAULT_TEXT_TOP_K = 5;
    private static final int DEFAULT_IMAGE_TOP_K = 3;
    private static final int MAX_TEXT_CHARS = 1200;
    private static final int MAX_IMAGE_CHARS = 800;

    private final HybridRetrievalService hybridRetrievalService;
    private final LanguageModelService languageModelService;

    public RagOrchestratorService(HybridRetrievalService hybridRetrievalService, LanguageModelService languageModelService) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.languageModelService = languageModelService;
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId, Boolean useKnowledge, Integer topK, Integer imageTopK) {
        HybridRetrievalResponse retrieval = retrieve(query, deviceId, useKnowledge, topK, imageTopK);
        String modelPrompt = buildPrompt(query, retrieval);
        return languageModelService.streamChat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences())
        );
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId, Boolean useKnowledge, Integer topK, Integer imageTopK) {
        HybridRetrievalResponse retrieval = retrieve(query, deviceId, useKnowledge, topK, imageTopK);
        String modelPrompt = buildPrompt(query, retrieval);
        String answer = languageModelService.chat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences())
        );
        return new RagChatResult(answer, retrieval.imageEvidences(), retrieval);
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
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
    }

    private String buildPrompt(String query, HybridRetrievalResponse retrieval) {
        String normalizedQuery = query == null || query.isBlank() ? "请给出设备维修建议。" : query.strip();
        if (retrieval == null || !retrieval.hasEvidence()) {
            return "未命中知识库证据。请先明确说明该情况，然后仅基于通用设备维修原则给出保守建议。\n\n用户问题：\n" + normalizedQuery;
        }
        return """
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

                用户问题：
                %s
                """.formatted(
                formatEvidences(retrieval.textEvidences(), MAX_TEXT_CHARS),
                formatEvidences(retrieval.imageEvidences(), MAX_IMAGE_CHARS),
                normalizedQuery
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
}
