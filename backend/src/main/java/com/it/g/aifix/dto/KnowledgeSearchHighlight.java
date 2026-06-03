package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "KnowledgeSearchHighlight", description = "Structured highlight range in a search result")
public record KnowledgeSearchHighlight(
        @Schema(description = "Highlighted field name", example = "snippet")
        String field,

        @Schema(description = "Matched keyword", example = "0.8mm")
        String keyword,

        @Schema(description = "Start offset in the field text", example = "12")
        Integer startOffset,

        @Schema(description = "End offset in the field text", example = "17")
        Integer endOffset
) {
}
