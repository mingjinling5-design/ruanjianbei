package com.it.g.aifix.dto;

public record KnowledgeSearchItem(
        Long documentId,
        Long chunkId,
        String title,
        String fileUrl,
        Double score,
        String excerpt
) {
}
