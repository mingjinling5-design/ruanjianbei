package com.it.g.aifix.service.vector;

import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentImage;

import java.util.List;

/**
 * 视觉向量集合（以图搜图专用）。与描述文本向量集合完全隔离，
 * 二者向量空间不同，禁止混用。
 */
public interface VisualVectorStoreService {

    void upsertVisual(
            KnowledgeDocument document,
            KnowledgeDocumentImage image,
            List<Double> embedding,
            String vectorId
    );

    List<ImageVectorSearchResult> searchVisual(
            List<Double> queryVector,
            VectorSearchFilter filter,
            Integer topK
    );

    void deleteByDocumentId(Long documentId);

    /** 集合是否已存在且可用（含建集合/加载副作用）。 */
    boolean isCollectionReady(int vectorDimension);

    /** 集合中是否已有数据（用于降级判断；不可用/异常返回 false）。 */
    boolean hasAnyEntity();

    CollectionStatus checkCollection();

    record CollectionStatus(
            String status,
            boolean available,
            String endpoint,
            String database,
            String collection,
            Boolean exists,
            String error
    ) {
        static CollectionStatus up(String endpoint, String database, String collection, boolean exists) {
            return new CollectionStatus(exists ? "UP" : "MISSING", exists, endpoint, database, collection, exists, null);
        }

        static CollectionStatus down(String endpoint, String database, String collection, String error) {
            return new CollectionStatus("DOWN", false, endpoint, database, collection, null, error);
        }
    }
}
