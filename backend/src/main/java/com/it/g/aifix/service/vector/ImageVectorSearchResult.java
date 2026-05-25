package com.it.g.aifix.service.vector;

import java.util.Map;

public record ImageVectorSearchResult(
        Long documentId,
        Long imageId,
        Long chunkId,
        Integer pageNo,
        String imageUrl,
        String imageType,
        Double score,
        String description,
        String searchableText,
        Map<String, Object> metadata
) {
    public ImageVectorSearchResult(
            Long documentId,
            Long imageId,
            Long chunkId,
            Integer pageNo,
            String imageUrl,
            String imageType,
            Double score,
            String description,
            String searchableText
    ) {
        this(documentId, imageId, chunkId, pageNo, imageUrl, imageType, score, description, searchableText, Map.of());
    }
}
