package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;

public record VisionRequest(
        @NotBlank String imageUrl,
        String prompt
) {
}
