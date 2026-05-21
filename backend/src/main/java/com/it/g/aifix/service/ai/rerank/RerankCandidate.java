package com.it.g.aifix.service.ai.rerank;

public record RerankCandidate(
        String id,
        String text,
        Double score
) {
}
