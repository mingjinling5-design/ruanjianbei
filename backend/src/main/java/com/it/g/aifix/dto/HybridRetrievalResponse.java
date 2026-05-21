package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(name = "HybridRetrievalResponse", description = "Hybrid text-image RAG retrieval result")
public record HybridRetrievalResponse(
        @Schema(description = "Final query text used for retrieval")
        String queryText,

        @Schema(description = "Text chunk evidences")
        List<RagEvidence> textEvidences,

        @Schema(description = "Image description evidences")
        List<RagEvidence> imageEvidences,

        @Schema(description = "Merged and reranked evidences")
        List<RagEvidence> mergedEvidences
) {
    public boolean hasEvidence() {
        return mergedEvidences != null && !mergedEvidences.isEmpty();
    }
}
