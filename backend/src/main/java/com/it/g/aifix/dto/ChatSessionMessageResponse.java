package com.it.g.aifix.dto;

import java.time.LocalDateTime;

public record ChatSessionMessageResponse(
        String messageId,
        String role,
        String content,
        String contentType,
        String modelName,
        LocalDateTime createdAt
) {
}
