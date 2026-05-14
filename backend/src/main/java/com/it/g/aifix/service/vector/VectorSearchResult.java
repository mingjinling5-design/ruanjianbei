package com.it.g.aifix.service.vector;

public record VectorSearchResult(
        Long documentId,
        Long chunkId,
        Double score,
        String text
) {
}
