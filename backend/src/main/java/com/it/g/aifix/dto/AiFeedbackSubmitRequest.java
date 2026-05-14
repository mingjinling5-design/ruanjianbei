package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;

public record AiFeedbackSubmitRequest(
        String conversationId,
        String messageId,
        Long deviceId,
        @NotBlank String questionText,
        String originalAnswer,
        @NotBlank String correctedAnswer
) {
}
