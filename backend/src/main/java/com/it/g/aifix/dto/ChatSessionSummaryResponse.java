package com.it.g.aifix.dto;

import java.time.LocalDateTime;

public record ChatSessionSummaryResponse(
        String conversationId,
        String title,
        String mode,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        long messageCount
) {
}
