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
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.ImageVectorSearchResult;
import com.it.g.aifix.service.vector.ImageVectorStoreService;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import com.it.g.aifix.service.vector.VectorSearchResult;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class HybridRetrievalService {
    private static final Logger log = LoggerFactory.getLogger(HybridRetrievalService.class);

    private static final int DEFAULT_TEXT_TOP_K = 5;
    private static final int DEFAULT_IMAGE_TOP_K = 3;
    private static final int MAX_TOP_K = 20;
    private static final int MAX_RERANK_CANDIDATES = 20;
    private static final double MIN_RELEVANCE_SCORE = 0.35;
    private static final int RRF_K = 60;
    private static final double EXACT_SIGNAL_BOOST = 1.3;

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

    public HybridRetrievalResponse retrieve(String queryText, Long deviceId, Integer textTopK, Integer imageTopK) {
        return retrieve(queryText, VectorSearchFilter.device(deviceId), textTopK, imageTopK);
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
        String query = queryText == null ? "" : queryText.strip();
        if (query.isBlank()) {
            return empty(query);
        }
        RetrievalSearchOptions recallOptions = options == null || !options.hasAnyRecall()
                ? RetrievalSearchOptions.hybrid()
                : options;

        int textLimit = normalizeLimit(textTopK, DEFAULT_TEXT_TOP_K);
        int imageLimit = normalizeLimit(imageTopK, DEFAULT_IMAGE_TOP_K);
        List<VectorSearchResult> textResults = List.of();
        List<ImageVectorSearchResult> imageResults = List.of();

        if (recallOptions.vector()) {
            try {
                List<Double> queryVector = embeddingModelService.embedText(query);
                textResults = safeTextVectorSearch(queryVector, filter, textLimit);
                imageResults = safeImageVectorSearch(queryVector, filter, imageLimit);
            } catch (Exception exception) {
                textResults = safeTextFallbackSearch(query, filter, textLimit);
            }

            if (textResults.isEmpty()) {
                textResults = safeTextFallbackSearch(query, filter, textLimit);
            }
        }

        List<RagEvidence> textEvidences = new ArrayList<>();
        List<RagEvidence> imageEvidences = new ArrayList<>();

        for (VectorSearchResult result : textResults) {
            RagEvidence textEvidence = toTextEvidence(result, Map.of("source", "text_vector"));
            if (textEvidence != null) {
                textEvidences.add(textEvidence);
            }
            imageEvidences.addAll(findImagesByChunk(result.chunkId(), result.score()));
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

        List<RagEvidence> keywordTextEvidences = recallOptions.keyword()
                ? safeKeywordTextSearch(query, filter, textLimit)
                : List.of();
        List<RagEvidence> keywordImageEvidences = recallOptions.keyword()
                ? safeKeywordImageSearch(query, filter, imageLimit)
                : List.of();
        List<RagEvidence> exactTextEvidences = recallOptions.exact()
                ? safeExactTextSearch(query, filter, textLimit)
                : List.of();
        List<RagEvidence> exactImageEvidences = recallOptions.exact()
                ? safeExactImageSearch(query, filter, imageLimit)
                : List.of();

        boolean exactSignal = keywordSearchService.hasExactMatchSignal(query);
        List<RagEvidence> fusedTextEvidences = fuseEvidence(
                textEvidences,
                keywordTextEvidences,
                exactTextEvidences,
                exactSignal,
                textLimit
        );
        List<RagEvidence> fusedImageEvidences = fuseEvidence(
                imageEvidences,
                keywordImageEvidences,
                exactImageEvidences,
                exactSignal,
                imageLimit
        );

        List<RagEvidence> merged = rerank(
                query,
                mergeAndSort(fusedTextEvidences, fusedImageEvidences),
                Math.min(MAX_RERANK_CANDIDATES, textLimit + imageLimit)
        );
        double confidence = extractConfidence(merged);
        boolean hasGenuineRerank = hasGenuineRerankScore(merged);
        if (hasGenuineRerank && confidence < MIN_RELEVANCE_SCORE && !hasDeterministicRecallEvidence(merged)) {
            log.info("Retrieval confidence {} below threshold {}, returning empty evidences", confidence, MIN_RELEVANCE_SCORE);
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
        KnowledgeDocumentChunk chunk = chunkMapper.selectById(result.chunkId());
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
        RagSourceLocation sourceLocation = sourceLocation(image == null ? sourceLocationFromMetadata(result.metadata()) : sourceLocationFactory.fromImage(document, image));
        String content = firstNonBlank(
                result.searchableText(),
                result.description(),
                image == null ? null : image.getSearchableText(),
                image == null ? null : image.getDescription()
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
        RagSourceLocation sourceLocation = sourceLocationFactory.fromImage(document, image);
        String content = firstNonBlank(image.getSearchableText(), image.getDescription());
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

    private List<RagEvidence> mergeAndSort(List<RagEvidence> textEvidences, List<RagEvidence> imageEvidences) {
        List<RagEvidence> merged = new ArrayList<>();
        merged.addAll(textEvidences);
        merged.addAll(imageEvidences);
        return sortAndLimit(unique(merged), MAX_TOP_K);
    }

    private List<RagEvidence> fuseEvidence(
            List<RagEvidence> vectorEvidences,
            List<RagEvidence> keywordEvidences,
            List<RagEvidence> exactEvidences,
            boolean exactSignal,
            int limit
    ) {
        List<RagEvidence> safeVector = vectorEvidences == null ? List.of() : unique(vectorEvidences);
        List<RagEvidence> safeKeyword = keywordEvidences == null ? List.of() : unique(keywordEvidences);
        List<RagEvidence> safeExact = exactEvidences == null ? List.of() : unique(exactEvidences);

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
            rrfScores.put(key, rrfScore);
        }

        return byId.entrySet().stream()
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
                .limit(Math.max(0, limit))
                .toList();
    }

    private List<RagEvidence> sortDesc(List<RagEvidence> evidences) {
        return evidences.stream()
                .sorted(Comparator.comparing((RagEvidence e) -> safeScore(e.score())).reversed())
                .toList();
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

    private List<RagEvidence> rerank(String query, List<RagEvidence> evidences, int topK) {
        if (evidences.isEmpty()) {
            return List.of();
        }
        try {
            List<RagEvidence> limitedEvidences = sortAndLimit(evidences, Math.min(MAX_RERANK_CANDIDATES, evidences.size()));
            List<RerankCandidate> candidates = limitedEvidences.stream()
                    .map(evidence -> new RerankCandidate(evidenceKey(evidence), candidateText(evidence), evidence.score()))
                    .toList();
            Map<String, RagEvidence> byId = new LinkedHashMap<>();
            for (RagEvidence evidence : limitedEvidences) {
                byId.put(evidenceKey(evidence), evidence);
            }
            List<RerankResult> results = rerankService.rerank(query, candidates, Math.min(topK, limitedEvidences.size()));
            if (results == null || results.isEmpty()) {
                return sortAndLimit(limitedEvidences, topK);
            }
            List<RagEvidence> reranked = results.stream()
                    .map(result -> {
                        RagEvidence evidence = byId.get(result.candidate().id());
                        return evidence == null ? null : evidence.withMetadata(withRetrievalMetadata(
                                evidence.metadata(),
                                "candidateId", result.candidate().id(),
                                "retrievalScore", safeScore(evidence.score()),
                                "rerankScore", safeScore(result.score()),
                                "rerankRank", result.rank()
                        ));
                    })
                    .filter(Objects::nonNull)
                    .toList();
            if (reranked.size() >= Math.min(topK, limitedEvidences.size())) {
                return reranked;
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
            log.warn("Rerank 重排序失败，已降级返回原始排序结果", exception);
            return sortAndLimit(evidences, topK);
        }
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
