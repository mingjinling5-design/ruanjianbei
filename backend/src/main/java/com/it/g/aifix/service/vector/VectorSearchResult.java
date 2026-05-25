package com.it.g.aifix.service.vector;

import java.util.Map;

public record VectorSearchResult(
        Long documentId,
        Long chunkId,
        Double score,
        String text,
        Map<String, Object> metadata
) {
    public VectorSearchResult(Long documentId, Long chunkId, Double score, String text) {
        this(documentId, chunkId, score, text, Map.of());
    }
}
