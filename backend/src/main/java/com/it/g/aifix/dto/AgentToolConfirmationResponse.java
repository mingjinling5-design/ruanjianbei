package com.it.g.aifix.dto;

import java.time.LocalDateTime;

public record AgentToolConfirmationResponse(
        String confirmationId,
        String runId,
        Long stepId,
        String toolName,
        String status,
        Long requestedBy,
        Long confirmedBy,
        LocalDateTime confirmedAt,
        Long rejectedBy,
        LocalDateTime rejectedAt,
        LocalDateTime executedAt,
        String requestJson,
        String responseJson,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
