package com.it.g.aifix.service.vector;

import java.util.List;

public interface VectorStoreService {

    void upsertChunks(Long documentId);

    List<VectorSearchResult> search(List<Double> queryVector, Long deviceId, Integer topK);

    default List<VectorSearchResult> search(List<Double> queryVector, VectorSearchFilter filter, Integer topK) {
        return search(queryVector, filter == null ? null : filter.deviceId(), topK);
    }

    List<VectorSearchResult> searchByText(String queryText, Long deviceId, Integer topK);

    default List<VectorSearchResult> searchByText(String queryText, VectorSearchFilter filter, Integer topK) {
        return searchByText(queryText, filter == null ? null : filter.deviceId(), topK);
    }

    void deleteByDocumentId(Long documentId);
}
