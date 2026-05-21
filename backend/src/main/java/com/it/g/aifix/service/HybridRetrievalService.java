package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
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
import com.it.g.aifix.service.vector.VectorSearchResult;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class HybridRetrievalService {

    private static final int DEFAULT_TEXT_TOP_K = 5;
    private static final int DEFAULT_IMAGE_TOP_K = 3;
    private static final int MAX_TOP_K = 20;
    private static final int MAX_RERANK_CANDIDATES = 20;

    private final EmbeddingModelService embeddingModelService;
    private final VectorStoreService vectorStoreService;
    private final ImageVectorStoreService imageVectorStoreService;
    private final RerankService rerankService;
    private final KeywordSearchService keywordSearchService;
    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeDocumentChunkMapper chunkMapper;
    private final KnowledgeDocumentImageMapper imageMapper;
    private final ObjectMapper objectMapper;

    public HybridRetrievalService(
            EmbeddingModelService embeddingModelService,
            VectorStoreService vectorStoreService,
            ImageVectorStoreService imageVectorStoreService,
            RerankService rerankService,
            KeywordSearchService keywordSearchService,
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper,
            ObjectMapper objectMapper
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
    }

    public HybridRetrievalResponse retrieve(String queryText, Long deviceId, Integer textTopK, Integer imageTopK) {
        String query = queryText == null ? "" : queryText.strip();
        if (query.isBlank()) {
            return empty(query);
        }

        int textLimit = normalizeLimit(textTopK, DEFAULT_TEXT_TOP_K);
        int imageLimit = normalizeLimit(imageTopK, DEFAULT_IMAGE_TOP_K);
        List<VectorSearchResult> textResults = List.of();
        List<ImageVectorSearchResult> imageResults = List.of();

        try {
            List<Double> queryVector = embeddingModelService.embedText(query);
            textResults = safeTextVectorSearch(queryVector, deviceId, textLimit);
            imageResults = safeImageVectorSearch(queryVector, deviceId, imageLimit);
        } catch (Exception exception) {
            textResults = safeTextFallbackSearch(query, deviceId, textLimit);
        }

        if (textResults.isEmpty()) {
            textResults = safeTextFallbackSearch(query, deviceId, textLimit);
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

        double keywordWeight = keywordSearchService.hasExactMatchSignal(query) ? 0.45D : 0.30D;
        double vectorWeight = 1.0D - keywordWeight;
        List<RagEvidence> fusedTextEvidences = fuseEvidence(
                textEvidences,
                safeKeywordTextSearch(query, deviceId, textLimit),
                vectorWeight,
                keywordWeight,
                textLimit
        );
        List<RagEvidence> fusedImageEvidences = fuseEvidence(
                imageEvidences,
                safeKeywordImageSearch(query, deviceId, imageLimit),
                vectorWeight,
                keywordWeight,
                imageLimit
        );

        List<RagEvidence> merged = rerank(
                query,
                mergeAndSort(fusedTextEvidences, fusedImageEvidences),
                Math.min(MAX_RERANK_CANDIDATES, textLimit + imageLimit)
        );
        return new HybridRetrievalResponse(
                query,
                fusedTextEvidences,
                fusedImageEvidences,
                merged
        );
    }

    private List<VectorSearchResult> safeTextVectorSearch(List<Double> queryVector, Long deviceId, int topK) {
        try {
            return vectorStoreService.search(queryVector, deviceId, topK);
        } catch (Exception exception) {
            return List.of();
        }
    }

    private List<ImageVectorSearchResult> safeImageVectorSearch(List<Double> queryVector, Long deviceId, int topK) {
        try {
            return imageVectorStoreService.searchByTextEmbedding(queryVector, deviceId, topK);
        } catch (Exception exception) {
            return List.of();
        }
    }

    private List<VectorSearchResult> safeTextFallbackSearch(String query, Long deviceId, int topK) {
        try {
            return vectorStoreService.searchByText(query, deviceId, topK);
        } catch (Exception exception) {
            return List.of();
        }
    }

    private List<RagEvidence> safeKeywordTextSearch(String query, Long deviceId, int topK) {
        try {
            return keywordSearchService.searchTextChunks(query, deviceId, topK);
        } catch (Exception exception) {
            return List.of();
        }
    }

    private List<RagEvidence> safeKeywordImageSearch(String query, Long deviceId, int topK) {
        try {
            return keywordSearchService.searchImageDescriptions(query, deviceId, topK);
        } catch (Exception exception) {
            return List.of();
        }
    }

    private RagEvidence toTextEvidence(VectorSearchResult result, Map<String, Object> metadata) {
        if (result == null || result.documentId() == null || result.chunkId() == null) {
            return null;
        }
        KnowledgeDocument document = documentMapper.selectById(result.documentId());
        KnowledgeDocumentChunk chunk = chunkMapper.selectById(result.chunkId());
        String content = firstNonBlank(result.text(), chunk == null ? null : chunk.getChunkText());
        if (content == null || content.isBlank()) {
            return null;
        }
        return new RagEvidence(
                RagEvidenceType.TEXT,
                result.documentId(),
                result.chunkId(),
                null,
                document == null ? null : document.getTitle(),
                content,
                null,
                null,
                safeScore(result.score()),
                withRetrievalMetadata(metadata, "retrievalScore", safeScore(result.score()))
        );
    }

    private RagEvidence toImageEvidence(ImageVectorSearchResult result, Map<String, Object> metadata) {
        if (result == null || result.documentId() == null || result.imageId() == null) {
            return null;
        }
        KnowledgeDocument document = documentMapper.selectById(result.documentId());
        KnowledgeDocumentImage image = imageMapper.selectById(result.imageId());
        String content = firstNonBlank(
                result.searchableText(),
                result.description(),
                image == null ? null : image.getSearchableText(),
                image == null ? null : image.getDescription()
        );
        Map<String, Object> evidenceMetadata = withRetrievalMetadata(
                metadata,
                "retrievalScore", safeScore(result.score()),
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
        String content = firstNonBlank(image.getSearchableText(), image.getDescription());
        Map<String, Object> evidenceMetadata = withRetrievalMetadata(
                metadata,
                "retrievalScore", safeScore(score) * 0.9D,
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
            double vectorWeight,
            double keywordWeight,
            int limit
    ) {
        Map<String, RagEvidence> byId = new LinkedHashMap<>();
        Map<String, Double> scores = new LinkedHashMap<>();
        addWeightedEvidence(byId, scores, vectorEvidences, vectorWeight);
        addWeightedEvidence(byId, scores, keywordEvidences, keywordWeight);
        return scores.entrySet().stream()
                .map(entry -> {
                    double retrievalScore = Math.min(1.0D, entry.getValue());
                    RagEvidence evidence = byId.get(entry.getKey()).withScore(retrievalScore);
                    return evidence.withMetadata(withRetrievalMetadata(
                            evidence.metadata(),
                            "retrievalScore", retrievalScore,
                            "candidateId", evidenceKey(evidence)
                    ));
                })
                .sorted(Comparator.comparing((RagEvidence evidence) -> safeScore(evidence.score())).reversed())
                .limit(Math.max(0, limit))
                .toList();
    }

    private void addWeightedEvidence(
            Map<String, RagEvidence> byId,
            Map<String, Double> scores,
            List<RagEvidence> evidences,
            double weight
    ) {
        for (RagEvidence evidence : unique(evidences)) {
            String key = evidenceKey(evidence);
            RagEvidence existing = byId.get(key);
            if (existing == null || safeScore(evidence.score()) > safeScore(existing.score())) {
                byId.put(key, evidence);
            }
            scores.merge(key, normalizedScore(evidence.score()) * weight, Double::sum);
        }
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

    private String metadataText(RagEvidence evidence, String key) {
        if (evidence.metadata() == null || evidence.metadata().get(key) == null) {
            return "";
        }
        return String.valueOf(evidence.metadata().get(key));
    }

    private HybridRetrievalResponse empty(String query) {
        return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
    }
}
