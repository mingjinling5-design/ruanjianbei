package com.it.g.aifix.dto;

import java.util.List;

public record KnowledgeSearchResponse(
        String queryText,
        String imageInsight,
        String deviceModel,
        List<KnowledgeSearchItem> results
) {
}
