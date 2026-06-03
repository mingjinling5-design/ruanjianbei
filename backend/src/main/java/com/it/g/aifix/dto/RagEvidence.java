package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

@Schema(name = "RagEvidence", description = "RAG evidence item from text chunk or image asset")
public record RagEvidence(
        @Schema(description = "Evidence type", example = "IMAGE")
        RagEvidenceType evidenceType,

        @Schema(description = "Knowledge document id", example = "12")
        Long documentId,

        @Schema(description = "Text chunk id", example = "34")
        Long chunkId,

        @Schema(description = "Image asset id", example = "1")
        Long imageId,

        @Schema(description = "Knowledge document title")
        String title,

        @Schema(description = "Text content or image description")
        String content,

        @Schema(description = "Image URL, available when evidence type is IMAGE")
        String imageUrl,

        @Schema(description = "Manual page number")
        Integer pageNo,

        @Schema(description = "Retrieval fusion score")
        Double score,

        @Schema(description = "Clickable source location for frontend viewer")
        RagSourceLocation sourceLocation,

        @Schema(description = "Retrieval metadata, including retrievalScore and optional rerankScore")
        Map<String, Object> metadata
) {
    public RagEvidence(
            RagEvidenceType evidenceType,
            Long documentId,
            Long chunkId,
            Long imageId,
            String title,
            String content,
            String imageUrl,
            Integer pageNo,
            Double score,
            Map<String, Object> metadata
    ) {
        this(evidenceType, documentId, chunkId, imageId, title, content, imageUrl, pageNo, score, null, metadata);
    }

    public RagEvidence withScore(Double newScore) {
        return new RagEvidence(
                evidenceType,
                documentId,
                chunkId,
                imageId,
                title,
                content,
                imageUrl,
                pageNo,
                newScore,
                sourceLocation,
                metadata
        );
    }

    public RagEvidence withMetadata(Map<String, Object> newMetadata) {
        return new RagEvidence(
                evidenceType,
                documentId,
                chunkId,
                imageId,
                title,
                content,
                imageUrl,
                pageNo,
                score,
                sourceLocation,
                newMetadata
        );
    }

    public RagEvidence withSourceLocation(RagSourceLocation newSourceLocation) {
        return new RagEvidence(
                evidenceType,
                documentId,
                chunkId,
                imageId,
                title,
                content,
                imageUrl,
                pageNo,
                score,
                newSourceLocation,
                metadata
        );
    }
}
