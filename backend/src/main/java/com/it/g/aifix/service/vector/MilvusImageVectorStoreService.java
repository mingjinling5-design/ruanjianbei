package com.it.g.aifix.service.vector;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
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

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class MilvusImageVectorStoreService implements ImageVectorStoreService {

    private static final Logger log = LoggerFactory.getLogger(MilvusImageVectorStoreService.class);

    private static final String FIELD_ID = "id";
    private static final String FIELD_EMBEDDING = "embedding";
    private static final String FIELD_DOCUMENT_ID = "document_id";
    private static final String FIELD_IMAGE_ID = "image_id";
    private static final String FIELD_CHUNK_ID = "chunk_id";
    private static final String FIELD_DEVICE_ID = "device_id";
    private static final String FIELD_PAGE_NO = "page_no";
    private static final String FIELD_IMAGE_URL = "image_url";
    private static final String FIELD_IMAGE_TYPE = "image_type";
    private static final String FIELD_DESCRIPTION = "description";
    private static final String FIELD_SEARCHABLE_TEXT = "searchable_text";
    private static final int VECTOR_ID_MAX_LENGTH = 128;
    private static final int IMAGE_URL_MAX_LENGTH = 1024;
    private static final int IMAGE_TYPE_MAX_LENGTH = 128;
    private static final int DESCRIPTION_MAX_LENGTH = 4096;
    private static final int SEARCHABLE_TEXT_MAX_LENGTH = 8192;

    private final MilvusProperties milvusProperties;

    private final Object clientLock = new Object();
    private final Object collectionLock = new Object();
    private volatile MilvusClientV2 client;
    private volatile boolean collectionReady;
    private volatile Integer collectionDimension;

    public MilvusImageVectorStoreService(MilvusProperties milvusProperties) {
        this.milvusProperties = milvusProperties;
    }

    @Override
    public void upsertImage(
            KnowledgeDocument document,
            KnowledgeDocumentImage image,
            List<Double> embedding,
            String vectorText,
            String vectorId
    ) {
        if (embedding == null || embedding.isEmpty()) {
            throw new BusinessException("Image embedding is empty");
        }
        ensureCollection(embedding.size());
        var builder = UpsertReq.builder()
                .collectionName(milvusProperties.resolvedImageCollection())
                .data(List.of(toMilvusEntity(document, image, embedding, vectorText, vectorId)))
                ;
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        client().upsert(builder.build());
    }

    @Override
    public List<ImageVectorSearchResult> searchByTextEmbedding(List<Double> queryVector, Long deviceId, Integer topK) {
        if (queryVector == null || queryVector.isEmpty()) {
            return List.of();
        }

        int limit = topK == null || topK <= 0 ? 5 : Math.min(topK, 20);
        ensureCollection(queryVector.size());
        SearchReq.SearchReqBuilder builder = SearchReq.builder()
                .collectionName(milvusProperties.resolvedImageCollection())
                .annsField(FIELD_EMBEDDING)
                .metricType(IndexParam.MetricType.COSINE)
                .topK(limit)
                .data(List.of(new FloatVec(toFloatList(queryVector))))
                .outputFields(List.of(
                        FIELD_DOCUMENT_ID,
                        FIELD_IMAGE_ID,
                        FIELD_CHUNK_ID,
                        FIELD_PAGE_NO,
                        FIELD_IMAGE_URL,
                        FIELD_IMAGE_TYPE,
                        FIELD_DESCRIPTION,
                        FIELD_SEARCHABLE_TEXT
                ));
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
                .map(this::toImageVectorSearchResult)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public void deleteByDocumentId(Long documentId) {
        if (documentId == null || !hasCollection()) {
            return;
        }
        var builder = DeleteReq.builder()
                .collectionName(milvusProperties.resolvedImageCollection())
                .filter(FIELD_DOCUMENT_ID + " == " + documentId)
                ;
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        client().delete(builder.build());
    }

    private void ensureCollection(int vectorDimension) {
        if (vectorDimension <= 0) {
            throw new BusinessException("Image vector dimension is invalid");
        }
        Integer knownDimension = collectionDimension;
        if (collectionReady && knownDimension != null) {
            if (knownDimension != vectorDimension) {
                throw new BusinessException("Image vector dimension does not match current collection");
            }
            return;
        }

        synchronized (collectionLock) {
            knownDimension = collectionDimension;
            if (collectionReady && knownDimension != null) {
                if (knownDimension != vectorDimension) {
                    throw new BusinessException("Image vector dimension does not match current collection");
                }
                return;
            }
            if (!hasCollection()) {
                if (!milvusProperties.shouldAutoCreateCollection()) {
                    throw new BusinessException("Image vector collection does not exist and auto-create is disabled");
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
                .fieldName(FIELD_IMAGE_ID)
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
                .fieldName(FIELD_PAGE_NO)
                .dataType(DataType.Int64)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_IMAGE_URL)
                .dataType(DataType.VarChar)
                .maxLength(IMAGE_URL_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_IMAGE_TYPE)
                .dataType(DataType.VarChar)
                .maxLength(IMAGE_TYPE_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_DESCRIPTION)
                .dataType(DataType.VarChar)
                .maxLength(DESCRIPTION_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_SEARCHABLE_TEXT)
                .dataType(DataType.VarChar)
                .maxLength(SEARCHABLE_TEXT_MAX_LENGTH)
                .build());

        IndexParam indexParam = IndexParam.builder()
                .fieldName(FIELD_EMBEDDING)
                .indexName("idx_" + FIELD_EMBEDDING)
                .indexType(IndexParam.IndexType.AUTOINDEX)
                .metricType(IndexParam.MetricType.COSINE)
                .build();

        var builder = CreateCollectionReq.builder()
                .collectionName(milvusProperties.resolvedImageCollection())
                .description("Aifix knowledge document image descriptions")
                .collectionSchema(schema)
                .indexParams(List.of(indexParam))
                ;
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        client().createCollection(builder.build());
        log.info(
                "Created Milvus image collection {} with dimension {}",
                milvusProperties.resolvedImageCollection(),
                vectorDimension
        );
    }

    private boolean hasCollection() {
        var builder = HasCollectionReq.builder()
                .collectionName(milvusProperties.resolvedImageCollection());
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        return client().hasCollection(builder.build());
    }

    private void loadCollection() {
        try {
            var builder = LoadCollectionReq.builder()
                    .collectionName(milvusProperties.resolvedImageCollection())
                    .sync(true)
                    .timeout(30_000L)
                    ;
            if (milvusProperties.shouldUseDatabase()) {
                builder.databaseName(milvusProperties.resolvedDatabase());
            }
            client().loadCollection(builder.build());
        } catch (RuntimeException exception) {
            log.debug("Milvus image collection load skipped: {}", exception.getMessage());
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
                log.info("Initialized Milvus image client for {}", milvusProperties.endpointDescription());
            }
            return client;
        }
    }

    private JsonObject toMilvusEntity(
            KnowledgeDocument document,
            KnowledgeDocumentImage image,
            List<Double> embedding,
            String vectorText,
            String vectorId
    ) {
        JsonObject entity = new JsonObject();
        entity.addProperty(FIELD_ID, vectorId);
        entity.add(FIELD_EMBEDDING, toJsonArray(embedding));
        entity.addProperty(FIELD_DOCUMENT_ID, image.getDocumentId());
        entity.addProperty(FIELD_IMAGE_ID, image.getId());
        entity.addProperty(FIELD_CHUNK_ID, nullToZero(image.getChunkId()));
        entity.addProperty(FIELD_DEVICE_ID, document == null ? 0L : nullToZero(document.getDeviceId()));
        entity.addProperty(FIELD_PAGE_NO, image.getPageNo() == null ? 0L : image.getPageNo().longValue());
        entity.addProperty(FIELD_IMAGE_URL, truncate(image.getImageUrl(), IMAGE_URL_MAX_LENGTH));
        entity.addProperty(FIELD_IMAGE_TYPE, truncate(image.getImageType(), IMAGE_TYPE_MAX_LENGTH));
        entity.addProperty(FIELD_DESCRIPTION, truncate(image.getDescription(), DESCRIPTION_MAX_LENGTH));
        entity.addProperty(FIELD_SEARCHABLE_TEXT, truncate(vectorText, SEARCHABLE_TEXT_MAX_LENGTH));
        return entity;
    }

    private ImageVectorSearchResult toImageVectorSearchResult(SearchResp.SearchResult result) {
        Map<String, Object> entity = result.getEntity();
        if (entity == null || entity.isEmpty()) {
            return null;
        }
        Long documentId = asLong(entity.get(FIELD_DOCUMENT_ID));
        Long imageId = asLong(entity.get(FIELD_IMAGE_ID));
        if (documentId == null || imageId == null) {
            return null;
        }
        Long chunkId = zeroToNull(asLong(entity.get(FIELD_CHUNK_ID)));
        Long pageNo = zeroToNull(asLong(entity.get(FIELD_PAGE_NO)));
        return new ImageVectorSearchResult(
                documentId,
                imageId,
                chunkId,
                pageNo == null ? null : pageNo.intValue(),
                asString(entity.get(FIELD_IMAGE_URL)),
                asString(entity.get(FIELD_IMAGE_TYPE)),
                result.getScore() == null ? 0.0D : result.getScore().doubleValue(),
                asString(entity.get(FIELD_DESCRIPTION)),
                asString(entity.get(FIELD_SEARCHABLE_TEXT))
        );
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

    private long nullToZero(Long value) {
        return value == null ? 0L : value;
    }

    private Long zeroToNull(Long value) {
        return value == null || value == 0L ? null : value;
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
}
