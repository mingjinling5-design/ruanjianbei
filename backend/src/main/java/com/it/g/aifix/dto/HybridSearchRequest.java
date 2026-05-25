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

        @Schema(description = "Optional knowledge document id filter", example = "12")
        Long documentId,

        @Schema(description = "Optional file type filter", example = "PDF")
        String fileType,

        @Schema(description = "Optional source extraction type filter", example = "PDF_NATIVE_TEXT")
        String sourceType,

        @Schema(description = "Text chunk topK", example = "5")
        Integer topK,

        @Schema(description = "Image evidence topK", example = "3")
        Integer imageTopK
) {
}
