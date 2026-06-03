package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;

public record RejectRequest(@NotBlank String reason, String remark) {
}
