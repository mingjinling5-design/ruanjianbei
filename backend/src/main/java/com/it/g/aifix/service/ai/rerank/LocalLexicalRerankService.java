package com.it.g.aifix.service.ai.rerank;

import com.it.g.aifix.service.QueryPhraseUtil;
import com.it.g.aifix.service.model.LocalHashEmbeddingModelService;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight deterministic reranker used when hosted model access is unavailable.
 *
 * <p>评分采用无符号哈希的 n-gram 重叠率（中文二元/三元 + 拉丁词元），
 * 避免随机符号点积在长中文证据上的抵消噪声，保证“动作+对象”命中的
 * 证据稳定排到前面。</p>
 */
public final class LocalLexicalRerankService implements RerankService {

    private static final double LEXICAL_WEIGHT = 0.85D;
    private static final double RECALL_WEIGHT = 0.15D;
    private static final double NGRAM_MIN_OVERLAP = 0.04D;
    private static final Pattern LATIN_TOKEN = Pattern.compile("[a-z0-9]+(?:[-./_][a-z0-9]+)*");
    private static final Pattern CJK_SEQUENCE = Pattern.compile("[\\p{IsHan}]+");

    @SuppressWarnings("unused")
    private final LocalHashEmbeddingModelService embeddingService;

    public LocalLexicalRerankService(Integer dimensions) {
        this.embeddingService = new LocalHashEmbeddingModelService(dimensions);
    }

    @Override
    public List<RerankResult> rerank(String query, List<RerankCandidate> candidates, int topK) {
        if (query == null || query.isBlank() || candidates == null || candidates.isEmpty() || topK <= 0) {
            return List.of();
        }
        // 只对用户问题本身做词法相似度，设备上下文行（设备型号：…）会稀释动作/对象信号。
        String normalizedQuery = QueryPhraseUtil.normalizeQuestion(query);
        if (normalizedQuery.isBlank()) {
            normalizedQuery = query;
        }
        Map<String, Double> queryFeatures = featureMap(normalizedQuery);
        double queryWeight = totalWeight(queryFeatures);
        if (queryWeight <= 0.0D) {
            return List.of();
        }
        List<ScoredCandidate> scored = new ArrayList<>(candidates.size());
        for (RerankCandidate candidate : candidates) {
            if (candidate == null || candidate.text() == null || candidate.text().isBlank()) {
                continue;
            }
            Map<String, Double> candidateFeatures = featureMap(candidate.text());
            double shared = sharedWeight(queryFeatures, candidateFeatures);
            double overlap = shared / queryWeight;
            // 低重叠时归零，避免噪声把完全无关证据排上来。
            double lexicalScore = overlap < NGRAM_MIN_OVERLAP ? 0.0D : Math.min(1.0D, overlap);
            double recallScore = candidate.score() == null
                    ? 0.0D
                    : Math.max(0.0D, Math.min(1.0D, candidate.score()));
            scored.add(new ScoredCandidate(candidate, LEXICAL_WEIGHT * lexicalScore + RECALL_WEIGHT * recallScore));
        }
        scored.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());

        int limit = Math.min(topK, scored.size());
        List<RerankResult> results = new ArrayList<>(limit);
        for (int index = 0; index < limit; index++) {
            ScoredCandidate current = scored.get(index);
            results.add(new RerankResult(current.candidate(), current.score(), index + 1));
        }
        return List.copyOf(results);
    }

    private Map<String, Double> featureMap(String text) {
        String normalized = normalize(text);
        Map<String, Double> features = new LinkedHashMap<>();
        if (normalized.isBlank()) {
            return features;
        }
        Matcher latinMatcher = LATIN_TOKEN.matcher(normalized);
        while (latinMatcher.find()) {
            String token = latinMatcher.group();
            addFeature(features, "latin:" + token, 1.5D);
            if (token.length() >= 4) {
                for (int index = 0; index <= token.length() - 3; index++) {
                    addFeature(features, "latin3:" + token.substring(index, index + 3), 0.35D);
                }
            }
        }
        Matcher cjkMatcher = CJK_SEQUENCE.matcher(normalized);
        while (cjkMatcher.find()) {
            int[] codePoints = cjkMatcher.group().codePoints().toArray();
            for (int index = 0; index < codePoints.length; index++) {
                addFeature(features, "cjk1:" + codePointSlice(codePoints, index, 1), 0.2D);
                if (index + 1 < codePoints.length) {
                    addFeature(features, "cjk2:" + codePointSlice(codePoints, index, 2), 1.0D);
                }
                if (index + 2 < codePoints.length) {
                    addFeature(features, "cjk3:" + codePointSlice(codePoints, index, 3), 1.25D);
                }
            }
        }
        addFeature(features, "all:" + normalized, 0.25D);
        return features;
    }

    private double sharedWeight(Map<String, Double> queryFeatures, Map<String, Double> candidateFeatures) {
        double shared = 0.0D;
        for (Map.Entry<String, Double> entry : queryFeatures.entrySet()) {
            Double candidateWeight = candidateFeatures.get(entry.getKey());
            if (candidateWeight != null) {
                shared += Math.min(entry.getValue(), candidateWeight);
            }
        }
        return shared;
    }

    private double totalWeight(Map<String, Double> features) {
        double total = 0.0D;
        for (double weight : features.values()) {
            total += weight;
        }
        return total;
    }

    private void addFeature(Map<String, Double> features, String key, double weight) {
        features.merge(key, weight, Double::max);
    }

    private String codePointSlice(int[] codePoints, int start, int length) {
        return new String(codePoints, start, length);
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .strip();
    }

    private record ScoredCandidate(RerankCandidate candidate, double score) {
    }
}
