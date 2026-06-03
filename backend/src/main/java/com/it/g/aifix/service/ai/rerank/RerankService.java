package com.it.g.aifix.service.ai.rerank;

import java.util.List;

public interface RerankService {

    List<RerankResult> rerank(String query, List<RerankCandidate> candidates, int topK);
}
