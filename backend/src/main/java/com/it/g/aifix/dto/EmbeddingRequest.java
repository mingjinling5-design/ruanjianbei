package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;

public record EmbeddingRequest(@NotBlank String text) {
}
