package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;

public record ChatRequest(
        String conversationId,
        @NotBlank String prompt,
        Long deviceId,
        Boolean useKnowledge,
        Integer topK,
        Integer imageTopK
) {
}
