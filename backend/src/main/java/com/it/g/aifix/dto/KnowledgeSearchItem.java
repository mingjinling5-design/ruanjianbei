package com.it.g.aifix.dto;

public record KnowledgeSearchItem(
        Long documentId,
        Long chunkId,
        String title,
        String fileUrl,
        Double score,
        String excerpt,
        RagSourceLocation sourceLocation
) {
    public KnowledgeSearchItem(
            Long documentId,
            Long chunkId,
            String title,
            String fileUrl,
            Double score,
            String excerpt
    ) {
        this(documentId, chunkId, title, fileUrl, score, excerpt, null);
    }
}
