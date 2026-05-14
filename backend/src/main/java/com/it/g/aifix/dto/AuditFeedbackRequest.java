package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotNull;

public record AuditFeedbackRequest(
        @NotNull Boolean approved,
        String rejectReason,
        String reviewRemark
) {
}
