package com.it.g.aifix.dto;

import java.util.List;

public record ChatGenerationOptions(
        String modelPrompt,
        List<RagEvidence> imageEvidences
) {
    public static ChatGenerationOptions none() {
        return new ChatGenerationOptions(null, List.of());
    }

    public String effectivePrompt(String fallbackPrompt) {
        return modelPrompt == null || modelPrompt.isBlank() ? fallbackPrompt : modelPrompt;
    }

    public List<RagEvidence> safeImageEvidences() {
        return imageEvidences == null ? List.of() : imageEvidences;
    }
}
