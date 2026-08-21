package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.dto.RagSourceLocation;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.ai.rerank.RerankCandidate;
import com.it.g.aifix.service.ai.rerank.RerankResult;
import com.it.g.aifix.service.ai.rerank.RerankService;
import com.it.g.aifix.service.ai.rerank.LocalHttpRerankService;
import com.it.g.aifix.service.ai.rerank.LocalLexicalRerankService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.ImageVectorSearchResult;
import com.it.g.aifix.service.vector.ImageVectorStoreService;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import com.it.g.aifix.service.vector.VectorSearchResult;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class HybridRetrievalService {
    private static final Logger log = LoggerFactory.getLogger(HybridRetrievalService.class);

    private static final int DEFAULT_TEXT_TOP_K = 5;
    private static final int DEFAULT_IMAGE_TOP_K = 3;
    private static final int MAX_TOP_K = 20;
    /** 每种召回源（vector/keyword/exact）至少召回 max(20, topK*4) 个候选。 */
    private static final int MIN_RECALL_CANDIDATES = 20;
    private static final int MAX_RERANK_CANDIDATES = 60;
    /** 同页多张表的描述合并后的合成文本证据最大长度（两张约 4KB 的表都能容纳）。 */
    private static final int MAX_SYNTHESIZED_CONTENT_CHARS = 9000;
    /** 纯图片页判断阈值：页面正文 chunk 达到该长度即视为有真实文本，跳过图片描述合成。 */
    private static final int PURE_IMAGE_PAGE_MIN_TEXT_CHARS = 40;
    private static final double HOSTED_MIN_RELEVANCE_SCORE = 0.35;
    private static final double LOCAL_MIN_RELEVANCE_SCORE = 0.08;
    /** 本地 bge-reranker 的 logits 阈值：正分即相关（相关分 0.99+，不相关 -7~-9）。 */
    private static final double LOCAL_LOGITS_MIN_RELEVANCE_SCORE = 0.0D;
    /** 文搜图（CLIP 文本塔）图片证据的融合权重：只作补充召回，避免低分图片挤占正文证据。 */
    private static final double VISUAL_TEXT_EVIDENCE_WEIGHT = 0.35;
    private static final int RRF_K = 60;
    private static final double EXACT_SIGNAL_BOOST = 1.3;
    private static final double PHRASE_FINAL_WEIGHT = 0.3D;
    private static final double TRUST_FINAL_WEIGHT = 0.2D;
    private static final Pattern TECHNICAL_CONSTRAINT_PATTERN = Pattern.compile(
            "(?i)(?=[A-Z0-9_./:#\\-+\\u00d7\\u00b7]*[A-Z])(?=[A-Z0-9_./:#\\-+\\u00d7\\u00b7]*\\d)[A-Z0-9_./:#\\-+\\u00d7\\u00b7]{2,}"
    );

    private final EmbeddingModelService embeddingModelService;
    private final VectorStoreService vectorStoreService;
    private final ImageVectorStoreService imageVectorStoreService;
    private final RerankService rerankService;
    private final KeywordSearchService keywordSearchService;
    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;
    private final KnowledgeDocumentImageMapper imageMapper;
    private final ObjectMapper objectMapper;
    private final RagSourceLocationFactory sourceLocationFactory;
    private KnowledgeGraphService knowledgeGraphService;
    private VisualImageSearchService visualImageSearchService;
    /** 远程/自定义 rerank 不可用时的内置确定性降级。 */
    private final LocalLexicalRerankService localLexicalFallback = new LocalLexicalRerankService(null);

    public HybridRetrievalService(
            EmbeddingModelService embeddingModelService,
            VectorStoreService vectorStoreService,
            ImageVectorStoreService imageVectorStoreService,
            RerankService rerankService,
            KeywordSearchService keywordSearchService,
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper,
            ObjectMapper objectMapper,
            RagSourceLocationFactory sourceLocationFactory
    ) {
        this.embeddingModelService = embeddingModelService;
        this.vectorStoreService = vectorStoreService;
        this.imageVectorStoreService = imageVectorStoreService;
        this.rerankService = rerankService;
        this.keywordSearchService = keywordSearchService;
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.imageMapper = imageMapper;
        this.objectMapper = objectMapper;
        this.sourceLocationFactory = sourceLocationFactory;
    }

    @Autowired(required = false)
    void setKnowledgeGraphService(KnowledgeGraphService knowledgeGraphService) {
        this.knowledgeGraphService = knowledgeGraphService;
    }

    @Autowired(required = false)
    void setVisualImageSearchService(VisualImageSearchService visualImageSearchService) {
        this.visualImageSearchService = visualImageSearchService;
    }

    /** chat 问句含图片意图时，是否用 CLIP 文本塔搜视觉集合补充图片证据（默认开启，本地塔无额外费用）。 */
    @org.springframework.beans.factory.annotation.Value("${aifix.rag.visual-text-search-enabled:true}")
    private boolean visualTextSearchEnabled = true;

    public HybridRetrievalResponse retrieve(String queryText, Long deviceId, Integer textTopK, Integer imageTopK) {
        return retrieve(queryText, VectorSearchFilter.device(deviceId), textTopK, imageTopK);
    }

    /**
     * Retrieves with device context included in the recall query while applying
     * technical constraints only to the user's actual question.
     */
    public HybridRetrievalResponse retrieve(
            String queryText,
            String constraintQuery,
            Long deviceId,
            Integer textTopK,
            Integer imageTopK
    ) {
        return retrieve(
                queryText,
                VectorSearchFilter.device(deviceId),
                textTopK,
                imageTopK,
                RetrievalSearchOptions.hybrid(),
                constraintQuery
        );
    }

    public HybridRetrievalResponse retrieve(
            String queryText,
            VectorSearchFilter filter,
            Integer textTopK,
            Integer imageTopK
    ) {
        return retrieve(queryText, filter, textTopK, imageTopK, RetrievalSearchOptions.hybrid());
    }

    public HybridRetrievalResponse retrieve(
            String queryText,
            VectorSearchFilter filter,
            Integer textTopK,
            Integer imageTopK,
            RetrievalSearchOptions options
    ) {
        return retrieve(queryText, filter, textTopK, imageTopK, options, queryText);
    }

    public HybridRetrievalResponse retrieve(
            String queryText,
            VectorSearchFilter filter,
            Integer textTopK,
            Integer imageTopK,
            RetrievalSearchOptions options,
            String constraintQuery
    ) {
        String query = queryText == null ? "" : queryText.strip();
        if (query.isBlank()) {
            return empty(query);
        }
        // 检索/重排用归一化 query：同义词扩展（涨紧器↔张紧器）+ 去除图片意图词。
        // bge-reranker 对 query 中的每个字都敏感，"涨紧器图片"会比"涨紧器"打分崩塌数分，
        // 错别字（张紧器 vs 正文涨紧器）同样直接判负；归一化后真证据才能得到正分。
        String normalizedQuery = normalizeQueryForRetrieval(query);
        String technicalConstraintQuery = normalizeQueryForRetrieval(constraintQuery == null ? query : constraintQuery.strip());
        RetrievalSearchOptions recallOptions = options == null || !options.hasAnyRecall()
                ? RetrievalSearchOptions.hybrid()
                : options;

        int textLimit = normalizeLimit(textTopK, DEFAULT_TEXT_TOP_K);
        int imageLimit = normalizeLimit(imageTopK, DEFAULT_IMAGE_TOP_K);
        int textRecall = recallLimit(textLimit);
        int imageRecall = recallLimit(imageLimit);
        List<VectorSearchResult> textResults = List.of();
        List<ImageVectorSearchResult> imageResults = List.of();

        if (recallOptions.vector()) {
            try {
                List<Double> queryVector = embeddingModelService.embedText(query);
                textResults = safeTextVectorSearch(queryVector, filter, textRecall);
                imageResults = safeImageVectorSearch(queryVector, filter, imageRecall);
            } catch (Exception exception) {
                textResults = safeTextFallbackSearch(query, filter, textRecall);
            }

            if (textResults.isEmpty()) {
                textResults = safeTextFallbackSearch(query, filter, textRecall);
            }
        }

        List<RagEvidence> textEvidences = new ArrayList<>();
        List<RagEvidence> imageEvidences = new ArrayList<>();

        for (VectorSearchResult result : textResults) {
            RagEvidence textEvidence = toTextEvidence(result, Map.of("source", "text_vector"));
            if (textEvidence != null) {
                textEvidences.add(textEvidence);
                imageEvidences.addAll(findImagesByChunk(result.chunkId(), result.score()));
            }
        }

        for (ImageVectorSearchResult result : imageResults) {
            RagEvidence imageEvidence = toImageEvidence(result, Map.of("source", "image_vector"));
            if (imageEvidence != null) {
                imageEvidences.add(imageEvidence);
            }
            RagEvidence relatedText = findTextByImage(result);
            if (relatedText != null) {
                textEvidences.add(relatedText);
            }
        }

        // 图文塔：问句含图片意图时用 CLIP 文本塔搜视觉集合，补充描述向量未覆盖的图片证据。
        imageEvidences.addAll(visualTextImageEvidences(
                technicalConstraintQuery, filter, imageLimit, imageEvidences));

        List<RagEvidence> keywordTextEvidences = recallOptions.keyword()
                ? safeKeywordTextSearch(query, filter, textRecall)
                : List.of();
        List<RagEvidence> graphTextEvidences = recallOptions.keyword()
                ? safeKnowledgeGraphSearch(query, filter, textRecall)
                : List.of();
        if (!graphTextEvidences.isEmpty()) {
            List<RagEvidence> combined = new ArrayList<>(keywordTextEvidences);
            combined.addAll(graphTextEvidences);
            keywordTextEvidences = combined;
        }
        // 纯图片页（扫描表格/电路图）：关键词/精确/图文塔显式命中的图片描述，
        // 合成为该页文本证据，使“13度阻值”这类查询能直接命中并进入提示词文本证据。
        List<RagEvidence> keywordImageEvidences = recallOptions.keyword()
                ? safeKeywordImageSearch(query, filter, imageRecall)
                : List.of();
        List<RagEvidence> exactTextEvidences = recallOptions.exact()
                ? safeExactTextSearch(query, filter, textRecall)
                : List.of();
        List<RagEvidence> exactImageEvidences = recallOptions.exact()
                ? safeExactImageSearch(query, filter, imageRecall)
                : List.of();
        List<RagEvidence> allImageCandidates = new ArrayList<>(imageEvidences);
        allImageCandidates.addAll(keywordImageEvidences);
        allImageCandidates.addAll(exactImageEvidences);
        List<RagEvidence> synthesizedImageTexts = imageDescriptionTextEvidences(
                allImageCandidates, technicalConstraintQuery, filter);
        textEvidences.addAll(synthesizedImageTexts);
        // 图片描述合成文本同时并入关键词列表：它们源自显式关键词命中，
        // 双路 RRF 提升其融合名次，避免被 textRecall 裁剪在融合阶段。
        if (!synthesizedImageTexts.isEmpty()) {
            List<RagEvidence> combined = new ArrayList<>(keywordTextEvidences);
            combined.addAll(synthesizedImageTexts);
            keywordTextEvidences = combined;
        }

        boolean exactSignal = keywordSearchService.hasExactMatchSignal(query);
        // 短语加权与重排只使用用户问题本身（technicalConstraintQuery），
        // 设备型号/名称等检索上下文不得稀释“动作+对象”信号。
        List<RagEvidence> fusedTextEvidences = uniqueBySemantic(fuseEvidence(
                textEvidences,
                keywordTextEvidences,
                exactTextEvidences,
                exactSignal,
                technicalConstraintQuery,
                textRecall
        ));
        List<RagEvidence> fusedImageEvidences = uniqueBySemantic(fuseEvidence(
                imageEvidences,
                keywordImageEvidences,
                exactImageEvidences,
                exactSignal,
                technicalConstraintQuery,
                imageRecall
        ));
        fusedTextEvidences = completeEvidences(fusedTextEvidences);
        fusedImageEvidences = completeEvidences(fusedImageEvidences);
        fusedTextEvidences = filterTextByTechnicalConstraints(technicalConstraintQuery, fusedTextEvidences);
        fusedImageEvidences = filterImagesByTechnicalConstraints(technicalConstraintQuery, fusedImageEvidences, fusedTextEvidences);
        fusedImageEvidences = alignImagesToTextEvidence(query, fusedTextEvidences, fusedImageEvidences);

        List<RagEvidence> merged = rerank(
                technicalConstraintQuery,
                mergeAndSort(fusedTextEvidences, fusedImageEvidences),
                Math.min(MAX_RERANK_CANDIDATES, textLimit + imageLimit)
        );
        merged = completeEvidences(merged);
        merged = demoteSupplementalSources(merged);
        merged = applyFinalDeterministicOrder(technicalConstraintQuery, merged);
        merged = filterMergedByTechnicalConstraints(technicalConstraintQuery, merged, fusedTextEvidences);
        double confidence = extractConfidence(merged);
        boolean hasGenuineRerank = hasGenuineRerankScore(merged);
        boolean lexicalRerankUsed = merged.stream()
                .anyMatch(evidence -> evidence.metadata() != null
                        && "lexical".equals(evidence.metadata().get("rerankMode")));
        // 本地 bge-reranker 输出 logits（实测相关分 0.99~4.46，不相关 -7~-9），阈值取 0：正分即视为相关；
        // 词法重排分数区间 0-1 用 0.08；hosted 云端 sigmoid 尺度用 0.35。三者语义不同，不可混用。
        double minRelevanceScore = rerankService instanceof LocalLexicalRerankService || lexicalRerankUsed
                ? LOCAL_MIN_RELEVANCE_SCORE
                : rerankService instanceof LocalHttpRerankService
                ? LOCAL_LOGITS_MIN_RELEVANCE_SCORE
                : HOSTED_MIN_RELEVANCE_SCORE;
        if (hasGenuineRerank && confidence < minRelevanceScore && !hasDeterministicRecallEvidence(merged)) {
            log.info("Retrieval confidence {} below threshold {}, returning empty evidences", confidence, minRelevanceScore);
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of(), confidence);
        }
        if (!supportsTechnicalConstraints(technicalConstraintQuery, merged)) {
            log.info("Retrieval evidences do not support technical constraints in query, returning empty evidences");
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of(), confidence);
        }
        return new HybridRetrievalResponse(
                query,
                fusedTextEvidences,
                fusedImageEvidences,
                merged,
                confidence
        );
    }

    private List<VectorSearchResult> safeTextVectorSearch(List<Double> queryVector, VectorSearchFilter filter, int topK) {
        try {
            List<VectorSearchResult> results = vectorStoreService.search(queryVector, filter, topK);
            return results == null ? List.of() : results;
        } catch (Exception exception) {
            log.warn("文本向量检索失败，已降级返回空结果: {}", exception.getMessage());
            return List.of();
        }
    }

    private List<ImageVectorSearchResult> safeImageVectorSearch(List<Double> queryVector, VectorSearchFilter filter, int topK) {
        try {
            List<ImageVectorSearchResult> results = imageVectorStoreService.searchByTextEmbedding(queryVector, filter, topK);
            return results == null ? List.of() : results;
        } catch (Exception exception) {
            log.warn("图片向量检索失败，已降级返回空结果: {}", exception.getMessage());
            return List.of();
        }
    }

    private List<VectorSearchResult> safeTextFallbackSearch(String query, VectorSearchFilter filter, int topK) {
        try {
            List<VectorSearchResult> results = vectorStoreService.searchByText(query, filter, topK);
            return results == null ? List.of() : results;
        } catch (Exception exception) {
            log.warn("文本 fallback 检索失败，已降级返回空结果: {}", exception.getMessage());
            return List.of();
        }
    }

    private List<RagEvidence> safeKeywordTextSearch(String query, VectorSearchFilter filter, int topK) {
        try {
            List<RagEvidence> results = keywordSearchService.searchTextChunks(query, filter, topK);
            return results == null ? List.of() : results;
        } catch (Exception exception) {
            log.warn("关键词文本检索失败，已降级返回空结果: {}", exception.getMessage());
            return List.of();
        }
    }

    private List<RagEvidence> safeKeywordImageSearch(String query, VectorSearchFilter filter, int topK) {
        try {
            List<RagEvidence> results = keywordSearchService.searchImageDescriptions(query, filter, topK);
            return results == null ? List.of() : results;
        } catch (Exception exception) {
            log.warn("关键词图片检索失败，已降级返回空结果: {}", exception.getMessage());
            return List.of();
        }
    }

    private List<RagEvidence> safeKnowledgeGraphSearch(String query, VectorSearchFilter filter, int topK) {
        if (knowledgeGraphService == null) return List.of();
        try {
            List<RagEvidence> results = knowledgeGraphService.searchEvidence(query, filter == null ? null : filter.deviceId(), topK);
            return results == null ? List.of() : results;
        } catch (Exception exception) {
            log.warn("知识图谱检索失败，已降级返回空结果: {}", exception.getMessage());
            return List.of();
        }
    }

    private List<RagEvidence> safeExactTextSearch(String query, VectorSearchFilter filter, int topK) {
        try {
            List<RagEvidence> results = keywordSearchService.searchExactTextChunks(query, filter, topK);
            return results == null ? List.of() : results;
        } catch (Exception exception) {
            log.warn("精确文本检索失败，已降级返回空结果: {}", exception.getMessage());
            return List.of();
        }
    }

    private List<RagEvidence> safeExactImageSearch(String query, VectorSearchFilter filter, int topK) {
        try {
            List<RagEvidence> results = keywordSearchService.searchExactImageDescriptions(query, filter, topK);
            return results == null ? List.of() : results;
        } catch (Exception exception) {
            log.warn("精确图片检索失败，已降级返回空结果: {}", exception.getMessage());
            return List.of();
        }
    }

    private RagEvidence toTextEvidence(VectorSearchResult result, Map<String, Object> metadata) {
        if (result == null || result.documentId() == null || result.chunkId() == null) {
            return null;
        }
        KnowledgeDocument document = documentMapper.selectById(result.documentId());
        if (!isSearchableDocument(document)) {
            return null;
        }
        KnowledgeDocumentChunk chunk = chunkMapper.selectById(result.chunkId());
        if (chunk == null || chunk.getDocumentId() == null || !Objects.equals(chunk.getDocumentId(), result.documentId())) {
            return null;
        }
        RagSourceLocation sourceLocation = sourceLocation(chunk == null ? sourceLocationFromMetadata(result.metadata()) : sourceLocationFactory.fromChunk(document, chunk));
        String content = firstNonBlank(result.text(), chunk == null ? null : chunk.getChunkText());
        if (content == null || content.isBlank()) {
            return null;
        }
        Map<String, Object> evidenceMetadata = withRetrievalMetadata(
                metadata,
                "retrievalScore", safeScore(result.score()),
                "locator", chunkLocator(chunk),
                "sourceLocation", sourceLocation,
                "sectionTitle", chunk == null ? null : chunk.getSectionTitle(),
                "sourceType", chunk == null ? null : chunk.getSourceType(),
                "parserName", chunk == null ? null : chunk.getParserName()
        );
        return new RagEvidence(
                RagEvidenceType.TEXT,
                result.documentId(),
                result.chunkId(),
                null,
                document == null ? null : document.getTitle(),
                content,
                null,
                chunk == null ? null : chunk.getPageNumber(),
                safeScore(result.score()),
                sourceLocation,
                evidenceMetadata
        );
    }

    private RagEvidence toImageEvidence(ImageVectorSearchResult result, Map<String, Object> metadata) {
        if (result == null || result.documentId() == null || result.imageId() == null) {
            return null;
        }
        KnowledgeDocument document = documentMapper.selectById(result.documentId());
        KnowledgeDocumentImage image = imageMapper.selectById(result.imageId());
        if (!isSearchableDocument(document) || !isActiveImage(image)) {
            return null;
        }
        if (image.getDocumentId() == null || !Objects.equals(image.getDocumentId(), result.documentId())) {
            return null;
        }
        RagSourceLocation sourceLocation = sourceLocation(image == null ? sourceLocationFromMetadata(result.metadata()) : sourceLocationFactory.fromImage(document, image));
        String content = displayImageContent(
                image == null ? null : image.getDescription(),
                result.description(),
                result.searchableText(),
                image == null ? null : image.getSearchableText()
        );
        Map<String, Object> evidenceMetadata = withRetrievalMetadata(
                metadata,
                "retrievalScore", safeScore(result.score()),
                "sourceLocation", sourceLocation,
                "imageType", firstNonBlank(result.imageType(), image == null ? null : image.getImageType()),
                "chapterTitle", image == null ? null : image.getChapterTitle(),
                "sectionTitle", image == null ? null : image.getSectionTitle()
        );
        return new RagEvidence(
                RagEvidenceType.IMAGE,
                result.documentId(),
                result.chunkId(),
                result.imageId(),
                document == null ? null : document.getTitle(),
                content == null ? "" : content,
                firstNonBlank(result.imageUrl(), image == null ? null : image.getImageUrl()),
                firstNonNull(result.pageNo(), image == null ? null : image.getPageNo()),
                safeScore(result.score()),
                sourceLocation,
                evidenceMetadata
        );
    }

    private List<RagEvidence> findImagesByChunk(Long chunkId, Double inheritedScore) {
        if (chunkId == null) {
            return List.of();
        }
        List<KnowledgeDocumentImage> images = imageMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentImage>()
                .eq(KnowledgeDocumentImage::getDeleted, 0)
                .and(wrapper -> wrapper.eq(KnowledgeDocumentImage::getChunkId, chunkId)
                        .or()
                        .like(KnowledgeDocumentImage::getRelatedChunkIdsJson, String.valueOf(chunkId)))
                .orderByAsc(KnowledgeDocumentImage::getPageNo)
                .orderByAsc(KnowledgeDocumentImage::getImageIndex)
                .last("LIMIT 5"));
        return images.stream()
                .map(image -> toImageEvidence(image, inheritedScore, Map.of("source", "text_related_image")))
                .filter(Objects::nonNull)
                .toList();
    }

    private RagEvidence findTextByImage(ImageVectorSearchResult result) {
        if (result == null) {
            return null;
        }
        Long chunkId = result.chunkId();
        if (chunkId == null) {
            KnowledgeDocumentImage image = imageMapper.selectById(result.imageId());
            chunkId = firstRelatedChunkId(image);
        }
        if (chunkId == null) {
            return null;
        }
        KnowledgeDocumentChunk chunk = chunkMapper.selectById(chunkId);
        if (chunk == null || chunk.getChunkText() == null || chunk.getChunkText().isBlank()) {
            return null;
        }
        return toTextEvidence(
                new VectorSearchResult(chunk.getDocumentId(), chunk.getId(), safeScore(result.score()) * 0.95D, chunk.getChunkText()),
                Map.of("source", "image_related_text", "imageId", result.imageId())
        );
    }

    private RagEvidence toImageEvidence(KnowledgeDocumentImage image, Double score, Map<String, Object> metadata) {
        if (image == null) {
            return null;
        }
        KnowledgeDocument document = documentMapper.selectById(image.getDocumentId());
        if (!isSearchableDocument(document) || !isActiveImage(image)) {
            return null;
        }
        RagSourceLocation sourceLocation = sourceLocationFactory.fromImage(document, image);
        String content = displayImageContent(image.getDescription(), image.getSearchableText());
        Map<String, Object> evidenceMetadata = withRetrievalMetadata(
                metadata,
                "retrievalScore", safeScore(score) * 0.9D,
                "sourceLocation", sourceLocation,
                "imageType", image.getImageType(),
                "chapterTitle", image.getChapterTitle(),
                "sectionTitle", image.getSectionTitle()
        );
        return new RagEvidence(
                RagEvidenceType.IMAGE,
                image.getDocumentId(),
                image.getChunkId(),
                image.getId(),
                document == null ? null : document.getTitle(),
                content == null ? "" : content,
                image.getImageUrl(),
                image.getPageNo(),
                safeScore(score) * 0.9D,
                sourceLocation,
                evidenceMetadata
        );
    }

    private Long firstRelatedChunkId(KnowledgeDocumentImage image) {
        if (image == null) {
            return null;
        }
        if (image.getChunkId() != null) {
            return image.getChunkId();
        }
        String json = image.getRelatedChunkIdsJson();
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            List<Long> chunkIds = objectMapper.readValue(json, new TypeReference<>() {
            });
            return chunkIds.isEmpty() ? null : chunkIds.get(0);
        } catch (Exception exception) {
            return null;
        }
    }

    /**
     * 图文塔文字搜图：仅当问句含图片意图且开关开启时触发，
     * 用 CLIP 文本塔搜视觉集合，结果以 0.8 权重并入图片候选（排在描述向量命中之后），
     * 失败静默降级为空，不阻断主检索。
     */
    private List<RagEvidence> visualTextImageEvidences(
            String query,
            VectorSearchFilter filter,
            int imageLimit,
            List<RagEvidence> existingImages
    ) {
        if (!visualTextSearchEnabled || visualImageSearchService == null || !hasImageIntent(query)) {
            return List.of();
        }
        try {
            int limit = Math.max(3, imageLimit);
            List<ImageVectorSearchResult> results = visualImageSearchService.searchByText(
                    query, filter.deviceId(), limit);
            if (results == null || results.isEmpty()) {
                return List.of();
            }
            Set<String> existingKeys = new LinkedHashSet<>();
            for (RagEvidence evidence : existingImages) {
                if (evidence != null) {
                    existingKeys.add(evidenceKey(evidence));
                }
            }
            List<RagEvidence> visuals = new ArrayList<>();
            for (ImageVectorSearchResult result : results) {
                RagEvidence evidence = toImageEvidence(result, Map.of("source", "visual_text"));
                if (evidence == null || existingKeys.contains(evidenceKey(evidence))) {
                    continue;
                }
                // 文搜图证据只作补充：权重压低，避免低质图片证据挤占正文证据的候选与重排名额。
                visuals.add(evidence.withScore(safeScore(evidence.score()) * VISUAL_TEXT_EVIDENCE_WEIGHT));
            }
            return visuals;
        } catch (Exception exception) {
            log.warn("图文塔文字搜图失败，已降级忽略: {}", exception.getMessage());
            return List.of();
        }
    }

    /**
     * 纯图片页内容合成：关键词/精确/图文塔显式命中的图片，其描述以 TEXT 证据形式并入文本召回，
     * 指向图片所在页的 chunk（页码锚点与引用天然可用），描述内容进入提示词文本证据。
     * 同一页只合成一条，避免多图描述堆叠。
     */
    private List<RagEvidence> imageDescriptionTextEvidences(
            List<RagEvidence> imageEvidences,
            String query,
            VectorSearchFilter filter
    ) {
        if (imageEvidences == null || imageEvidences.isEmpty()) {
            return List.of();
        }
        // 同一页可能含多张表（如 -10~60℃ 温度阻值表 + 60~120℃ 排气传感器阻值表），
        // 全部显式命中的描述合并为一条文本证据，避免只取第一张图丢掉答案数据。
        Map<String, List<RagEvidence>> pageImages = new LinkedHashMap<>();
        for (RagEvidence image : imageEvidences) {
            if (image == null || image.evidenceType() != RagEvidenceType.IMAGE || !hasExplicitTextSignal(image)) {
                continue;
            }
            if (nullToString(image.content()).isBlank() || image.pageNo() == null) {
                continue;
            }
            String pageKey = image.documentId() + ":" + image.pageNo();
            pageImages.computeIfAbsent(pageKey, ignored -> new ArrayList<>()).add(image);
        }
        Map<String, List<KnowledgeDocumentChunk>> pageChunkCache = new LinkedHashMap<>();
        List<RagEvidence> synthesized = new ArrayList<>();
        for (Map.Entry<String, List<RagEvidence>> entry : pageImages.entrySet()) {
            List<RagEvidence> images = entry.getValue();
            RagEvidence first = images.get(0);
            KnowledgeDocumentChunk pageChunk = pageChunkFor(first, pageChunkCache);
            if (pageChunk == null) {
                continue;
            }
            // 页面已有实质性正文时跳过合成：真实正文经向量/关键词通道即可命中，
            // 合成的“关键词：”锚点文本会仅凭词元提及（如示意图里提到“火花塞”）
            // 把无关整页抬到答案页之前，压制真实文本证据的引用顺序。
            if (pageHasSubstantialText(first.documentId(), first.pageNo(), pageChunkCache)) {
                continue;
            }
            StringBuilder content = new StringBuilder();
            double bestSignal = 0.0D;
            for (RagEvidence image : images) {
                if (content.length() > 0) {
                    content.append("\n\n");
                }
                content.append(anchorImageDescription(image, nullToString(image.content()), query));
                bestSignal = Math.max(bestSignal, safeScore(image.score()));
                if (content.length() > MAX_SYNTHESIZED_CONTENT_CHARS) {
                    break;
                }
            }
            Map<String, Object> metadata = new LinkedHashMap<>();
            if (first.metadata() != null) {
                metadata.putAll(first.metadata());
            }
            metadata.put("source", "image_description_text");
            metadata.put("originalImageId", first.imageId());
            metadata.put("keywordSignalScore", Math.min(1.0D, bestSignal));
            synthesized.add(new RagEvidence(
                    RagEvidenceType.TEXT,
                    first.documentId(),
                    pageChunk.getId(),
                    null,
                    first.title(),
                    content.toString(),
                    null,
                    firstNonNull(first.pageNo(), pageChunk.getPageNumber()),
                    bestSignal * 0.9D,
                    metadata
            ));
        }
        return synthesized;
    }

    /**
     * 在图片描述前追加一行“查询命中的关键词”锚点（如“关键词：传感器、阻值”），
     * 使词法重排对视觉风格描述的表格/电路图文本也能产生足够重叠。
     */
    private String anchorImageDescription(RagEvidence image, String content, String query) {
        String anchor = matchedKeywordAnchor(image, query);
        if (anchor.isBlank()) {
            return content;
        }
        return "关键词：" + anchor + "\n" + content;
    }

    /** 取图片证据中被当前问句命中的关键词（matchedKeywords 与问句词元求交）。 */
    private String matchedKeywordAnchor(RagEvidence image, String query) {
        if (image == null || image.metadata() == null) {
            return "";
        }
        Object raw = image.metadata().get("matchedKeywords");
        if (!(raw instanceof List<?> matchedList) || matchedList.isEmpty()) {
            return "";
        }
        String prompt = QueryPhraseUtil.normalizeQuestion(query);
        if (prompt.isBlank()) {
            return "";
        }
        List<String> hits = new ArrayList<>();
        for (Object item : matchedList) {
            if (item == null) {
                continue;
            }
            String keyword = String.valueOf(item);
            if (keyword.length() >= 2 && prompt.contains(keyword)) {
                hits.add(keyword);
            }
        }
        return String.join("、", hits);
    }

    private KnowledgeDocumentChunk pageChunkFor(RagEvidence image, Map<String, List<KnowledgeDocumentChunk>> cache) {
        if (image == null || image.documentId() == null || image.pageNo() == null) {
            return null;
        }
        List<KnowledgeDocumentChunk> chunks = pageChunksFor(image.documentId(), image.pageNo(), cache);
        return chunks.isEmpty() ? null : chunks.get(0);
    }

    private List<KnowledgeDocumentChunk> pageChunksFor(
            Long documentId,
            Integer pageNo,
            Map<String, List<KnowledgeDocumentChunk>> cache
    ) {
        String key = documentId + ":" + pageNo;
        List<KnowledgeDocumentChunk> cached = cache.get(key);
        if (cached != null || cache.containsKey(key)) {
            return cached;
        }
        List<KnowledgeDocumentChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeDocumentChunk>()
                .eq(KnowledgeDocumentChunk::getDocumentId, documentId)
                .eq(KnowledgeDocumentChunk::getPageNumber, pageNo)
                .orderByAsc(KnowledgeDocumentChunk::getChunkIndex));
        List<KnowledgeDocumentChunk> safe = chunks == null ? List.of() : chunks;
        cache.put(key, safe);
        return safe;
    }

    /** 页面正文是否足以支撑检索：任一 chunk 达到阈值即视为有真实文本，跳过图片描述合成。 */
    private boolean pageHasSubstantialText(
            Long documentId,
            Integer pageNo,
            Map<String, List<KnowledgeDocumentChunk>> cache
    ) {
        return pageChunksFor(documentId, pageNo, cache).stream()
                .anyMatch(chunk -> chunk != null && chunk.getChunkText() != null
                        && chunk.getChunkText().strip().length() >= PURE_IMAGE_PAGE_MIN_TEXT_CHARS);
    }

    private List<RagEvidence> mergeAndSort(List<RagEvidence> textEvidences, List<RagEvidence> imageEvidences) {
        List<RagEvidence> merged = new ArrayList<>();
        merged.addAll(textEvidences);
        merged.addAll(imageEvidences);
        return keepExplicitAndCap(uniqueBySemantic(unique(merged)), MAX_RERANK_CANDIDATES);
    }

    private List<RagEvidence> fuseEvidence(
            List<RagEvidence> vectorEvidences,
            List<RagEvidence> keywordEvidences,
            List<RagEvidence> exactEvidences,
            boolean exactSignal,
            String query,
            int limit
    ) {
        List<RagEvidence> safeVector = unique(vectorEvidences);
        List<RagEvidence> safeKeyword = unique(keywordEvidences);
        List<RagEvidence> safeExact = unique(exactEvidences);

        QueryPhraseUtil.Phrase phrase = QueryPhraseUtil.extractPhrase(query);
        safeVector = adjustRecallScores(safeVector, phrase);
        safeKeyword = adjustRecallScores(safeKeyword, phrase);
        safeExact = adjustRecallScores(safeExact, phrase);

        List<RagEvidence> sortedVector = sortDesc(safeVector);
        List<RagEvidence> sortedKeyword = sortDesc(safeKeyword);
        List<RagEvidence> sortedExact = sortDesc(safeExact);

        Map<String, Integer> vectorRanks = rankMap(sortedVector);
        Map<String, Integer> keywordRanks = rankMap(sortedKeyword);
        Map<String, Integer> exactRanks = rankMap(sortedExact);

        Map<String, RagEvidence> byId = new LinkedHashMap<>();
        for (RagEvidence e : safeVector) {
            byId.putIfAbsent(evidenceKey(e), e);
        }
        for (RagEvidence e : safeKeyword) {
            byId.putIfAbsent(evidenceKey(e), e);
        }
        for (RagEvidence e : safeExact) {
            byId.putIfAbsent(evidenceKey(e), e);
        }

        Map<String, Double> rrfScores = new LinkedHashMap<>();
        for (Map.Entry<String, RagEvidence> entry : byId.entrySet()) {
            String key = entry.getKey();
            RagEvidence evidence = entry.getValue();
            double rrfScore = 0.0D;
            if (vectorRanks.containsKey(key)) {
                rrfScore += 1.0D / (RRF_K + vectorRanks.get(key));
            }
            if (keywordRanks.containsKey(key)) {
                rrfScore += 1.0D / (RRF_K + keywordRanks.get(key));
            }
            if (exactRanks.containsKey(key)) {
                rrfScore += 1.0D / (RRF_K + exactRanks.get(key));
            }
            if (exactSignal && exactRanks.containsKey(key)) {
                rrfScore *= EXACT_SIGNAL_BOOST;
            }
            // 动作+对象短语与可信来源权重直接作用于融合分，避免重排前被过早裁剪。
            double boost = phraseBoost(evidence, phrase) + tocPenalty(evidence) + genericTitlePenalty(evidence, phrase);
            double trust = trustFactorOf(evidence);
            rrfScore = rrfScore * Math.max(0.05D, 1.0D + boost) * trust;
            rrfScores.put(key, rrfScore);
        }

        List<RagEvidence> sortedByRrf = byId.entrySet().stream()
                .map(entry -> {
                    String key = entry.getKey();
                    double rrfScore = rrfScores.getOrDefault(key, 0.0D);
                    RagEvidence evidence = entry.getValue().withScore(rrfScore);
                    return evidence.withMetadata(withRetrievalMetadata(
                            evidence.metadata(),
                            "retrievalScore", rrfScore,
                            "candidateId", key,
                            "fusionMethod", "RRF"
                    ));
                })
                .sorted(Comparator.comparing((RagEvidence evidence) -> safeScore(evidence.score())).reversed())
                .toList();
        // 显式关键词命中证据（keywordSignalScore）不受 recall 裁剪限制：
        // 它们是问句与内容的最强确定性信号，RRF 临界截断会把答案页直接拦在重排之外。
        List<RagEvidence> limited = new ArrayList<>();
        for (RagEvidence evidence : sortedByRrf) {
            if (hasKeywordSignal(evidence) || limited.size() < limit) {
                limited.add(evidence);
            }
        }
        return limited;
    }

    private boolean hasKeywordSignal(RagEvidence evidence) {
        return evidence != null && evidence.metadata() != null
                && evidence.metadata().get("keywordSignalScore") instanceof Number;
    }

    /**
     * 调整召回分：结合可信来源权重与动作+对象短语命中，改变各召回源内的名次，
     * 使手册/SOP/厂商资料与完整短语命中的证据在 RRF 融合前就占据更高位置。
     */
    private List<RagEvidence> adjustRecallScores(List<RagEvidence> evidences, QueryPhraseUtil.Phrase phrase) {
        if (evidences == null || evidences.isEmpty()) {
            return List.of();
        }
        return evidences.stream()
                .map(evidence -> decorateEvidenceTrust(evidence, phrase))
                .filter(Objects::nonNull)
                .toList();
    }

    private RagEvidence decorateEvidenceTrust(RagEvidence evidence, QueryPhraseUtil.Phrase phrase) {
        if (evidence == null) {
            return null;
        }
        String documentSourceType = documentSourceTypeOf(evidence.documentId());
        boolean feedback = isAiFeedbackSource(documentSourceType, evidence.title());
        boolean supplemental = feedback || isExperienceSource(documentSourceType);
        double trust = trustFactor(documentSourceType, evidence, feedback);
        double boost = phraseBoost(evidence, phrase) + tocPenalty(evidence) + genericTitlePenalty(evidence, phrase);
        double adjustedScore = safeScore(evidence.score()) * Math.max(0.05D, 1.0D + boost) * trust;
        return evidence.withScore(adjustedScore).withMetadata(withRetrievalMetadata(
                evidence.metadata(),
                "trustFactor", trust,
                "isAiFeedbackEvidence", feedback,
                "isSupplementalEvidence", supplemental
        ));
    }

    private String documentSourceTypeOf(Long documentId) {
        if (documentId == null) {
            return null;
        }
        KnowledgeDocument document = documentMapper.selectById(documentId);
        return document == null ? null : document.getSourceType();
    }

    private boolean isAiFeedbackSource(String documentSourceType, String title) {
        if (documentSourceType != null && "AI_FEEDBACK".equalsIgnoreCase(documentSourceType)) {
            return true;
        }
        return title != null && (title.startsWith("AI修正知识：") || title.startsWith("ai修正知识："));
    }

    /** 案例/用户经验类来源（CASE、USER_EXPERIENCE、EXPERIENCE）只能作为补充证据。 */
    private boolean isExperienceSource(String documentSourceType) {
        return documentSourceType != null
                && ("USER_EXPERIENCE".equalsIgnoreCase(documentSourceType)
                || "CASE".equalsIgnoreCase(documentSourceType)
                || "EXPERIENCE".equalsIgnoreCase(documentSourceType));
    }

    private double trustFactor(String documentSourceType, RagEvidence evidence, boolean feedback) {
        if (feedback) {
            String content = evidence == null ? "" : nullToString(evidence.content());
            if (QueryPhraseUtil.hasFeedbackFlowPhrase(content)) {
                return 0.35D;
            }
            return 0.55D;
        }
        if (isExperienceSource(documentSourceType)) {
            String content = evidence == null ? "" : nullToString(evidence.content());
            if (QueryPhraseUtil.hasFeedbackFlowPhrase(content)) {
                return 0.5D;
            }
            return 0.7D;
        }
        return 1.0D;
    }

    private double trustFactorOf(RagEvidence evidence) {
        if (evidence != null && evidence.metadata() != null) {
            Object trust = evidence.metadata().get("trustFactor");
            if (trust instanceof Number number) {
                return number.doubleValue();
            }
        }
        return 1.0D;
    }

    private boolean isSupplementalEvidence(RagEvidence evidence) {
        if (evidence == null) {
            return false;
        }
        if (evidence.metadata() != null && Boolean.TRUE.equals(evidence.metadata().get("isSupplementalEvidence"))) {
            return true;
        }
        String title = nullToString(evidence.title());
        return title.startsWith("AI修正知识：") || title.startsWith("ai修正知识：");
    }

    /**
     * 检索隔离：存在匹配的已审核手册等主来源时，AI_FEEDBACK / CASE / 用户经验只能作为补充证据，
     * 直接从最终证据集中剔除，避免其单独支撑具体参数、操作结论或把无关案例排到手册之前。
     */
    private List<RagEvidence> demoteSupplementalSources(List<RagEvidence> merged) {
        if (merged == null || merged.isEmpty()) {
            return merged;
        }
        boolean hasPrimarySource = merged.stream().anyMatch(evidence -> !isSupplementalEvidence(evidence));
        if (!hasPrimarySource) {
            return merged;
        }
        List<RagEvidence> filtered = merged.stream()
                .filter(evidence -> !isSupplementalEvidence(evidence))
                .toList();
        return filtered.isEmpty() ? merged : filtered;
    }

    /**
     * 动作+对象短语命中（正文/标题同一行出现完整短语或同行动作+对象）的明显加权。
     */
    private double phraseBoost(RagEvidence evidence, QueryPhraseUtil.Phrase phrase) {
        if (evidence == null || phrase == null || !phrase.hasVerb()) {
            return 0.0D;
        }
        String text = joinEvidenceText(evidence);
        String verb = phrase.verb();
        String object = phrase.object() == null ? "" : phrase.object();
        String objectTail = phrase.objectTail();
        if (object.length() >= 2
                && (text.contains(verb + object) || text.contains(object + verb))) {
            return 1.0D;
        }
        boolean hasVerb = text.contains(verb);
        boolean hasObject = object.isBlank()
                || QueryPhraseUtil.containsObjectFragment(text, object)
                || (!objectTail.isBlank() && text.contains(objectTail));
        if (hasVerb && hasObject) {
            return 0.6D;
        }
        if (hasObject && !object.isBlank()) {
            return 0.15D;
        }
        return 0.0D;
    }

    /** 纯目录页/纯章节标题页降权。 */
    private double tocPenalty(RagEvidence evidence) {
        String content = evidence == null ? "" : nullToString(evidence.content());
        if (content.isBlank()) {
            return 0.0D;
        }
        if (content.contains("目录") || content.contains("目 录")) {
            return -0.3D;
        }
        List<String> lines = content.lines().map(String::strip).filter(line -> !line.isBlank()).toList();
        if (lines.isEmpty()) {
            return 0.0D;
        }
        long headingLines = lines.stream()
                .filter(line -> QueryPhraseUtil.isTocLine(line) || QueryPhraseUtil.isHeadingOnlyLine(line))
                .count();
        if ((double) headingLines / lines.size() > 0.6D) {
            return -0.5D;
        }
        long sectionHeadingLines = lines.stream()
                .filter(QueryPhraseUtil::isSectionHeadingLine)
                .count();
        long substantiveLines = lines.stream()
                .filter(line -> !QueryPhraseUtil.isTocLine(line)
                        && !QueryPhraseUtil.isHeadingOnlyLine(line)
                        && !QueryPhraseUtil.isSectionHeadingLine(line))
                .count();
        // PDF 目录常被抽成“1.1 标题 / 1.2 标题”列表，原有“第X章”规则识别不到。
        // 只有编号标题占主导且几乎没有正文时才降权，避免误伤真实章节内容。
        if (sectionHeadingLines > 0 && substantiveLines == 0) {
            return -0.75D;
        }
        if (sectionHeadingLines > 1 && (double) sectionHeadingLines / lines.size() > 0.6D) {
            return -0.6D;
        }
        return 0.0D;
    }

    /** 只命中文档通用标题、正文不含动作/对象的证据降权。 */
    private double genericTitlePenalty(RagEvidence evidence, QueryPhraseUtil.Phrase phrase) {
        if (evidence == null || phrase == null || !phrase.hasVerb()) {
            return 0.0D;
        }
        String object = phrase.object() == null ? "" : phrase.object();
        String objectTail = phrase.objectTail();
        if (object.isBlank() && objectTail.isBlank()) {
            return 0.0D;
        }
        String title = nullToString(evidence.title());
        String content = nullToString(evidence.content());
        boolean titleHasObject = title.contains(object)
                || (!objectTail.isBlank() && title.contains(objectTail))
                || QueryPhraseUtil.containsObjectFragment(title, object);
        boolean contentHasMatch = content.contains(phrase.verb())
                || QueryPhraseUtil.containsObjectFragment(content, object)
                || (!objectTail.isBlank() && content.contains(objectTail));
        if (titleHasObject && !contentHasMatch) {
            return -0.3D;
        }
        return 0.0D;
    }

    private String joinEvidenceText(RagEvidence evidence) {
        StringBuilder builder = new StringBuilder();
        appendSearchText(builder, evidence.title());
        appendSearchText(builder, evidence.content());
        appendSearchText(builder, metadataText(evidence, "sectionTitle"));
        appendSearchText(builder, metadataText(evidence, "chapterTitle"));
        return builder.toString();
    }

    /**
     * 最终顺序：以重排分为主，叠加动作+对象短语加权与可信来源权重，
     * 保证短语命中与手册来源在最终证据集中获得明确优势。
     */
    private List<RagEvidence> applyFinalDeterministicOrder(String query, List<RagEvidence> merged) {
        if (merged == null || merged.size() <= 1) {
            return merged;
        }
        QueryPhraseUtil.Phrase phrase = QueryPhraseUtil.extractPhrase(query);
        List<RagEvidence> ordered = new ArrayList<>(merged);
        ordered.sort((left, right) -> Double.compare(
                finalDeterministicScore(right, phrase, query),
                finalDeterministicScore(left, phrase, query)
        ));
        return ordered;
    }

    private double finalDeterministicScore(RagEvidence evidence, QueryPhraseUtil.Phrase phrase, String query) {
        double rerankScore = rerankScoreOf(evidence);
        double boost = phraseBoost(evidence, phrase) + tocPenalty(evidence) + genericTitlePenalty(evidence, phrase);
        double trust = trustFactorOf(evidence);
        double score = rerankScore + PHRASE_FINAL_WEIGHT * boost + TRUST_FINAL_WEIGHT * (trust - 1.0D);
        // 显式命中的图片描述合成文本：按原始命中分给予确定性可见性加权，
        // 避免在 RRF 稀释与词法重排中被自然措辞的普通文本页压过（纯图片页表格/电路图场景）。
        Object keywordSignal = evidence == null || evidence.metadata() == null
                ? null : evidence.metadata().get("keywordSignalScore");
        if (keywordSignal instanceof Number number) {
            score += PHRASE_FINAL_WEIGHT * Math.min(1.0D, number.doubleValue());
        }
        // 问句词元覆盖度：命中问句中更多独立词元的证据优先，
        // 区分“阻值”表格页与仅提到“传感器”的接线页，避免同分并列导致引用顺序漂移。
        score += PHRASE_FINAL_WEIGHT * matchedQueryCoverage(evidence, query);
        return score;
    }

    /** 图片证据 matchedKeywords 与用户问句（规范化后）独立词元的覆盖比例，0~1。 */
    private double matchedQueryCoverage(RagEvidence evidence, String query) {
        if (evidence == null || evidence.metadata() == null) {
            return 0.0D;
        }
        Object raw = evidence.metadata().get("matchedKeywords");
        if (!(raw instanceof List<?> matchedList) || matchedList.isEmpty()) {
            return 0.0D;
        }
        String prompt = QueryPhraseUtil.normalizeQuestion(query);
        if (prompt.isBlank()) {
            return 0.0D;
        }
        Set<String> covered = new LinkedHashSet<>();
        for (Object item : matchedList) {
            if (item == null) {
                continue;
            }
            String keyword = String.valueOf(item);
            if (keyword.length() >= 2 && prompt.contains(keyword)) {
                covered.add(keyword);
            }
        }
        return covered.isEmpty() ? 0.0D : Math.min(1.0D, covered.size() / 5.0D);
    }

    private double rerankScoreOf(RagEvidence evidence) {
        if (evidence != null && evidence.metadata() != null) {
            Object rerankScore = evidence.metadata().get("rerankScore");
            if (rerankScore instanceof Number number) {
                return number.doubleValue();
            }
        }
        return safeScore(evidence == null ? null : evidence.score());
    }

    private int recallLimit(int finalTopK) {
        return Math.min(MAX_RERANK_CANDIDATES, Math.max(MIN_RECALL_CANDIDATES, finalTopK * 4));
    }

    private List<RagEvidence> sortDesc(List<RagEvidence> evidences) {
        return evidences.stream()
                .sorted(Comparator.comparing((RagEvidence e) -> safeScore(e.score())).reversed())
                .toList();
    }

    private List<RagEvidence> completeEvidences(List<RagEvidence> evidences) {
        if (evidences == null || evidences.isEmpty()) {
            return List.of();
        }
        return evidences.stream()
                .map(this::completeEvidence)
                .filter(Objects::nonNull)
                .toList();
    }

    private RagEvidence completeEvidence(RagEvidence evidence) {
        if (evidence == null) {
            return null;
        }
        if (evidence.evidenceType() == RagEvidenceType.IMAGE) {
            return completeImageEvidence(evidence);
        }
        return completeTextEvidence(evidence);
    }

    private RagEvidence completeTextEvidence(RagEvidence evidence) {
        KnowledgeDocumentChunk chunk = evidence.chunkId() == null ? null : chunkMapper.selectById(evidence.chunkId());
        KnowledgeDocument document = evidence.documentId() == null ? null : documentMapper.selectById(evidence.documentId());
        if (evidence.chunkId() != null && chunk == null) {
            return null;
        }
        if (document == null && chunk != null && chunk.getDocumentId() != null) {
            document = documentMapper.selectById(chunk.getDocumentId());
        }
        if (!isSearchableDocument(document)) {
            return null;
        }
        if (chunk != null && document != null && !Objects.equals(chunk.getDocumentId(), document.getId())) {
            return null;
        }
        RagSourceLocation sourceLocation = evidence.sourceLocation();
        if (sourceLocation == null && chunk != null) {
            sourceLocation = sourceLocationFactory.fromChunk(document, chunk);
        }
        Integer pageNo = firstNonNull(evidence.pageNo(), chunk == null ? null : chunk.getPageNumber());
        String title = firstNonBlank(evidence.title(), document == null ? null : document.getTitle());
        String content = firstNonBlank(evidence.content(), chunk == null ? null : chunk.getChunkText());
        Map<String, Object> metadata = withRetrievalMetadata(
                evidence.metadata(),
                "sourceLocation", sourceLocation,
                "sectionTitle", chunk == null ? null : chunk.getSectionTitle(),
                "sourceType", chunk == null ? null : chunk.getSourceType(),
                "pageNo", pageNo
        );
        return new RagEvidence(
                RagEvidenceType.TEXT,
                firstNonNull(evidence.documentId(), chunk == null ? null : chunk.getDocumentId()),
                evidence.chunkId(),
                null,
                title,
                content == null ? "" : content,
                null,
                pageNo,
                evidence.score(),
                sourceLocation,
                metadata
        );
    }

    private RagEvidence completeImageEvidence(RagEvidence evidence) {
        KnowledgeDocumentImage image = evidence.imageId() == null ? null : imageMapper.selectById(evidence.imageId());
        KnowledgeDocument document = evidence.documentId() == null ? null : documentMapper.selectById(evidence.documentId());
        if (evidence.imageId() != null && image == null) {
            return null;
        }
        if (document == null && image != null && image.getDocumentId() != null) {
            document = documentMapper.selectById(image.getDocumentId());
        }
        if (!isSearchableDocument(document) || !isActiveImage(image)) {
            return null;
        }
        if (image != null && document != null && !Objects.equals(image.getDocumentId(), document.getId())) {
            return null;
        }
        RagSourceLocation sourceLocation = evidence.sourceLocation();
        if (sourceLocation == null && image != null) {
            sourceLocation = sourceLocationFactory.fromImage(document, image);
        }
        Integer pageNo = firstNonNull(evidence.pageNo(), image == null ? null : image.getPageNo());
        String title = firstNonBlank(evidence.title(), document == null ? null : document.getTitle());
        String content = displayImageContent(
                evidence.content(),
                image == null ? null : image.getDescription(),
                image == null ? null : image.getSearchableText()
        );
        String imageUrl = firstNonBlank(evidence.imageUrl(), image == null ? null : image.getImageUrl());
        Map<String, Object> metadata = withRetrievalMetadata(
                evidence.metadata(),
                "sourceLocation", sourceLocation,
                "imageType", image == null ? metadataText(evidence, "imageType") : image.getImageType(),
                "chapterTitle", image == null ? metadataText(evidence, "chapterTitle") : image.getChapterTitle(),
                "sectionTitle", image == null ? metadataText(evidence, "sectionTitle") : image.getSectionTitle(),
                "sourceType", "IMAGE_DESCRIPTION",
                "pageNo", pageNo
        );
        return new RagEvidence(
                RagEvidenceType.IMAGE,
                firstNonNull(evidence.documentId(), image == null ? null : image.getDocumentId()),
                firstNonNull(evidence.chunkId(), image == null ? null : image.getChunkId()),
                evidence.imageId(),
                title,
                content == null ? "" : content,
                imageUrl,
                pageNo,
                evidence.score(),
                sourceLocation,
                metadata
        );
    }

    private Map<String, Integer> rankMap(List<RagEvidence> sortedEvidences) {
        Map<String, Integer> ranks = new LinkedHashMap<>();
        for (int i = 0; i < sortedEvidences.size(); i++) {
            ranks.put(evidenceKey(sortedEvidences.get(i)), i + 1);
        }
        return ranks;
    }

    private double extractConfidence(List<RagEvidence> merged) {
        if (merged == null || merged.isEmpty()) {
            return 0.0D;
        }
        RagEvidence topEvidence = merged.get(0);
        if (topEvidence.metadata() != null) {
            Object rerankScore = topEvidence.metadata().get("rerankScore");
            if (rerankScore instanceof Number num) {
                return num.doubleValue();
            }
        }
        return safeScore(topEvidence.score());
    }

    /**
     * Checks whether the merged evidences contain a genuine rerank score from a real rerank model.
     * NoopRerankService passes through the original retrieval score as rerankScore,
     * so we detect this by comparing rerankScore with retrievalScore.
     */
    private boolean hasGenuineRerankScore(List<RagEvidence> merged) {
        if (merged == null || merged.isEmpty()) {
            return false;
        }
        RagEvidence topEvidence = merged.get(0);
        if (topEvidence.metadata() == null) {
            return false;
        }
        Object rerankValue = topEvidence.metadata().get("rerankScore");
        Object retrievalValue = topEvidence.metadata().get("retrievalScore");
        if (!(rerankValue instanceof Number rerankNum)) {
            return false;
        }
        if (!(retrievalValue instanceof Number retrievalNum)) {
            return true;
        }
        double rerankScore = rerankNum.doubleValue();
        double retrievalScore = retrievalNum.doubleValue();
        if (retrievalScore <= 0.0D) {
            return true;
        }
        double ratio = Math.abs(rerankScore - retrievalScore) / retrievalScore;
        return ratio > 0.01D;
    }

    private boolean hasDeterministicRecallEvidence(List<RagEvidence> evidences) {
        if (evidences == null || evidences.isEmpty()) {
            return false;
        }
        for (RagEvidence evidence : evidences) {
            Map<String, Object> metadata = evidence.metadata();
            if (metadata == null || metadata.isEmpty()) {
                continue;
            }
            Object exactMatch = metadata.get("exactMatch");
            if (Boolean.TRUE.equals(exactMatch)) {
                return true;
            }
            Object source = metadata.get("source");
            if (source != null) {
                String sourceText = String.valueOf(source);
                if ("keyword_text".equalsIgnoreCase(sourceText)
                        || "keyword_image".equalsIgnoreCase(sourceText)
                        || "exact_text".equalsIgnoreCase(sourceText)
                        || "exact_image".equalsIgnoreCase(sourceText)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean supportsTechnicalConstraints(String query, List<RagEvidence> evidences) {
        Set<String> constraints = technicalConstraintTokens(query);
        if (constraints.isEmpty()) {
            return true;
        }
        String evidenceText = normalizeForKey(joinEvidenceSearchText(evidences));
        if (evidenceText.isBlank()) {
            return false;
        }
        for (String token : constraints) {
            String normalizedToken = normalizeForKey(token);
            if (!normalizedToken.isBlank()
                    && !evidenceText.contains(normalizedToken)
                    && !evidenceText.replace(" ", "").contains(normalizedToken.replace(" ", ""))) {
                return false;
            }
        }
        return true;
    }

    private List<RagEvidence> filterTextByTechnicalConstraints(String query, List<RagEvidence> evidences) {
        Set<String> constraints = technicalConstraintTokens(query);
        if (constraints.isEmpty() || evidences == null || evidences.isEmpty()) {
            return evidences == null ? List.of() : evidences;
        }
        return evidences.stream()
                .filter(evidence -> evidenceSupportsTechnicalConstraintScope(evidence, constraints))
                .toList();
    }

    private List<RagEvidence> filterImagesByTechnicalConstraints(
            String query,
            List<RagEvidence> imageEvidences,
            List<RagEvidence> supportedTextEvidences
    ) {
        Set<String> constraints = technicalConstraintTokens(query);
        if (constraints.isEmpty() || imageEvidences == null || imageEvidences.isEmpty()) {
            return imageEvidences == null ? List.of() : imageEvidences;
        }
        return imageEvidences.stream()
                .filter(image -> evidenceSupportsTechnicalConstraintScope(image, constraints)
                        || isRelatedToAnyTextEvidence(image, supportedTextEvidences))
                .toList();
    }

    private List<RagEvidence> filterMergedByTechnicalConstraints(
            String query,
            List<RagEvidence> merged,
            List<RagEvidence> supportedTextEvidences
    ) {
        Set<String> constraints = technicalConstraintTokens(query);
        if (constraints.isEmpty() || merged == null || merged.isEmpty()) {
            return merged == null ? List.of() : merged;
        }
        return merged.stream()
                .filter(evidence -> evidenceSupportsTechnicalConstraintScope(evidence, constraints)
                        || (evidence.evidenceType() == RagEvidenceType.IMAGE
                        && isRelatedToAnyTextEvidence(evidence, supportedTextEvidences)))
                .toList();
    }

    private boolean evidenceSupportsTechnicalConstraints(RagEvidence evidence, Set<String> constraints) {
        if (constraints == null || constraints.isEmpty()) {
            return true;
        }
        String evidenceText = normalizeForKey(joinEvidenceSearchText(List.of(evidence)));
        if (evidenceText.isBlank()) {
            return false;
        }
        String compactEvidenceText = evidenceText.replace(" ", "");
        for (String token : constraints) {
            String normalizedToken = normalizeForKey(token);
            if (!normalizedToken.isBlank()
                    && !evidenceText.contains(normalizedToken)
                    && !compactEvidenceText.contains(normalizedToken.replace(" ", ""))) {
                return false;
            }
        }
        return true;
    }

    private boolean evidenceSupportsTechnicalConstraintScope(RagEvidence evidence, Set<String> constraints) {
        if (constraints == null || constraints.size() <= 1) {
            return evidenceSupportsTechnicalConstraints(evidence, constraints);
        }
        String evidenceText = normalizeForKey(joinEvidenceSearchText(List.of(evidence)));
        if (evidenceText.isBlank()) {
            return false;
        }
        String compactEvidenceText = evidenceText.replace(" ", "");
        for (String token : constraints) {
            String normalizedToken = normalizeForKey(token);
            if (!normalizedToken.isBlank()
                    && (evidenceText.contains(normalizedToken)
                    || compactEvidenceText.contains(normalizedToken.replace(" ", "")))) {
                return true;
            }
        }
        return false;
    }

    private boolean isRelatedToAnyTextEvidence(RagEvidence image, List<RagEvidence> textEvidences) {
        if (image == null || textEvidences == null || textEvidences.isEmpty()) {
            return false;
        }
        for (RagEvidence text : textEvidences) {
            if (text == null || !Objects.equals(image.documentId(), text.documentId())) {
                continue;
            }
            if (image.chunkId() != null && Objects.equals(image.chunkId(), text.chunkId())) {
                return true;
            }
            if (image.pageNo() != null && Objects.equals(image.pageNo(), text.pageNo())) {
                return true;
            }
        }
        return false;
    }

    /** 部件名变体（错别字/行业用词）：检索 query 双向扩展，正文与图片描述用词不一致时均可召回。 */
    private static final Map<String, List<String>> QUERY_SYNONYMS = Map.ofEntries(
            Map.entry("涨紧器", List.of("张紧器", "涨紧轮", "张紧轮")),
            Map.entry("张紧器", List.of("涨紧器", "张紧轮", "涨紧轮")),
            Map.entry("涨紧轮", List.of("张紧器", "涨紧器", "张紧轮")),
            Map.entry("张紧轮", List.of("涨紧器", "涨紧器", "涨紧轮"))
    );
    /** 图片意图词：对相关性打分是纯噪音，去除后 bge-reranker 分数不崩塌；图片证据由文搜图通道覆盖。 */
    private static final List<String> QUERY_IMAGE_INTENT_WORDS = List.of(
            "图片", "照片", "示意图", "图示", "图纸", "实拍", "现场图", "截图"
    );

    /** 检索/重排用归一化：同义词双向扩展 + 去除图片意图词。仅影响召回与打分，不改动原始用户问题（仍进模型 prompt）。 */
    private String normalizeQueryForRetrieval(String query) {
        if (query == null || query.isBlank()) {
            return query;
        }
        String normalized = query;
        for (String word : QUERY_IMAGE_INTENT_WORDS) {
            normalized = normalized.replace(word, "");
        }
        for (Map.Entry<String, List<String>> entry : QUERY_SYNONYMS.entrySet()) {
            if (normalized.contains(entry.getKey())) {
                for (String synonym : entry.getValue()) {
                    if (!normalized.contains(synonym)) {
                        normalized = normalized + " " + synonym;
                    }
                }
            }
        }
        return normalized.strip();
    }

    private Set<String> technicalConstraintTokens(String query) {
        if (query == null || query.isBlank()) {
            return Set.of();
        }
        Set<String> tokens = new LinkedHashSet<>();
        Matcher matcher = TECHNICAL_CONSTRAINT_PATTERN.matcher(query);
        while (matcher.find()) {
            String token = matcher.group();
            if (token != null && token.length() >= 2) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private String joinEvidenceSearchText(List<RagEvidence> evidences) {
        if (evidences == null || evidences.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (RagEvidence evidence : evidences) {
            if (evidence == null) {
                continue;
            }
            appendSearchText(builder, evidence.title());
            appendSearchText(builder, evidence.content());
            appendSearchText(builder, evidence.imageUrl());
            RagSourceLocation location = evidence.sourceLocation();
            if (location != null) {
                appendSearchText(builder, location.fileName());
                appendSearchText(builder, location.sourceType());
                appendSearchText(builder, location.sourceUrl());
                appendSearchText(builder, location.viewerUrl());
            }
            Map<String, Object> metadata = evidence.metadata();
            if (metadata != null) {
                appendSearchText(builder, metadata.get("matchedKeywords"));
                appendSearchText(builder, metadata.get("sourceLocation"));
            }
        }
        return builder.toString();
    }

    private void appendSearchText(StringBuilder builder, Object value) {
        if (value != null) {
            builder.append('\n').append(value);
        }
    }

    private List<RagEvidence> rerank(String query, List<RagEvidence> evidences, int topK) {
        if (evidences.isEmpty()) {
            return List.of();
        }
        try {
            List<RagEvidence> limitedEvidences = keepExplicitAndCap(evidences, MAX_RERANK_CANDIDATES);
            List<RerankCandidate> candidates = limitedEvidences.stream()
                    .map(evidence -> new RerankCandidate(evidenceKey(evidence), candidateText(evidence), evidence.score()))
                    .toList();
            Map<String, RagEvidence> byId = new LinkedHashMap<>();
            for (RagEvidence evidence : limitedEvidences) {
                byId.put(evidenceKey(evidence), evidence);
            }
            List<RerankResult> results = rerankService.rerank(query, candidates, askTopN(query, topK, limitedEvidences));
            if (results == null || results.isEmpty()) {
                log.warn("Rerank 未返回结果，已降级到内置 LocalLexicalRerankService");
                return localLexicalRerank(query, limitedEvidences, topK);
            }
            List<RagEvidence> reranked = results.stream()
                    .map(result -> {
                        RagEvidence evidence = byId.get(result.candidate().id());
                        if (evidence == null) {
                            return null;
                        }
                        // 显式命中的图片描述合成文本：重排分不低于“原始命中分×0.45”，
                        // 保证扫描表格/电路图等纯图片页内容能进入最终证据集。
                        double rerankScore = Math.max(safeScore(result.score()), keywordSignalFloor(evidence));
                        return evidence.withMetadata(withRetrievalMetadata(
                                evidence.metadata(),
                                "candidateId", result.candidate().id(),
                                "retrievalScore", safeScore(evidence.score()),
                                "rerankScore", rerankScore,
                                "rerankRank", result.rank()
                        ));
                    })
                    .filter(Objects::nonNull)
                    .toList();
            if (reranked.size() >= Math.min(topK, limitedEvidences.size())) {
                // 兜底分（重排分下限）应用于每个结果后再按生效分降序，
                // 防止词法重排把显式命中的答案页挤到 topK 之外（纯图片页表格/电路图场景）。
                List<RagEvidence> byEffectiveScore = new ArrayList<>(reranked);
                byEffectiveScore.sort(Comparator.comparingDouble(
                        (RagEvidence evidence) -> rerankScoreOf(evidence)).reversed());
                return limitWithoutResort(byEffectiveScore, topK);
            }
            Map<String, RagEvidence> ordered = new LinkedHashMap<>();
            for (RagEvidence evidence : reranked) {
                ordered.put(evidenceKey(evidence), evidence);
            }
            for (RagEvidence evidence : sortAndLimit(limitedEvidences, topK)) {
                ordered.putIfAbsent(evidenceKey(evidence), evidence);
            }
            return ordered.values().stream().limit(Math.max(0, topK)).toList();
        } catch (Exception exception) {
            String message = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            log.warn("Rerank 重排序失败，已降级到内置 LocalLexicalRerankService: {}", message);
            log.debug("Rerank failure details", exception);
            return localLexicalRerank(query, evidences, topK);
        }
    }

    /**
     * 远程/自定义 rerank 不可用时的确定性降级：使用内置 LocalLexicalRerankService，
     * 而不是直接返回原始 RRF 顺序。
     */
    private List<RagEvidence> localLexicalRerank(String query, List<RagEvidence> evidences, int topK) {
        try {
            List<RagEvidence> limitedEvidences = keepExplicitAndCap(evidences, MAX_RERANK_CANDIDATES);
            List<RerankCandidate> candidates = limitedEvidences.stream()
                    .map(evidence -> new RerankCandidate(evidenceKey(evidence), candidateText(evidence), evidence.score()))
                    .toList();
            List<RerankResult> results = localLexicalFallback.rerank(query, candidates, askTopN(query, topK, limitedEvidences));
            if (results == null || results.isEmpty()) {
                return sortAndLimit(limitedEvidences, topK);
            }
            Map<String, RagEvidence> byId = new LinkedHashMap<>();
            for (RagEvidence evidence : limitedEvidences) {
                byId.put(evidenceKey(evidence), evidence);
            }
            List<RagEvidence> reranked = results.stream()
                    .map(result -> {
                        RagEvidence evidence = byId.get(result.candidate().id());
                        if (evidence == null) {
                            return null;
                        }
                        double rerankScore = Math.max(safeScore(result.score()), keywordSignalFloor(evidence));
                        return evidence.withMetadata(withRetrievalMetadata(
                                evidence.metadata(),
                                "candidateId", result.candidate().id(),
                                "retrievalScore", safeScore(evidence.score()),
                                "rerankScore", rerankScore,
                                "rerankRank", result.rank(),
                                "rerankMode", "lexical"
                        ));
                    })
                    .filter(Objects::nonNull)
                    .toList();
            if (reranked.size() >= Math.min(topK, limitedEvidences.size())) {
                List<RagEvidence> byEffectiveScore = new ArrayList<>(reranked);
                byEffectiveScore.sort(Comparator.comparingDouble(
                        (RagEvidence evidence) -> rerankScoreOf(evidence)).reversed());
                return limitWithoutResort(byEffectiveScore, topK);
            }
            return sortAndLimit(limitedEvidences, topK);
        } catch (Exception exception) {
            String message = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            log.warn("Local lexical rerank 也失败，返回原始排序结果: {}", message);
            return sortAndLimit(evidences, topK);
        }
    }

    /** 显式命中图片描述合成文本的重排分下限：原始命中分 × 0.45。 */
    private double keywordSignalFloor(RagEvidence evidence) {
        if (evidence == null || evidence.metadata() == null) {
            return 0.0D;
        }
        Object signal = evidence.metadata().get("keywordSignalScore");
        if (signal instanceof Number number) {
            return Math.min(1.0D, number.doubleValue()) * 0.45D;
        }
        return 0.0D;
    }

    /**
     * 显式关键词命中证据（keywordSignalScore）不受候选数上限裁剪：
     * 它们是问句与内容的最强确定性信号，词法排序的候选截断会把答案页拦在重排之外。
     */
    private List<RagEvidence> keepExplicitAndCap(List<RagEvidence> evidences, int cap) {
        List<RagEvidence> sorted = sortAndLimit(evidences, Math.min(cap, evidences == null ? 0 : evidences.size()));
        List<RagEvidence> kept = new ArrayList<>();
        for (RagEvidence evidence : sorted) {
            if (hasKeywordSignal(evidence) || kept.size() < cap) {
                kept.add(evidence);
            }
        }
        return kept;
    }

    /** 按当前列表顺序直接截断，不重新排序（用于已按生效分排好序的列表）。 */
    private List<RagEvidence> limitWithoutResort(List<RagEvidence> evidences, int limit) {
        return evidences.stream().limit(Math.max(0, limit)).toList();
    }

    /**
     * 重排请求条数：存在显式关键词命中证据时请求全部候选，
     * 词法 topN 截断会把这些证据拦在门外，兜底分（重排分下限）永远没机会生效；
     * 无显式命中时只请求 topK 即可。
     */
    private int askTopN(String query, int topK, List<RagEvidence> limitedEvidences) {
        long explicitCount = limitedEvidences.stream()
                .filter(evidence -> keywordSignalFloor(evidence) > 0.0D)
                .count();
        if (explicitCount > 0) {
            return limitedEvidences.size();
        }
        return Math.min(topK, limitedEvidences.size());
    }

    private List<RagEvidence> unique(List<RagEvidence> evidences) {
        Map<String, RagEvidence> byId = new LinkedHashMap<>();
        for (RagEvidence evidence : evidences) {
            if (evidence == null) {
                continue;
            }
            String key = evidenceKey(evidence);
            RagEvidence existing = byId.get(key);
            if (existing == null || safeScore(evidence.score()) > safeScore(existing.score())) {
                byId.put(key, evidence);
            }
        }
        return new ArrayList<>(byId.values());
    }

    private List<RagEvidence> uniqueBySemantic(List<RagEvidence> evidences) {
        Map<String, RagEvidence> byKey = new LinkedHashMap<>();
        for (RagEvidence evidence : evidences == null ? List.<RagEvidence>of() : evidences) {
            if (evidence == null) {
                continue;
            }
            String key = semanticEvidenceKey(evidence);
            if (key.isBlank()) {
                key = evidenceKey(evidence);
            }
            RagEvidence existing = byKey.get(key);
            if (existing == null || safeScore(evidence.score()) > safeScore(existing.score())) {
                byKey.put(key, evidence);
            }
        }
        return new ArrayList<>(byKey.values());
    }

    private List<RagEvidence> alignImagesToTextEvidence(
            String query,
            List<RagEvidence> textEvidences,
            List<RagEvidence> imageEvidences
    ) {
        if (imageEvidences == null || imageEvidences.isEmpty()) {
            return List.of();
        }
        if (hasImageIntent(query) || textEvidences == null || textEvidences.isEmpty()) {
            return imageEvidences;
        }
        List<Integer> evidencePages = textEvidences.stream()
                .map(RagEvidence::pageNo)
                .filter(Objects::nonNull)
                .distinct()
                .limit(3)
                .toList();
        if (evidencePages.isEmpty()) {
            return imageEvidences;
        }
        // 页码对齐只用于裁剪被动关联的图片；关键词/精确/图文塔显式命中的图片
        // （扫描表格、电路图等纯图片页）即使文本页未进证据集也必须保留。
        return imageEvidences.stream()
                .filter(image -> (image.pageNo() != null && evidencePages.contains(image.pageNo()))
                        || hasExplicitTextSignal(image))
                .toList();
    }

    private boolean hasExplicitTextSignal(RagEvidence image) {
        if (image == null || image.metadata() == null) {
            return false;
        }
        Object source = image.metadata().get("source");
        if (source == null) {
            return false;
        }
        String sourceText = String.valueOf(source);
        return "keyword_image".equalsIgnoreCase(sourceText)
                || "exact_image".equalsIgnoreCase(sourceText)
                || "visual_text".equalsIgnoreCase(sourceText);
    }

    private boolean hasImageIntent(String query) {
        String normalized = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return normalized.contains("图")
                || normalized.contains("图片")
                || normalized.contains("示意")
                || normalized.contains("标注")
                || normalized.contains("位置")
                || normalized.contains("外观")
                || normalized.contains("照片")
                || normalized.contains("image")
                || normalized.contains("picture")
                || normalized.contains("diagram");
    }

    private List<RagEvidence> sortAndLimit(List<RagEvidence> evidences, int limit) {
        return evidences.stream()
                .sorted(Comparator.comparing((RagEvidence evidence) -> safeScore(evidence.score())).reversed())
                .limit(Math.max(0, limit))
                .toList();
    }

    private String evidenceKey(RagEvidence evidence) {
        if (evidence.evidenceType() == RagEvidenceType.IMAGE) {
            return "IMAGE:" + nullToString(evidence.imageId());
        }
        return "TEXT:" + nullToString(evidence.chunkId());
    }

    private String semanticEvidenceKey(RagEvidence evidence) {
        if (evidence == null || evidence.evidenceType() == null) {
            return "";
        }
        if (evidence.evidenceType() == RagEvidenceType.IMAGE) {
            String imageSlot = imageSlotKey(evidence);
            if (!imageSlot.isBlank()) {
                return "IMAGE:SEM:" + duplicateDocumentKey(evidence.documentId(), evidence.title()) + ":" + imageSlot;
            }
        }
        String content = normalizeForKey(evidence.content());
        if (content.isBlank()) {
            return "";
        }
        String title = duplicateDocumentKey(evidence.documentId(), evidence.title());
        String page = evidence.pageNo() == null ? "" : String.valueOf(evidence.pageNo());
        String contentPrefix = content.length() <= 600 ? content : content.substring(0, 600);
        return evidence.evidenceType().name() + ":SEM:" + title + ":P" + page + ":" + contentPrefix;
    }

    private String imageSlotKey(RagEvidence evidence) {
        if (evidence.imageId() == null) {
            return "";
        }
        KnowledgeDocumentImage image = imageMapper.selectById(evidence.imageId());
        if (image == null) {
            return "";
        }
        String page = image.getPageNo() == null ? "" : String.valueOf(image.getPageNo());
        String index = String.valueOf(image.getImageIndex());
        String fileName = normalizeForKey(image.getFileName());
        return "P" + page + ":I" + index + ":" + fileName;
    }

    private String duplicateDocumentKey(Long documentId, String fallbackTitle) {
        if (documentId != null) {
            KnowledgeDocument document = documentMapper.selectById(documentId);
            if (document != null && document.getContentHash() != null && !document.getContentHash().isBlank()) {
                return "HASH:" + document.getContentHash();
            }
        }
        return normalizeForKey(fallbackTitle);
    }

    private String displayImageContent(String... candidates) {
        for (String candidate : candidates) {
            String cleaned = cleanImageDisplayText(candidate);
            if (!cleaned.isBlank()) {
                return cleaned;
            }
        }
        return "";
    }

    private String cleanImageDisplayText(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String text = value.strip();
        int descriptionIndex = indexOfDescriptionBlock(text);
        if (descriptionIndex >= 0) {
            text = text.substring(descriptionIndex).strip();
        }
        text = text
                .replaceAll("(?im)^\\s*(imageType|pageNo|imageIndex|imageUrl|score|vectorId|metadata)\\s*[:：].*$", "")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
        if (text.startsWith("{") || text.startsWith("[")
                || text.contains("metadataJson")
                || text.contains("relatedChunkIdsJson")) {
            return "";
        }
        return text;
    }

    private int indexOfDescriptionBlock(String text) {
        int colonIndex = text.indexOf("description:");
        int chineseColonIndex = text.indexOf("description：");
        if (colonIndex < 0) {
            return chineseColonIndex < 0 ? -1 : chineseColonIndex + "description：".length();
        }
        if (chineseColonIndex < 0) {
            return colonIndex + "description:".length();
        }
        return Math.min(colonIndex + "description:".length(), chineseColonIndex + "description：".length());
    }

    private String normalizeForKey(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .strip();
    }

    private boolean isSearchableDocument(KnowledgeDocument document) {
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            return false;
        }
        String reviewStatus = document.getReviewStatus();
        return reviewStatus == null || "APPROVED".equalsIgnoreCase(reviewStatus);
    }

    private boolean isActiveImage(KnowledgeDocumentImage image) {
        return image != null && !Integer.valueOf(1).equals(image.getDeleted());
    }

    private String candidateText(RagEvidence evidence) {
        if (evidence.evidenceType() == RagEvidenceType.IMAGE) {
            return String.join("\n",
                    "IMAGE",
                    "title: " + nullToString(evidence.title()),
                    "description: " + nullToString(evidence.content()),
                    "imageType: " + metadataText(evidence, "imageType"),
                    "chapter: " + metadataText(evidence, "chapterTitle"),
                    "section: " + metadataText(evidence, "sectionTitle"),
                    "page: " + nullToString(evidence.pageNo())
            );
        }
        return String.join("\n",
                "TEXT",
                "title: " + nullToString(evidence.title()),
                "section: " + metadataText(evidence, "sectionTitle"),
                "content: " + nullToString(evidence.content())
        );
    }

    private int normalizeLimit(Integer value, int fallback) {
        if (value == null || value <= 0) {
            return fallback;
        }
        return Math.min(value, MAX_TOP_K);
    }

    private double safeScore(Double score) {
        return score == null ? 0.0D : score;
    }

    private double normalizedScore(Double score) {
        return Math.max(0.0D, Math.min(1.0D, safeScore(score)));
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private <T> T firstNonNull(T first, T second) {
        return first == null ? second : first;
    }

    private String nullToString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private Map<String, Object> withRetrievalMetadata(Map<String, Object> metadata, Object... entries) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (metadata != null) {
            merged.putAll(metadata);
        }
        for (int index = 0; index + 1 < entries.length; index += 2) {
            Object key = entries[index];
            Object value = entries[index + 1];
            if (key != null && value != null) {
                merged.put(String.valueOf(key), value);
            }
        }
        return merged;
    }

    private Map<String, Object> chunkLocator(KnowledgeDocumentChunk chunk) {
        if (chunk == null) {
            return null;
        }
        Map<String, Object> locator = new LinkedHashMap<>();
        putIfNotNull(locator, "sourceType", chunk.getSourceType());
        putIfNotNull(locator, "chunkIndex", chunk.getChunkIndex());
        putIfNotNull(locator, "pageNumber", chunk.getPageNumber());
        putIfNotNull(locator, "sectionTitle", chunk.getSectionTitle());
        putIfNotNull(locator, "textStartOffset", chunk.getTextStartOffset());
        putIfNotNull(locator, "textEndOffset", chunk.getTextEndOffset());
        putIfNotNull(locator, "pageTextStartOffset", chunk.getPageTextStartOffset());
        putIfNotNull(locator, "pageTextEndOffset", chunk.getPageTextEndOffset());
        putIfNotNull(locator, "bbox", parseJsonObjectOrText(chunk.getBboxJson()));
        putIfNotNull(locator, "bboxJson", chunk.getBboxJson());
        putIfNotNull(locator, "sourceUrl", documentSourceUrl(chunk.getDocumentId(), chunk.getSourceUrl()));
        putIfNotNull(locator, "anchor", chunk.getAnchor());
        putIfNotNull(locator, "sourceLocation", chunk.getSourceLocation());
        putIfNotNull(locator, "viewerUrl", viewerUrl(chunk.getDocumentId(), chunk.getPageNumber(), chunk.getId(), null, chunk.getAnchor()));
        putIfNotNull(locator, "parserName", chunk.getParserName());
        putIfNotNull(locator, "ocrProvider", chunk.getOcrProvider());
        putIfNotNull(locator, "ocrConfidence", chunk.getOcrConfidence());
        Map<String, Object> parsedMetadata = parseJsonObject(chunk.getMetadataJson());
        if (!parsedMetadata.isEmpty()) {
            locator.put("metadata", parsedMetadata);
        }
        return locator.isEmpty() ? null : locator;
    }

    private Map<String, Object> parseJsonObject(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception exception) {
            return Map.of();
        }
    }

    private RagSourceLocation sourceLocation(RagSourceLocation sourceLocation) {
        return sourceLocation;
    }

    private RagSourceLocation sourceLocationFromMetadata(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return null;
        }
        return new RagSourceLocation(
                asLong(metadata.get("documentId")),
                asLong(metadata.get("chunkId")),
                asInteger(metadata.get("chunkIndex")),
                asLong(metadata.get("imageId")),
                asStringOrNull(metadata.get("fileName")),
                asStringOrNull(metadata.get("fileType")),
                asStringOrNull(metadata.get("sourceType")),
                asInteger(metadata.get("pageNumber")),
                asStringOrNull(metadata.get("sectionTitle")),
                asLong(metadata.get("textStartOffset")),
                asLong(metadata.get("textEndOffset")),
                metadata.get("bbox"),
                asStringOrNull(metadata.get("sourceUrl")),
                asStringOrNull(metadata.get("viewerUrl"))
        );
    }

    private Object parseJsonObjectOrText(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception exception) {
            return json;
        }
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

    private Integer asInteger(Object value) {
        Long longValue = asLong(value);
        return longValue == null ? null : longValue.intValue();
    }

    private String asStringOrNull(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? null : text;
    }

    private void putIfNotNull(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private String metadataText(RagEvidence evidence, String key) {
        if (evidence.metadata() == null || evidence.metadata().get(key) == null) {
            return "";
        }
        return String.valueOf(evidence.metadata().get(key));
    }

    private String documentSourceUrl(Long documentId, String fallback) {
        if (documentId == null) {
            return fallback;
        }
        return "/api/knowledge/documents/" + documentId + "/file";
    }

    private String viewerUrl(Long documentId, Integer pageNumber, Long chunkId, Long imageId, String anchor) {
        if (documentId == null) {
            return anchor;
        }
        StringBuilder builder = new StringBuilder("/knowledge/viewer?documentId=").append(documentId);
        if (pageNumber != null) {
            builder.append("&page=").append(pageNumber);
        }
        if (chunkId != null) {
            builder.append("&chunkId=").append(chunkId);
        }
        if (imageId != null) {
            builder.append("&imageId=").append(imageId);
        }
        if (anchor != null && !anchor.isBlank()) {
            builder.append("&anchor=").append(URLEncoder.encode(anchor, StandardCharsets.UTF_8));
        }
        return builder.toString();
    }

    private HybridRetrievalResponse empty(String query) {
        return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
    }
}
