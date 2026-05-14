package com.it.g.aifix.service.vector;

import java.util.List;

public interface VectorStoreService {

    void upsertChunks(Long documentId);

    List<VectorSearchResult> search(List<Double> queryVector, Long deviceId, Integer topK);

    List<VectorSearchResult> searchByText(String queryText, Long deviceId, Integer topK);

    void deleteByDocumentId(Long documentId);
}
