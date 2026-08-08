package com.it.g.aifix.dto;

import java.util.Map;

/** 以图搜图单条相似图片结果。 */
public record VisualImageSearchItem(
        Long documentId,
        Long imageId,
        Long chunkId,
        Integer pageNo,
        String imageUrl,
        String fileName,
        String fileType,
        String sourceType,
        String imageType,
        String sectionTitle,
        String description,
        Double score,
        Map<String, Object> metadata
) {
}
