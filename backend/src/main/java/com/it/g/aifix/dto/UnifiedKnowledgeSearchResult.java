package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(name = "UnifiedKnowledgeSearchResult", description = "Unified knowledge search result item")
public record UnifiedKnowledgeSearchResult(
        Long documentId,
        Long chunkId,
        Long imageId,
        Integer chunkIndex,
        String title,
        String snippet,
        Double score,
        Double retrievalScore,
        Double rerankScore,
        String sourceType,
        Integer pageNumber,
        Object bbox,
        String sourceUrl,
        String viewerUrl,
        List<KnowledgeSearchHighlight> highlights,
        /** 0-100 展示用匹配度：rerank logits 走 sigmoid（2.85→94%，0→50%，负→<50%），其余 cosine/词法分 ×100。 */
        Double displayScore
) {
}
