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
import io.milvus.v2.service.collection.request.DescribeCollectionReq;
import io.milvus.v2.service.collection.request.GetCollectionStatsReq;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class MilvusImageVectorStoreService implements ImageVectorStoreService {

    private static final Logger log = LoggerFactory.getLogger(MilvusImageVectorStoreService.class);

    private static final long GLOBAL_DEVICE_ID = 0L;
    private static final String FIELD_ID = "id";
    private static final String FIELD_EMBEDDING = "embedding";
    private static final String FIELD_DOCUMENT_ID = "document_id";
    private static final String FIELD_IMAGE_ID = "image_id";
    private static final String FIELD_CHUNK_ID = "chunk_id";
    private static final String FIELD_DEVICE_ID = "device_id";
    private static final String FIELD_CHUNK_TEXT = "chunk_text";
    private static final String FIELD_CHUNK_INDEX = "chunk_index";
    private static final String FIELD_PAGE_NO = "page_no";
    private static final String FIELD_PAGE_NUMBER = "page_number";
    private static final String FIELD_IMAGE_URL = "image_url";
    private static final String FIELD_FILE_NAME = "file_name";
    private static final String FIELD_FILE_TYPE = "file_type";
    private static final String FIELD_SOURCE_TYPE = "source_type";
    private static final String FIELD_IMAGE_TYPE = "image_type";
    private static final String FIELD_SECTION_TITLE = "section_title";
    private static final String FIELD_TEXT_START_OFFSET = "text_start_offset";
    private static final String FIELD_TEXT_END_OFFSET = "text_end_offset";
    private static final String FIELD_BBOX = "bbox";
    private static final String FIELD_SOURCE_URL = "source_url";
    private static final String FIELD_VIEWER_URL = "viewer_url";
    private static final String FIELD_DESCRIPTION = "description";
    private static final String FIELD_SEARCHABLE_TEXT = "searchable_text";
    private static final String IMAGE_DESCRIPTION_SOURCE_TYPE = "IMAGE_DESCRIPTION";
    private static final int VECTOR_ID_MAX_LENGTH = 128;
    private static final int IMAGE_URL_MAX_LENGTH = 1024;
    private static final int FILE_NAME_MAX_LENGTH = 255;
    private static final int FILE_TYPE_MAX_LENGTH = 30;
    private static final int SOURCE_TYPE_MAX_LENGTH = 50;
    private static final int IMAGE_TYPE_MAX_LENGTH = 128;
    private static final int SECTION_TITLE_MAX_LENGTH = 255;
    private static final int DESCRIPTION_MAX_LENGTH = 4096;
    private static final int SEARCHABLE_TEXT_MAX_LENGTH = 8192;
    private static final int CHUNK_TEXT_MAX_BYTES = 4096;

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
        return searchByTextEmbedding(queryVector, VectorSearchFilter.device(deviceId), topK);
    }

    @Override
    public List<ImageVectorSearchResult> searchByTextEmbedding(
            List<Double> queryVector,
            VectorSearchFilter filter,
            Integer topK
    ) {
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
                        FIELD_FILE_NAME,
                        FIELD_FILE_TYPE,
                        FIELD_SOURCE_TYPE,
                        FIELD_IMAGE_TYPE,
                        FIELD_SECTION_TITLE,
                        FIELD_DESCRIPTION,
                        FIELD_SEARCHABLE_TEXT
                ));
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        String filterExpression = buildFilterExpression(filter);
        if (!filterExpression.isBlank()) {
            builder.filter(filterExpression);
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
                .filter(imageDeleteFilter(documentId))
                ;
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        client().delete(builder.build());
    }

    public CollectionStatus checkCollection() {
        try {
            boolean exists = hasCollection();
            if (exists) {
                validateCollectionSchema(null);
                Long entityCount = collectionEntityCount();
                if (entityCount != null && entityCount == 0L) {
                    log.warn("Milvus image-description collection {} is structurally valid but empty; approved knowledge images need reindexing",
                            milvusProperties.resolvedImageCollection());
                }
            }
            return CollectionStatus.up(
                    milvusProperties.endpointDescription(),
                    milvusProperties.resolvedDatabase(),
                    milvusProperties.resolvedImageCollection(),
                    exists
            );
        } catch (RuntimeException exception) {
            return CollectionStatus.down(
                    milvusProperties.endpointDescription(),
                    milvusProperties.resolvedDatabase(),
                    milvusProperties.resolvedImageCollection(),
                    exception.getClass().getSimpleName() + ": " + exception.getMessage()
            );
        }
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
            // 不能只依据 hasCollection 判断可用，历史上出现过只有 id/embedding 的错误集合。
            validateCollectionSchema(vectorDimension);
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
                .fieldName(FIELD_FILE_NAME)
                .dataType(DataType.VarChar)
                .maxLength(FILE_NAME_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_FILE_TYPE)
                .dataType(DataType.VarChar)
                .maxLength(FILE_TYPE_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_SOURCE_TYPE)
                .dataType(DataType.VarChar)
                .maxLength(SOURCE_TYPE_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_IMAGE_TYPE)
                .dataType(DataType.VarChar)
                .maxLength(IMAGE_TYPE_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_SECTION_TITLE)
                .dataType(DataType.VarChar)
                .maxLength(SECTION_TITLE_MAX_LENGTH)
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

    private void validateCollectionSchema(Integer expectedDimension) {
        var builder = DescribeCollectionReq.builder()
                .collectionName(milvusProperties.resolvedImageCollection());
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        var description = client().describeCollection(builder.build());
        var schema = description == null ? null : description.getCollectionSchema();
        if (schema == null) {
            throw new BusinessException("Milvus image-description collection schema is unavailable: "
                    + milvusProperties.resolvedImageCollection());
        }

        var idField = requireField(schema, FIELD_ID, DataType.VarChar);
        if (!Boolean.TRUE.equals(idField.getIsPrimaryKey())) {
            throw new BusinessException("Milvus image-description collection field id is not the primary key: "
                    + milvusProperties.resolvedImageCollection());
        }
        var embeddingField = requireField(schema, FIELD_EMBEDDING, DataType.FloatVector);
        if (expectedDimension != null && !Objects.equals(expectedDimension, embeddingField.getDimension())) {
            throw new BusinessException("Milvus image-description collection dimension mismatch: expected "
                    + expectedDimension + ", actual " + embeddingField.getDimension());
        }

        requireField(schema, FIELD_DOCUMENT_ID, DataType.Int64);
        requireField(schema, FIELD_IMAGE_ID, DataType.Int64);
        requireField(schema, FIELD_CHUNK_ID, DataType.Int64);
        requireField(schema, FIELD_DEVICE_ID, DataType.Int64);
        requireField(schema, FIELD_PAGE_NO, DataType.Int64);
        requireField(schema, FIELD_IMAGE_URL, DataType.VarChar);
        requireField(schema, FIELD_FILE_NAME, DataType.VarChar);
        requireField(schema, FIELD_FILE_TYPE, DataType.VarChar);
        requireField(schema, FIELD_SOURCE_TYPE, DataType.VarChar);
        requireField(schema, FIELD_IMAGE_TYPE, DataType.VarChar);
        requireField(schema, FIELD_SECTION_TITLE, DataType.VarChar);
        requireField(schema, FIELD_DESCRIPTION, DataType.VarChar);
        requireField(schema, FIELD_SEARCHABLE_TEXT, DataType.VarChar);
    }

    private CreateCollectionReq.FieldSchema requireField(
            CreateCollectionReq.CollectionSchema schema,
            String fieldName,
            DataType expectedType
    ) {
        var field = schema.getField(fieldName);
        if (field == null || !Objects.equals(expectedType, field.getDataType())) {
            String actualType = field == null || field.getDataType() == null
                    ? "missing"
                    : field.getDataType().name();
            throw new BusinessException("Milvus image-description collection field mismatch: "
                    + fieldName + " expected " + expectedType.name() + ", actual " + actualType);
        }
        return field;
    }

    private Long collectionEntityCount() {
        try {
            var builder = GetCollectionStatsReq.builder()
                    .collectionName(milvusProperties.resolvedImageCollection());
            if (milvusProperties.shouldUseDatabase()) {
                builder.databaseName(milvusProperties.resolvedDatabase());
            }
            var stats = client().getCollectionStats(builder.build());
            return stats == null ? null : stats.getNumOfEntities();
        } catch (RuntimeException exception) {
            log.debug("Milvus image-description collection stats skipped: {}", exception.getMessage());
            return null;
        }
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
        entity.addProperty(FIELD_CHUNK_TEXT, truncateUtf8(vectorText, CHUNK_TEXT_MAX_BYTES));
        entity.addProperty(FIELD_CHUNK_INDEX, 0L);
        entity.addProperty(FIELD_PAGE_NO, image.getPageNo() == null ? 0L : image.getPageNo().longValue());
        entity.addProperty(FIELD_PAGE_NUMBER, image.getPageNo() == null ? 0L : image.getPageNo().longValue());
        entity.addProperty(FIELD_IMAGE_URL, truncate(image.getImageUrl(), IMAGE_URL_MAX_LENGTH));
        entity.addProperty(FIELD_FILE_NAME, truncate(firstNonBlank(image.getFileName(), document == null ? null : document.getFileName()), FILE_NAME_MAX_LENGTH));
        entity.addProperty(FIELD_FILE_TYPE, truncate(document == null ? null : document.getFileType(), FILE_TYPE_MAX_LENGTH));
        entity.addProperty(FIELD_SOURCE_TYPE, IMAGE_DESCRIPTION_SOURCE_TYPE);
        entity.addProperty(FIELD_IMAGE_TYPE, truncate(image.getImageType(), IMAGE_TYPE_MAX_LENGTH));
        entity.addProperty(FIELD_SECTION_TITLE, truncate(image.getSectionTitle(), SECTION_TITLE_MAX_LENGTH));
        entity.addProperty(FIELD_TEXT_START_OFFSET, 0L);
        entity.addProperty(FIELD_TEXT_END_OFFSET, 0L);
        entity.addProperty(FIELD_BBOX, "");
        entity.addProperty(FIELD_SOURCE_URL, truncate(image.getImageUrl(), IMAGE_URL_MAX_LENGTH));
        entity.addProperty(FIELD_VIEWER_URL, truncate(image.getImageUrl(), IMAGE_URL_MAX_LENGTH));
        entity.addProperty(FIELD_DESCRIPTION, truncateUtf8(image.getDescription(), DESCRIPTION_MAX_LENGTH));
        entity.addProperty(FIELD_SEARCHABLE_TEXT, truncateUtf8(vectorText, SEARCHABLE_TEXT_MAX_LENGTH));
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
                asString(entity.get(FIELD_SEARCHABLE_TEXT)),
                resultMetadata(entity)
        );
    }

    private Map<String, Object> resultMetadata(Map<String, Object> entity) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        putIfNotNull(metadata, "documentId", asLong(entity.get(FIELD_DOCUMENT_ID)));
        putIfNotNull(metadata, "imageId", asLong(entity.get(FIELD_IMAGE_ID)));
        putIfNotNull(metadata, "chunkId", zeroToNull(asLong(entity.get(FIELD_CHUNK_ID))));
        putIfNotNull(metadata, "pageNumber", zeroToNull(asLong(entity.get(FIELD_PAGE_NO))));
        putIfNotBlank(metadata, "sourceUrl", asString(entity.get(FIELD_IMAGE_URL)));
        putIfNotBlank(metadata, "viewerUrl", asString(entity.get(FIELD_IMAGE_URL)));
        putIfNotBlank(metadata, "fileName", asString(entity.get(FIELD_FILE_NAME)));
        putIfNotBlank(metadata, "fileType", asString(entity.get(FIELD_FILE_TYPE)));
        putIfNotBlank(metadata, "sourceType", asString(entity.get(FIELD_SOURCE_TYPE)));
        putIfNotBlank(metadata, "imageType", asString(entity.get(FIELD_IMAGE_TYPE)));
        putIfNotBlank(metadata, "sectionTitle", asString(entity.get(FIELD_SECTION_TITLE)));
        return metadata;
    }

    private String buildFilterExpression(VectorSearchFilter filter) {
        List<String> conditions = new ArrayList<>();
        if (filter != null && filter.deviceId() != null) {
            conditions.add(numberFilter(FIELD_DEVICE_ID, List.of(filter.deviceId(), GLOBAL_DEVICE_ID)));
        }
        if (filter != null && !filter.effectiveDocumentIds().isEmpty()) {
            conditions.add(numberFilter(FIELD_DOCUMENT_ID, filter.effectiveDocumentIds()));
        }
        if (filter != null && !filter.effectiveFileTypes().isEmpty()) {
            conditions.add(stringFilter(FIELD_FILE_TYPE, filter.effectiveFileTypes()));
        }
        if (filter != null && hasText(filter.sourceType())) {
            conditions.add(FIELD_SOURCE_TYPE + " == \"" + escapeFilterString(filter.sourceType()) + "\"");
        } else if (sharesCollectionWithText()) {
            conditions.add(FIELD_SOURCE_TYPE + " == \"" + IMAGE_DESCRIPTION_SOURCE_TYPE + "\"");
        }
        return String.join(" && ", conditions);
    }

    private String imageDeleteFilter(Long documentId) {
        String filter = FIELD_DOCUMENT_ID + " == " + documentId;
        if (sharesCollectionWithText()) {
            filter += " && " + FIELD_SOURCE_TYPE + " == \"" + IMAGE_DESCRIPTION_SOURCE_TYPE + "\"";
        }
        return filter;
    }

    private boolean sharesCollectionWithText() {
        return milvusProperties.resolvedImageCollection().equals(milvusProperties.resolvedCollection());
    }

    private String numberFilter(String field, List<Long> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        if (values.size() == 1) {
            return field + " == " + values.get(0);
        }
        return field + " in [" + values.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(",")) + "]";
    }

    private String stringFilter(String field, List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        if (values.size() == 1) {
            return field + " == \"" + escapeFilterString(values.get(0)) + "\"";
        }
        return field + " in [" + values.stream()
                .map(value -> "\"" + escapeFilterString(value) + "\"")
                .collect(Collectors.joining(",")) + "]";
    }

    private String escapeFilterString(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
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

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private void putIfNotNull(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private void putIfNotBlank(Map<String, Object> target, String key, String value) {
        if (hasText(value)) {
            target.put(key, value);
        }
    }

    private String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    private String truncateUtf8(String text, int maxBytes) {
        if (text == null || maxBytes <= 0) {
            return "";
        }
        int bytes = 0;
        int end = 0;
        while (end < text.length()) {
            int codePoint = text.codePointAt(end);
            int charCount = Character.charCount(codePoint);
            int codePointBytes = new String(Character.toChars(codePoint)).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            if (bytes + codePointBytes > maxBytes) {
                break;
            }
            bytes += codePointBytes;
            end += charCount;
        }
        return text.substring(0, end);
    }

    @PreDestroy
    public void close() {
        MilvusClientV2 currentClient = client;
        if (currentClient != null) {
            currentClient.close();
        }
    }

    public record CollectionStatus(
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
