package com.it.g.aifix.dto;

import java.util.List;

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

    public List<RagEvidence> safeImageEvidences() {
        return imageEvidences == null ? List.of() : imageEvidences;
    }

    public List<RagEvidence> safeTextEvidences() {
        if (retrievalResponse == null || retrievalResponse.textEvidences() == null) {
            return List.of();
        }
        return retrievalResponse.textEvidences();
    }

    public List<String> safeImageUrls() {
        return imageUrls == null ? List.of() : imageUrls;
    }

    public boolean hasImageUrls() {
        return imageUrls != null && !imageUrls.isEmpty();
    }
}
