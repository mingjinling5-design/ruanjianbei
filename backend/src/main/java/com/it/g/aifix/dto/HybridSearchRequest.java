package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "HybridSearchRequest", description = "Text and image evidence hybrid retrieval debug request")
public record HybridSearchRequest(
        @NotBlank(message = "Search text must not be blank")
        @Schema(description = "User query text", example = "How to align camshaft timing marks")
        String text,

        @Schema(description = "Optional device model filter", example = "DX-2025")
        String deviceModel,

        @Schema(description = "Text chunk topK", example = "5")
        Integer topK,

        @Schema(description = "Image evidence topK", example = "3")
        Integer imageTopK
) {
}
