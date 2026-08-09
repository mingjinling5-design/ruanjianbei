package com.it.g.aifix.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ChatSessionDetailResponse(
        String conversationId,
        String title,
        String mode,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<ChatSessionMessageResponse> messages
) {
}
