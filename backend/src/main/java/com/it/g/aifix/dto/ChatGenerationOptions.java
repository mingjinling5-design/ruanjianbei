package com.it.g.aifix.dto;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public record ChatGenerationOptions(
        String modelPrompt,
        List<RagEvidence> imageEvidences,
        HybridRetrievalResponse retrievalResponse,
        List<String> imageUrls,
        String intent
) {
    public static final int DEFAULT_CITATION_COUNT = 8;

    public ChatGenerationOptions(String modelPrompt, List<RagEvidence> imageEvidences) {
        this(modelPrompt, imageEvidences, null, List.of(), null);
    }

    public ChatGenerationOptions(String modelPrompt, List<RagEvidence> imageEvidences, HybridRetrievalResponse retrievalResponse) {
        this(modelPrompt, imageEvidences, retrievalResponse, List.of(), null);
    }

    public ChatGenerationOptions(String modelPrompt, List<RagEvidence> imageEvidences, HybridRetrievalResponse retrievalResponse, List<String> imageUrls) {
        this(modelPrompt, imageEvidences, retrievalResponse, imageUrls, null);
    }

    public static ChatGenerationOptions none() {
        return new ChatGenerationOptions(null, List.of(), null, List.of(), null);
    }

    public String effectivePrompt(String fallbackPrompt) {
        return modelPrompt == null || modelPrompt.isBlank() ? fallbackPrompt : modelPrompt;
    }

    /**
     * 最终文本证据必须来自 mergedEvidences 的最终顺序（已重排），
     * 按 evidenceType 分组后只取 TEXT，不得再使用重排前的 textEvidences。
     */
    public List<RagEvidence> safeTextEvidences() {
        return mergedEvidencesOfType(RagEvidenceType.TEXT);
    }

    /**
     * 最终图片证据同样来自 mergedEvidences 的最终顺序；仅在未携带检索结果时
     * 退回构造参数中的图片证据列表。
     */
    public List<RagEvidence> safeImageEvidences() {
        List<RagEvidence> mergedImages = mergedEvidencesOfType(RagEvidenceType.IMAGE);
        if (!mergedImages.isEmpty()) {
            return mergedImages;
        }
        if (retrievalResponse != null && retrievalResponse.mergedEvidences() != null
                && !retrievalResponse.mergedEvidences().isEmpty()) {
            return mergedImages;
        }
        return imageEvidences == null ? List.of() : imageEvidences;
    }

    /**
     * 统一的可引用证据列表：按 mergedEvidences 最终顺序去重后最多取 {@code maxCount} 条。
     * 提示词编号 {@code [1]..[N]} 与 finalReferences 必须共用同一份列表，保证
     * 模型输出的引用标记与前端引用条 1:1 对齐。
     */
    public static List<RagEvidence> citationList(HybridRetrievalResponse retrieval, int maxCount) {
        if (retrieval == null || retrieval.mergedEvidences() == null) {
            return List.of();
        }
        int limit = maxCount <= 0 ? DEFAULT_CITATION_COUNT : maxCount;
        List<RagEvidence> references = new ArrayList<>();
        appendUnique(references, retrieval.mergedEvidences(), RagEvidenceType.TEXT, limit);
        appendUnique(references, retrieval.mergedEvidences(), RagEvidenceType.IMAGE, limit);
        return references;
    }

    /**
     * 最终引用：与提示词编号共用 {@link #citationList}，只包含最终回答实际依据的证据。
     * 优先保留带 TXT chunk ID 的文本证据，图片证据仅在前置文本证据不足时补充。
     */
    public List<RagEvidence> finalReferences(int maxCount) {
        return citationList(retrievalResponse, maxCount);
    }

    private static void appendUnique(List<RagEvidence> target, List<RagEvidence> merged, RagEvidenceType type, int limit) {
        Set<String> seen = new LinkedHashSet<>();
        for (RagEvidence evidence : merged) {
            if (target.size() >= limit) {
                return;
            }
            if (evidence == null || evidence.evidenceType() != type) {
                continue;
            }
            if (isSupplementalGraphEvidence(evidence)) {
                continue;
            }
            String key = type == RagEvidenceType.IMAGE
                    ? "IMAGE:" + nullToString(evidence.imageId())
                    : "TEXT:" + nullToString(evidence.chunkId());
            if (!seen.add(key)) {
                continue;
            }
            target.add(evidence);
        }
    }

    private static boolean isSupplementalGraphEvidence(RagEvidence evidence) {
        return evidence.metadata() != null
                && "knowledge_graph".equalsIgnoreCase(String.valueOf(evidence.metadata().get("source")));
    }

    private List<RagEvidence> mergedEvidencesOfType(RagEvidenceType type) {
        if (retrievalResponse == null || retrievalResponse.mergedEvidences() == null) {
            return List.of();
        }
        return retrievalResponse.mergedEvidences().stream()
                .filter(evidence -> evidence != null && evidence.evidenceType() == type)
                .toList();
    }

    public List<String> safeImageUrls() {
        return imageUrls == null ? List.of() : imageUrls;
    }

    public boolean hasImageUrls() {
        return imageUrls != null && !imageUrls.isEmpty();
    }

    private static String nullToString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
