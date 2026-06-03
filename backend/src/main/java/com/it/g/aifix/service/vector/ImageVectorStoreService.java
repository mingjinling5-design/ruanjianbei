package com.it.g.aifix.service.vector;

import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentImage;

import java.util.List;

public interface ImageVectorStoreService {

    void upsertImage(
            KnowledgeDocument document,
            KnowledgeDocumentImage image,
            List<Double> embedding,
            String vectorText,
            String vectorId
    );

    List<ImageVectorSearchResult> searchByTextEmbedding(List<Double> queryVector, Long deviceId, Integer topK);

    default List<ImageVectorSearchResult> searchByTextEmbedding(
            List<Double> queryVector,
            VectorSearchFilter filter,
            Integer topK
    ) {
        return searchByTextEmbedding(queryVector, filter == null ? null : filter.deviceId(), topK);
    }

    void deleteByDocumentId(Long documentId);
}
