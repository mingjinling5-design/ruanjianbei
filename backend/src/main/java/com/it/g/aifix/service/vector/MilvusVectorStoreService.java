package com.it.g.aifix.service.vector;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.model.EmbeddingModelService;
import io.milvus.v2.client.ConnectConfig;
import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.common.DataType;
import io.milvus.v2.common.IndexParam;
import io.milvus.v2.service.collection.request.AddFieldReq;
import io.milvus.v2.service.collection.request.CreateCollectionReq;
import io.milvus.v2.service.collection.request.HasCollectionReq;
import io.milvus.v2.service.collection.request.LoadCollectionReq;
import io.milvus.v2.service.vector.request.DeleteReq;
import io.milvus.v2.service.vector.request.SearchReq;
import io.milvus.v2.service.vector.request.UpsertReq;
import io.milvus.v2.service.vector.request.data.FloatVec;
import io.milvus.v2.service.vector.response.SearchResp;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MilvusVectorStoreService implements VectorStoreService {

    private static final Logger log = LoggerFactory.getLogger(MilvusVectorStoreService.class);

    private static final String FIELD_ID = "id";
    private static final String FIELD_EMBEDDING = "embedding";
    private static final String FIELD_DOCUMENT_ID = "document_id";
    private static final String FIELD_CHUNK_ID = "chunk_id";
    private static final String FIELD_DEVICE_ID = "device_id";
    private static final String FIELD_CHUNK_TEXT = "chunk_text";
    private static final int VECTOR_ID_MAX_LENGTH = 128;
    private static final int CHUNK_TEXT_MAX_LENGTH = 4096;

    private final MilvusProperties milvusProperties;
    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;
    private final EmbeddingModelService embeddingModelService;

    private final Object clientLock = new Object();
    private final Object collectionLock = new Object();
    private volatile MilvusClientV2 client;
    private volatile boolean collectionReady;
    private volatile Integer collectionDimension;

    public MilvusVectorStoreService(
            MilvusProperties milvusProperties,
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            EmbeddingModelService embeddingModelService
    ) {
        this.milvusProperties = milvusProperties;
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.embeddingModelService = embeddingModelService;
    }

    @Override
    public void upsertChunks(Long documentId) {
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId));
        if (chunks.isEmpty()) {
            throw new BusinessException("文档分块为空，无法写入向量库");
        }

        KnowledgeDocument document = documentMapper.selectById(documentId);
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            throw new BusinessException("知识库文档不存在，无法写入向量库");
        }

        List<VectorRow> rows = new ArrayList<>(chunks.size());
        for (KnowledgeDocumentChunk chunk : chunks) {
            if (chunk.getChunkText() == null || chunk.getChunkText().isBlank()) {
                continue;
            }
            List<Double> embedding = embeddingModelService.embedText(chunk.getChunkText());
            ensureCollection(embedding.size());
            String vectorId = buildVectorId(documentId, chunk.getChunkIndex());
            rows.add(new VectorRow(chunk, vectorId, embedding));
        }

        if (rows.isEmpty()) {
            throw new BusinessException("有效文档分块为空，无法写入向量库");
        }

        var upsertBuilder = UpsertReq.builder()
                .collectionName(milvusProperties.resolvedCollection())
                .data(rows.stream()
                        .map(row -> toMilvusEntity(document, row))
                        .toList());
        if (milvusProperties.shouldUseDatabase()) {
            upsertBuilder.databaseName(milvusProperties.resolvedDatabase());
        }
        client().upsert(upsertBuilder.build());

        for (VectorRow row : rows) {
            KnowledgeDocumentChunk chunk = row.chunk();
            chunk.setVectorId(row.vectorId());
            chunk.setVectorStatus(VectorStatus.INDEXED);
            chunkMapper.updateById(chunk);
        }

        document.setVectorStatus(VectorStatus.INDEXED);
        document.setVectorCollection(milvusProperties.resolvedCollection());
        document.setVectorDocKey("doc-" + documentId);
        documentMapper.updateById(document);
    }

    @Override
    public List<VectorSearchResult> search(List<Double> queryVector, Long deviceId, Integer topK) {
        if (queryVector == null || queryVector.isEmpty()) {
            return List.of();
        }

        int limit = topK == null || topK <= 0 ? 5 : Math.min(topK, 20);
        ensureCollection(queryVector.size());
        SearchReq.SearchReqBuilder builder = SearchReq.builder()
                .collectionName(milvusProperties.resolvedCollection())
                .annsField(FIELD_EMBEDDING)
                .metricType(IndexParam.MetricType.COSINE)
                .topK(limit)
                .data(List.of(new FloatVec(toFloatList(queryVector))))
                .outputFields(List.of(FIELD_DOCUMENT_ID, FIELD_CHUNK_ID, FIELD_CHUNK_TEXT));
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        if (deviceId != null) {
            builder.filter(FIELD_DEVICE_ID + " == " + deviceId);
        }

        SearchResp response = client().search(builder.build());
        if (response.getSearchResults() == null || response.getSearchResults().isEmpty()) {
            return List.of();
        }
        return response.getSearchResults().get(0).stream()
                .map(this::toVectorSearchResult)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public List<VectorSearchResult> searchByText(String queryText, Long deviceId, Integer topK) {
        if (queryText == null || queryText.isBlank()) {
            return List.of();
        }
        List<KnowledgeDocument> documents = documentMapper.selectList(new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getReviewStatus, ReviewStatus.APPROVED)
                .eq(deviceId != null, KnowledgeDocument::getDeviceId, deviceId));
        Set<Long> documentIds = documents.stream().map(KnowledgeDocument::getId).collect(Collectors.toSet());
        if (documentIds.isEmpty()) {
            return List.of();
        }

        int limit = topK == null || topK <= 0 ? 5 : topK;
        return chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                        .in(KnowledgeDocumentChunk::getDocumentId, documentIds))
                .stream()
                .map(chunk -> new VectorSearchResult(
                        chunk.getDocumentId(),
                        chunk.getId(),
                        score(queryText, chunk.getChunkText()),
                        chunk.getChunkText()
                ))
                .filter(result -> result.score() > 0)
                .sorted(Comparator.comparing(VectorSearchResult::score).reversed())
                .limit(limit)
                .toList();
    }

    @Override
    public void deleteByDocumentId(Long documentId) {
        if (documentId == null) {
            return;
        }
        if (hasCollection()) {
            var deleteBuilder = DeleteReq.builder()
                    .collectionName(milvusProperties.resolvedCollection())
                    .filter(FIELD_DOCUMENT_ID + " == " + documentId);
            if (milvusProperties.shouldUseDatabase()) {
                deleteBuilder.databaseName(milvusProperties.resolvedDatabase());
            }
            client().delete(deleteBuilder.build());
        }

        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId));
        for (KnowledgeDocumentChunk chunk : chunks) {
            chunk.setVectorId(null);
            chunk.setVectorStatus(VectorStatus.NOT_INDEXED);
            chunkMapper.updateById(chunk);
        }
    }

    private double score(String queryText, String chunkText) {
        String query = queryText.toLowerCase(Locale.ROOT);
        String text = chunkText == null ? "" : chunkText.toLowerCase(Locale.ROOT);
        double score = text.contains(query) ? 1.0 : 0.0;
        for (String token : query.split("[\\s,，。.;；:：/\\\\|()（）\\[\\]{}<>《》!?！？]+")) {
            if (!token.isBlank() && text.contains(token)) {
                score += 0.2;
            }
        }
        return score;
    }

    private void ensureCollection(int vectorDimension) {
        if (vectorDimension <= 0) {
            throw new BusinessException("向量维度异常，无法初始化向量集合");
        }
        Integer knownDimension = collectionDimension;
        if (collectionReady && knownDimension != null) {
            if (knownDimension != vectorDimension) {
                throw new BusinessException("向量维度与当前 Collection 不一致");
            }
            return;
        }

        synchronized (collectionLock) {
            knownDimension = collectionDimension;
            if (collectionReady && knownDimension != null) {
                if (knownDimension != vectorDimension) {
                    throw new BusinessException("向量维度与当前 Collection 不一致");
                }
                return;
            }
            if (!hasCollection()) {
                if (!milvusProperties.shouldAutoCreateCollection()) {
                    throw new BusinessException("向量 Collection 不存在，且未开启自动创建");
                }
                createCollection(vectorDimension);
            }
            loadCollection();
            collectionDimension = vectorDimension;
            collectionReady = true;
        }
    }

    private void createCollection(int vectorDimension) {
        CreateCollectionReq.CollectionSchema schema = MilvusClientV2.CreateSchema();
        schema.setEnableDynamicField(true);
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_ID)
                .dataType(DataType.VarChar)
                .isPrimaryKey(true)
                .autoID(false)
                .maxLength(VECTOR_ID_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_EMBEDDING)
                .dataType(DataType.FloatVector)
                .dimension(vectorDimension)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_DOCUMENT_ID)
                .dataType(DataType.Int64)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_CHUNK_ID)
                .dataType(DataType.Int64)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_DEVICE_ID)
                .dataType(DataType.Int64)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_CHUNK_TEXT)
                .dataType(DataType.VarChar)
                .maxLength(CHUNK_TEXT_MAX_LENGTH)
                .build());

        IndexParam indexParam = IndexParam.builder()
                .fieldName(FIELD_EMBEDDING)
                .indexName("idx_" + FIELD_EMBEDDING)
                .indexType(IndexParam.IndexType.AUTOINDEX)
                .metricType(IndexParam.MetricType.COSINE)
                .build();

        var createBuilder = CreateCollectionReq.builder()
                .collectionName(milvusProperties.resolvedCollection())
                .description("Aifix knowledge document chunks")
                .collectionSchema(schema)
                .indexParams(List.of(indexParam));
        if (milvusProperties.shouldUseDatabase()) {
            createBuilder.databaseName(milvusProperties.resolvedDatabase());
        }
        client().createCollection(createBuilder.build());
        log.info("Created Milvus collection {} with dimension {}", milvusProperties.resolvedCollection(), vectorDimension);
    }

    private boolean hasCollection() {
        var builder = HasCollectionReq.builder()
                .collectionName(milvusProperties.resolvedCollection());
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        return client().hasCollection(builder.build());
    }

    private void loadCollection() {
        try {
            var builder = LoadCollectionReq.builder()
                    .collectionName(milvusProperties.resolvedCollection())
                    .sync(true)
                    .timeout(30_000L);
            if (milvusProperties.shouldUseDatabase()) {
                builder.databaseName(milvusProperties.resolvedDatabase());
            }
            client().loadCollection(builder.build());
        } catch (RuntimeException exception) {
            log.debug("Milvus collection load skipped: {}", exception.getMessage());
        }
    }

    private MilvusClientV2 client() {
        MilvusClientV2 currentClient = client;
        if (currentClient != null) {
            return currentClient;
        }
        synchronized (clientLock) {
            if (client == null) {
                ConnectConfig.ConnectConfigBuilder builder = ConnectConfig.builder()
                        .uri(milvusProperties.resolvedUri())
                        .connectTimeoutMs(milvusProperties.resolvedConnectTimeoutMs())
                        .rpcDeadlineMs(milvusProperties.resolvedRpcDeadlineMs());
                if (milvusProperties.shouldUseDatabase()) {
                    builder.dbName(milvusProperties.resolvedDatabase());
                }
                if (milvusProperties.token() != null && !milvusProperties.token().isBlank()) {
                    builder.token(milvusProperties.token());
                }
                client = new MilvusClientV2(builder.build());
                log.info("Initialized Milvus client for {}", milvusProperties.endpointDescription());
            }
            return client;
        }
    }

    private JsonObject toMilvusEntity(KnowledgeDocument document, VectorRow row) {
        JsonObject entity = new JsonObject();
        entity.addProperty(FIELD_ID, row.vectorId());
        entity.add(FIELD_EMBEDDING, toJsonArray(row.embedding()));
        entity.addProperty(FIELD_DOCUMENT_ID, row.chunk().getDocumentId());
        entity.addProperty(FIELD_CHUNK_ID, row.chunk().getId());
        entity.addProperty(FIELD_DEVICE_ID, document.getDeviceId() == null ? 0L : document.getDeviceId());
        entity.addProperty(FIELD_CHUNK_TEXT, truncate(row.chunk().getChunkText(), CHUNK_TEXT_MAX_LENGTH));
        return entity;
    }

    private VectorSearchResult toVectorSearchResult(SearchResp.SearchResult result) {
        Map<String, Object> entity = result.getEntity();
        if (entity == null || entity.isEmpty()) {
            return null;
        }
        Long documentId = asLong(entity.get(FIELD_DOCUMENT_ID));
        Long chunkId = asLong(entity.get(FIELD_CHUNK_ID));
        String text = asString(entity.get(FIELD_CHUNK_TEXT));
        if (documentId == null || chunkId == null) {
            return null;
        }
        return new VectorSearchResult(
                documentId,
                chunkId,
                result.getScore() == null ? 0.0 : result.getScore().doubleValue(),
                text
        );
    }

    private String buildVectorId(Long documentId, Integer chunkIndex) {
        return "doc-" + documentId + "-chunk-" + chunkIndex;
    }

    private JsonArray toJsonArray(List<Double> vector) {
        JsonArray array = new JsonArray();
        for (Double value : vector) {
            array.add(value == null ? 0.0D : value);
        }
        return array;
    }

    private List<Float> toFloatList(List<Double> vector) {
        return vector.stream()
                .map(value -> value == null ? 0.0F : value.floatValue())
                .toList();
    }

    private Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String asString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    @PreDestroy
    public void close() {
        MilvusClientV2 currentClient = client;
        if (currentClient != null) {
            currentClient.close();
        }
    }

    private record VectorRow(KnowledgeDocumentChunk chunk, String vectorId, List<Double> embedding) {
    }
}
