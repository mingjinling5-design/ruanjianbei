package com.it.g.aifix.dto;

import java.util.List;

public record RagChatResult(
        String answer,
        List<RagEvidence> images,
        HybridRetrievalResponse retrieval
) {
}
