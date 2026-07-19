package com.it.g.aifix.service.ai.rerank;

import com.it.g.aifix.service.model.LocalHashEmbeddingModelService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lightweight deterministic reranker used when hosted model access is unavailable. */
public final class LocalLexicalRerankService implements RerankService {

    private static final double LEXICAL_WEIGHT = 0.85D;
    private static final double RECALL_WEIGHT = 0.15D;
    private final LocalHashEmbeddingModelService embeddingService;

    public LocalLexicalRerankService(Integer dimensions) {
        this.embeddingService = new LocalHashEmbeddingModelService(dimensions);
    }

    @Override
    public List<RerankResult> rerank(String query, List<RerankCandidate> candidates, int topK) {
        if (query == null || query.isBlank() || candidates == null || candidates.isEmpty() || topK <= 0) {
            return List.of();
        }
        List<Double> queryVector = embeddingService.embedText(query);
        List<ScoredCandidate> scored = new ArrayList<>(candidates.size());
        for (RerankCandidate candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            List<Double> candidateVector = embeddingService.embedText(candidate.text());
            double lexicalScore = Math.min(1.0D, Math.max(0.0D, dot(queryVector, candidateVector)) * 1.8D);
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

    private double dot(List<Double> left, List<Double> right) {
        int size = Math.min(left.size(), right.size());
        double result = 0.0D;
        for (int index = 0; index < size; index++) {
            result += left.get(index) * right.get(index);
        }
        return result;
    }

    private record ScoredCandidate(RerankCandidate candidate, double score) {
    }
}
