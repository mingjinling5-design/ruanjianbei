package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(name = "UnifiedKnowledgeSearchResponse", description = "Unified knowledge search response")
public record UnifiedKnowledgeSearchResponse(
        String query,
        String mode,
        List<String> searchTypes,
        Integer topK,
        Integer total,
        List<UnifiedKnowledgeSearchResult> results
) {
}
