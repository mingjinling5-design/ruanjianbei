package com.it.g.aifix.dto;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public record ChatGenerationOptions(
        String modelPrompt,
        List<RagEvidence> imageEvidences,
        HybridRetrievalResponse retrievalResponse,
        List<String> imageUrls
) {
    public ChatGenerationOptions(String modelPrompt, List<RagEvidence> imageEvidences) {
        this(modelPrompt, imageEvidences, null, List.of());
    }

    public ChatGenerationOptions(String modelPrompt, List<RagEvidence> imageEvidences, HybridRetrievalResponse retrievalResponse) {
        this(modelPrompt, imageEvidences, retrievalResponse, List.of());
    }

    public static ChatGenerationOptions none() {
        return new ChatGenerationOptions(null, List.of(), null, List.of());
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
     * 最终引用：按 mergedEvidences 最终顺序去重后最多取 {@code maxCount} 条。
     * 只包含最终回答实际依据的证据；优先保留带 TXT chunk ID 的文本证据，
     * 图片证据仅在前置文本证据不足时补充，避免挤压关键手册页码。
     */
    public List<RagEvidence> finalReferences(int maxCount) {
        if (retrievalResponse == null || retrievalResponse.mergedEvidences() == null) {
            return List.of();
        }
        int limit = maxCount <= 0 ? 3 : maxCount;
        List<RagEvidence> references = new ArrayList<>();
        appendUnique(references, retrievalResponse.mergedEvidences(), RagEvidenceType.TEXT, limit);
        appendUnique(references, retrievalResponse.mergedEvidences(), RagEvidenceType.IMAGE, limit);
        return references;
    }

    private void appendUnique(List<RagEvidence> target, List<RagEvidence> merged, RagEvidenceType type, int limit) {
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

    private boolean isSupplementalGraphEvidence(RagEvidence evidence) {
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
