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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MilvusVectorStoreService implements VectorStoreService {

    private static final Logger log = LoggerFactory.getLogger(MilvusVectorStoreService.class);

    private static final long GLOBAL_DEVICE_ID = 0L;
    private static final String FIELD_ID = "id";
    private static final String FIELD_EMBEDDING = "embedding";
    private static final String FIELD_DOCUMENT_ID = "document_id";
    private static final String FIELD_CHUNK_ID = "chunk_id";
    private static final String FIELD_DEVICE_ID = "device_id";
    private static final String FIELD_CHUNK_TEXT = "chunk_text";
    private static final String FIELD_CHUNK_INDEX = "chunk_index";
    private static final String FIELD_FILE_NAME = "file_name";
    private static final String FIELD_FILE_TYPE = "file_type";
    private static final String FIELD_SOURCE_TYPE = "source_type";
    private static final String FIELD_PAGE_NUMBER = "page_number";
    private static final String FIELD_SECTION_TITLE = "section_title";
    private static final String FIELD_TEXT_START_OFFSET = "text_start_offset";
    private static final String FIELD_TEXT_END_OFFSET = "text_end_offset";
    private static final String FIELD_BBOX = "bbox";
    private static final String FIELD_SOURCE_URL = "source_url";
    private static final String FIELD_VIEWER_URL = "viewer_url";
    private static final String IMAGE_DESCRIPTION_SOURCE_TYPE = "IMAGE_DESCRIPTION";
    private static final int VECTOR_ID_MAX_LENGTH = 128;
    private static final int CHUNK_TEXT_MAX_LENGTH = 4096;
    private static final int FILE_NAME_MAX_LENGTH = 255;
    private static final int FILE_TYPE_MAX_LENGTH = 30;
    private static final int SOURCE_TYPE_MAX_LENGTH = 50;
    private static final int SECTION_TITLE_MAX_LENGTH = 255;
    private static final int BBOX_MAX_LENGTH = 1024;
    private static final int URL_MAX_LENGTH = 768;
    /** 龙芯 bge-m3 llama.cpp 的物理单条输入上限为 512 tokens，留出安全余量。 */
    private static final int EMBEDDING_TEXT_MAX_CHARS = 420;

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

        List<VectorRow> rows = embedChunks(chunks);
        if (rows.isEmpty()) {
            throw new BusinessException("有效文档分块为空，无法写入向量库");
        }

        List<VectorRow> failedRows = upsertRows(document, rows);
        Set<Long> failedChunkIds = failedRows.stream()
                .map(row -> row.chunk().getId())
                .collect(Collectors.toSet());

        for (VectorRow row : rows) {
            if (failedChunkIds.contains(row.chunk().getId())) {
                continue;
            }
            KnowledgeDocumentChunk chunk = row.chunk();
            chunk.setVectorId(row.vectorId());
            chunk.setVectorStatus(VectorStatus.INDEXED);
            chunkMapper.updateById(chunk);
        }

        if (!failedRows.isEmpty()) {
            String failedDetails = failedRows.stream()
                    .map(row -> "chunkId=" + row.chunk().getId()
                            + "(index=" + row.chunk().getChunkIndex() + ")")
                    .collect(Collectors.joining(", "));
            throw new BusinessException("Milvus upsert partially failed for document " + documentId + ": " + failedDetails);
        }

        document.setVectorStatus(VectorStatus.INDEXED);
        document.setVectorCollection(milvusProperties.resolvedCollection());
        document.setVectorDocKey("doc-" + documentId);
        documentMapper.updateById(document);
    }

    /**
     * 批量生成 chunk 向量：优先一次批量 embedding；批量失败时逐条回退，
     * 失败条目记录具体 chunkId/chunkIndex 后跳过，不因单条失败丢失整篇索引。
     */
    List<VectorRow> embedChunks(List<KnowledgeDocumentChunk> chunks) {
        List<KnowledgeDocumentChunk> candidates = new ArrayList<>(chunks.size());
        for (KnowledgeDocumentChunk chunk : chunks) {
            if (chunk.getChunkText() != null && !chunk.getChunkText().isBlank()) {
                candidates.add(chunk);
            } else {
                log.warn("Skipping blank chunk id={} index={} for document {}",
                        chunk.getId(), chunk.getChunkIndex(), chunk.getDocumentId());
            }
        }
        if (candidates.isEmpty()) {
            return List.of();
        }

        List<String> texts = candidates.stream()
                .map(chunk -> embeddingText(chunk.getChunkText(), chunk.getId()))
                .toList();
        List<List<Double>> embeddings = null;
        try {
            embeddings = embeddingModelService.embedTexts(texts);
        } catch (Exception batchException) {
            log.warn("Batch embedding failed for document {} ({} chunks): {}; falling back to per-chunk embedding",
                    candidates.get(0).getDocumentId(), texts.size(), messageOf(batchException));
        }

        List<VectorRow> rows = new ArrayList<>(candidates.size());
        for (int index = 0; index < candidates.size(); index++) {
            KnowledgeDocumentChunk chunk = candidates.get(index);
            List<Double> embedding = embeddings != null && index < embeddings.size()
                    ? embeddings.get(index)
                    : null;
            if (embedding == null || embedding.isEmpty()) {
                try {
                    embedding = embeddingModelService.embedText(embeddingText(chunk.getChunkText(), chunk.getId()));
                } catch (Exception embeddingException) {
                    log.error("Failed to embed chunk id={} index={} for document {}: {}",
                            chunk.getId(), chunk.getChunkIndex(), chunk.getDocumentId(), messageOf(embeddingException));
                    continue;
                }
            }
            if (embedding == null || embedding.isEmpty()) {
                log.warn("Empty embedding for chunk id={} index={} of document {}; skipped",
                        chunk.getId(), chunk.getChunkIndex(), chunk.getDocumentId());
                continue;
            }
            rows.add(new VectorRow(chunk, buildVectorId(chunk.getDocumentId(), chunk.getChunkIndex()), embedding));
        }
        return rows;
    }

    /**
     * 只裁剪送入 embedding 模型的文本，不修改数据库里的原始 chunk 内容。
     * 头尾同时保留，避免把章节标题/故障现象或结尾的参数、注意事项全部截掉。
     */
    private String embeddingText(String text, Long chunkId) {
        if (text == null || text.length() <= EMBEDDING_TEXT_MAX_CHARS) {
            return text == null ? "" : text;
        }
        int headLength = 320;
        int tailLength = EMBEDDING_TEXT_MAX_CHARS - headLength - 1;
        log.debug("Truncating chunk text for embedding: chunkId={}, originalChars={}, embeddingChars={}",
                chunkId, text.length(), headLength + tailLength + 1);
        return text.substring(0, headLength) + "\n" + text.substring(text.length() - tailLength);
    }

    /**
     * 批量 upsert 到 Milvus；批量请求失败时逐条回退并记录失败 chunk，成功条目不回滚丢失。
     */
    List<VectorRow> upsertRows(KnowledgeDocument document, List<VectorRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        try {
            ensureCollection(rows.get(0).embedding().size());
            upsertRowsInMilvus(document, rows);
            return List.of();
        } catch (Exception bulkException) {
            log.warn("Bulk Milvus upsert failed for document {} ({} chunks): {}; falling back to per-row upsert",
                    document.getId(), rows.size(), messageOf(bulkException));
            List<VectorRow> failedRows = new ArrayList<>();
            for (VectorRow row : rows) {
                try {
                    upsertRowsInMilvus(document, List.of(row));
                } catch (Exception rowException) {
                    log.error("Failed to upsert chunk id={} index={} for document {}: {}",
                            row.chunk().getId(), row.chunk().getChunkIndex(), document.getId(), messageOf(rowException));
                    failedRows.add(row);
                }
            }
            return failedRows;
        }
    }

    protected void upsertRowsInMilvus(KnowledgeDocument document, List<VectorRow> rows) {
        var upsertBuilder = UpsertReq.builder()
                .collectionName(milvusProperties.resolvedCollection())
                .data(rows.stream()
                        .map(row -> toMilvusEntity(document, row))
                        .toList());
        if (milvusProperties.shouldUseDatabase()) {
            upsertBuilder.databaseName(milvusProperties.resolvedDatabase());
        }
        client().upsert(upsertBuilder.build());
    }

    private String messageOf(Exception exception) {
        return exception == null || exception.getMessage() == null
                ? (exception == null ? "unknown" : exception.getClass().getSimpleName())
                : exception.getMessage();
    }

    @Override
    public List<VectorSearchResult> search(List<Double> queryVector, Long deviceId, Integer topK) {
        return search(queryVector, VectorSearchFilter.device(deviceId), topK);
    }

    @Override
    public List<VectorSearchResult> search(List<Double> queryVector, VectorSearchFilter filter, Integer topK) {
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
                .outputFields(List.of(
                        FIELD_DOCUMENT_ID,
                        FIELD_CHUNK_ID,
                        FIELD_CHUNK_TEXT,
                        FIELD_CHUNK_INDEX,
                        FIELD_FILE_NAME,
                        FIELD_FILE_TYPE,
                        FIELD_SOURCE_TYPE,
                        FIELD_PAGE_NUMBER,
                        FIELD_SECTION_TITLE,
                        FIELD_TEXT_START_OFFSET,
                        FIELD_TEXT_END_OFFSET,
                        FIELD_BBOX,
                        FIELD_SOURCE_URL,
                        FIELD_VIEWER_URL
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
                .map(this::toVectorSearchResult)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public List<VectorSearchResult> searchByText(String queryText, Long deviceId, Integer topK) {
        return searchByText(queryText, VectorSearchFilter.device(deviceId), topK);
    }

    @Override
    public List<VectorSearchResult> searchByText(String queryText, VectorSearchFilter filter, Integer topK) {
        if (queryText == null || queryText.isBlank()) {
            return List.of();
        }
        List<KnowledgeDocument> documents = documentMapper.selectList(new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getReviewStatus, ReviewStatus.APPROVED)
                .and(filter != null && filter.deviceId() != null,
                        wrapper -> wrapper.eq(KnowledgeDocument::getDeviceId, filter.deviceId())
                                .or()
                                .isNull(KnowledgeDocument::getDeviceId))
                .in(filter != null && !filter.effectiveDocumentIds().isEmpty(), KnowledgeDocument::getId, filter == null ? List.of() : filter.effectiveDocumentIds())
                .in(filter != null && !filter.effectiveFileTypes().isEmpty(), KnowledgeDocument::getFileType, filter == null ? List.of() : filter.effectiveFileTypes()));
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }
        Set<Long> documentIds = documents.stream().map(KnowledgeDocument::getId).collect(Collectors.toSet());
        if (documentIds.isEmpty()) {
            return List.of();
        }

        int limit = topK == null || topK <= 0 ? 5 : topK;
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                        .in(KnowledgeDocumentChunk::getDocumentId, documentIds)
                        .eq(filter != null && hasText(filter.sourceType()), KnowledgeDocumentChunk::getSourceType, filter == null ? null : filter.sourceType()));
        Map<Long, KnowledgeDocument> documentsById = documents.stream()
                .collect(Collectors.toMap(KnowledgeDocument::getId, document -> document, (left, right) -> left));
        return chunks
                .stream()
                .map(chunk -> {
                    KnowledgeDocument document = documentsById.get(chunk.getDocumentId());
                    return new VectorSearchResult(
                            chunk.getDocumentId(),
                            chunk.getId(),
                            score(queryText, chunk.getChunkText()),
                            chunk.getChunkText(),
                            chunkMetadata(document, chunk)
                    );
                })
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
                    .filter(textDeleteFilter(documentId));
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

    public CollectionStatus checkCollection() {
        try {
            boolean exists = hasCollection();
            if (exists) {
                validateCollectionSchema(null);
                Long entityCount = collectionEntityCount();
                if (entityCount != null && entityCount == 0L) {
                    log.warn("Milvus text collection {} is structurally valid but empty; approved knowledge documents need reindexing",
                            milvusProperties.resolvedCollection());
                }
            }
            return CollectionStatus.up(
                    milvusProperties.endpointDescription(),
                    milvusProperties.resolvedDatabase(),
                    milvusProperties.resolvedCollection(),
                    exists
            );
        } catch (RuntimeException exception) {
            return CollectionStatus.down(
                    milvusProperties.endpointDescription(),
                    milvusProperties.resolvedDatabase(),
                    milvusProperties.resolvedCollection(),
                    exception.getClass().getSimpleName() + ": " + exception.getMessage()
            );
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

    protected void ensureCollection(int vectorDimension) {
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
            // 仅检查“集合存在”会把错误的历史集合误认为可用，直到检索阶段才静默降级。
            // 在第一次读写前校验完整业务 schema，保留旧集合数据并给出可执行的修复错误。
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
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_CHUNK_INDEX)
                .dataType(DataType.Int64)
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
                .fieldName(FIELD_PAGE_NUMBER)
                .dataType(DataType.Int64)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_SECTION_TITLE)
                .dataType(DataType.VarChar)
                .maxLength(SECTION_TITLE_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_TEXT_START_OFFSET)
                .dataType(DataType.Int64)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_TEXT_END_OFFSET)
                .dataType(DataType.Int64)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_BBOX)
                .dataType(DataType.VarChar)
                .maxLength(BBOX_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_SOURCE_URL)
                .dataType(DataType.VarChar)
                .maxLength(URL_MAX_LENGTH)
                .build());
        schema.addField(AddFieldReq.builder()
                .fieldName(FIELD_VIEWER_URL)
                .dataType(DataType.VarChar)
                .maxLength(URL_MAX_LENGTH)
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

    private void validateCollectionSchema(Integer expectedDimension) {
        var builder = DescribeCollectionReq.builder()
                .collectionName(milvusProperties.resolvedCollection());
        if (milvusProperties.shouldUseDatabase()) {
            builder.databaseName(milvusProperties.resolvedDatabase());
        }
        var description = client().describeCollection(builder.build());
        var schema = description == null ? null : description.getCollectionSchema();
        if (schema == null) {
            throw new BusinessException("Milvus text collection schema is unavailable: "
                    + milvusProperties.resolvedCollection());
        }

        var idField = requireField(schema, FIELD_ID, DataType.VarChar);
        if (!Boolean.TRUE.equals(idField.getIsPrimaryKey())) {
            throw new BusinessException("Milvus text collection field id is not the primary key: "
                    + milvusProperties.resolvedCollection());
        }
        var embeddingField = requireField(schema, FIELD_EMBEDDING, DataType.FloatVector);
        if (expectedDimension != null && !Objects.equals(expectedDimension, embeddingField.getDimension())) {
            throw new BusinessException("Milvus text collection dimension mismatch: expected "
                    + expectedDimension + ", actual " + embeddingField.getDimension());
        }

        requireField(schema, FIELD_DOCUMENT_ID, DataType.Int64);
        requireField(schema, FIELD_CHUNK_ID, DataType.Int64);
        requireField(schema, FIELD_DEVICE_ID, DataType.Int64);
        requireField(schema, FIELD_CHUNK_TEXT, DataType.VarChar);
        requireField(schema, FIELD_CHUNK_INDEX, DataType.Int64);
        requireField(schema, FIELD_FILE_NAME, DataType.VarChar);
        requireField(schema, FIELD_FILE_TYPE, DataType.VarChar);
        requireField(schema, FIELD_SOURCE_TYPE, DataType.VarChar);
        requireField(schema, FIELD_PAGE_NUMBER, DataType.Int64);
        requireField(schema, FIELD_SECTION_TITLE, DataType.VarChar);
        requireField(schema, FIELD_TEXT_START_OFFSET, DataType.Int64);
        requireField(schema, FIELD_TEXT_END_OFFSET, DataType.Int64);
        requireField(schema, FIELD_BBOX, DataType.VarChar);
        requireField(schema, FIELD_SOURCE_URL, DataType.VarChar);
        requireField(schema, FIELD_VIEWER_URL, DataType.VarChar);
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
            throw new BusinessException("Milvus text collection field mismatch: "
                    + fieldName + " expected " + expectedType.name() + ", actual " + actualType);
        }
        return field;
    }

    private Long collectionEntityCount() {
        try {
            var builder = GetCollectionStatsReq.builder()
                    .collectionName(milvusProperties.resolvedCollection());
            if (milvusProperties.shouldUseDatabase()) {
                builder.databaseName(milvusProperties.resolvedDatabase());
            }
            var stats = client().getCollectionStats(builder.build());
            return stats == null ? null : stats.getNumOfEntities();
        } catch (RuntimeException exception) {
            log.debug("Milvus text collection stats skipped: {}", messageOf(exception));
            return null;
        }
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
        entity.addProperty(FIELD_CHUNK_INDEX, row.chunk().getChunkIndex() == null ? 0L : row.chunk().getChunkIndex().longValue());
        entity.addProperty(FIELD_FILE_NAME, truncate(document.getFileName(), FILE_NAME_MAX_LENGTH));
        entity.addProperty(FIELD_FILE_TYPE, truncate(document.getFileType(), FILE_TYPE_MAX_LENGTH));
        entity.addProperty(FIELD_SOURCE_TYPE, truncate(row.chunk().getSourceType(), SOURCE_TYPE_MAX_LENGTH));
        entity.addProperty(FIELD_PAGE_NUMBER, row.chunk().getPageNumber() == null ? 0L : row.chunk().getPageNumber().longValue());
        entity.addProperty(FIELD_SECTION_TITLE, truncate(row.chunk().getSectionTitle(), SECTION_TITLE_MAX_LENGTH));
        entity.addProperty(FIELD_TEXT_START_OFFSET, row.chunk().getTextStartOffset() == null ? 0L : row.chunk().getTextStartOffset());
        entity.addProperty(FIELD_TEXT_END_OFFSET, row.chunk().getTextEndOffset() == null ? 0L : row.chunk().getTextEndOffset());
        entity.addProperty(FIELD_BBOX, truncate(row.chunk().getBboxJson(), BBOX_MAX_LENGTH));
        entity.addProperty(FIELD_SOURCE_URL, truncate(firstNonBlank(row.chunk().getSourceUrl(), document.getFileUrl()), URL_MAX_LENGTH));
        entity.addProperty(FIELD_VIEWER_URL, truncate(viewerUrl(row.chunk()), URL_MAX_LENGTH));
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
                text,
                resultMetadata(entity)
        );
    }

    private Map<String, Object> chunkMetadata(KnowledgeDocument document, KnowledgeDocumentChunk chunk) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        if (chunk == null) {
            return metadata;
        }
        putIfNotNull(metadata, "documentId", chunk.getDocumentId());
        putIfNotNull(metadata, "chunkId", chunk.getId());
        putIfNotNull(metadata, "chunkIndex", chunk.getChunkIndex());
        putIfNotNull(metadata, "fileName", document == null ? null : document.getFileName());
        putIfNotNull(metadata, "fileType", document == null ? null : document.getFileType());
        putIfNotNull(metadata, "sourceType", chunk.getSourceType());
        putIfNotNull(metadata, "pageNumber", chunk.getPageNumber());
        putIfNotNull(metadata, "sectionTitle", chunk.getSectionTitle());
        putIfNotNull(metadata, "textStartOffset", chunk.getTextStartOffset());
        putIfNotNull(metadata, "textEndOffset", chunk.getTextEndOffset());
        putIfNotNull(metadata, "bbox", chunk.getBboxJson());
        putIfNotNull(metadata, "sourceUrl", firstNonBlank(chunk.getSourceUrl(), document == null ? null : document.getFileUrl()));
        putIfNotNull(metadata, "viewerUrl", viewerUrl(chunk));
        return metadata;
    }

    private Map<String, Object> resultMetadata(Map<String, Object> entity) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        putIfNotNull(metadata, "documentId", asLong(entity.get(FIELD_DOCUMENT_ID)));
        putIfNotNull(metadata, "chunkId", asLong(entity.get(FIELD_CHUNK_ID)));
        putIfNotNull(metadata, "chunkIndex", asLong(entity.get(FIELD_CHUNK_INDEX)));
        putIfNotBlank(metadata, "fileName", asString(entity.get(FIELD_FILE_NAME)));
        putIfNotBlank(metadata, "fileType", asString(entity.get(FIELD_FILE_TYPE)));
        putIfNotBlank(metadata, "sourceType", asString(entity.get(FIELD_SOURCE_TYPE)));
        putIfNotNull(metadata, "pageNumber", zeroToNull(asLong(entity.get(FIELD_PAGE_NUMBER))));
        putIfNotBlank(metadata, "sectionTitle", asString(entity.get(FIELD_SECTION_TITLE)));
        putIfNotNull(metadata, "textStartOffset", asLong(entity.get(FIELD_TEXT_START_OFFSET)));
        putIfNotNull(metadata, "textEndOffset", asLong(entity.get(FIELD_TEXT_END_OFFSET)));
        putIfNotBlank(metadata, "bbox", asString(entity.get(FIELD_BBOX)));
        putIfNotBlank(metadata, "sourceUrl", asString(entity.get(FIELD_SOURCE_URL)));
        putIfNotBlank(metadata, "viewerUrl", asString(entity.get(FIELD_VIEWER_URL)));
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
        }
        if (sharesCollectionWithImages()) {
            conditions.add(FIELD_SOURCE_TYPE + " != \"" + IMAGE_DESCRIPTION_SOURCE_TYPE + "\"");
        }
        return String.join(" && ", conditions);
    }

    private String textDeleteFilter(Long documentId) {
        String filter = FIELD_DOCUMENT_ID + " == " + documentId;
        if (sharesCollectionWithImages()) {
            filter += " && " + FIELD_SOURCE_TYPE + " != \"" + IMAGE_DESCRIPTION_SOURCE_TYPE + "\"";
        }
        return filter;
    }

    private boolean sharesCollectionWithImages() {
        return milvusProperties.resolvedCollection().equals(milvusProperties.resolvedImageCollection());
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

    private String viewerUrl(KnowledgeDocumentChunk chunk) {
        if (chunk == null) {
            return null;
        }
        if (hasText(chunk.getSourceLocation())) {
            return chunk.getSourceLocation();
        }
        String sourceUrl = chunk.getSourceUrl();
        if (!hasText(sourceUrl)) {
            return chunk.getAnchor();
        }
        if (!hasText(chunk.getAnchor())) {
            return sourceUrl;
        }
        return sourceUrl + "#" + chunk.getAnchor();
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

    @PreDestroy
    public void close() {
        MilvusClientV2 currentClient = client;
        if (currentClient != null) {
            currentClient.close();
        }
    }

    record VectorRow(KnowledgeDocumentChunk chunk, String vectorId, List<Double> embedding) {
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
