package com.it.g.aifix.service.vector;

public record ImageVectorSearchResult(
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
}
