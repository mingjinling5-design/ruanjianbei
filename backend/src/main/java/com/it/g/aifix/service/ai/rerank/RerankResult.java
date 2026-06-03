package com.it.g.aifix.service.ai.rerank;

public record RerankResult(
        RerankCandidate candidate,
        Double score,
        Integer rank
) {
}
