package com.it.g.aifix.service.ai.rerank;

import java.util.List;
import java.util.stream.IntStream;

public class NoopRerankService implements RerankService {

    @Override
    public List<RerankResult> rerank(String query, List<RerankCandidate> candidates, int topK) {
        if (candidates == null || candidates.isEmpty() || topK <= 0) {
            return List.of();
        }
        int limit = Math.min(topK, candidates.size());
        return IntStream.range(0, limit)
                .mapToObj(index -> {
                    RerankCandidate candidate = candidates.get(index);
                    return new RerankResult(candidate, candidate.score(), index + 1);
                })
                .toList();
    }
}
