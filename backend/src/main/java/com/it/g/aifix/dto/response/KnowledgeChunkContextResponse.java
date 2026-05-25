package com.it.g.aifix.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(name = "KnowledgeChunkContextResponse", description = "Knowledge document chunk context for viewer")
public record KnowledgeChunkContextResponse(
        @Schema(description = "Knowledge document id", example = "1")
        Long documentId,

        @Schema(description = "Knowledge document title")
        String title,

        @Schema(description = "Original file type", example = "PDF")
        String fileType,

        @Schema(description = "Target chunk")
        ChunkContextItem target,

        @Schema(description = "Neighbor chunks including target chunk")
        List<ChunkContextItem> contextChunks,

        @Schema(description = "Images related to the target chunk")
        List<KnowledgeDocumentImageResponse> relatedImages
) {
    @Schema(name = "ChunkContextItem", description = "One chunk in viewer context")
    public record ChunkContextItem(
            Long chunkId,
            Integer chunkIndex,
            String sourceType,
            Integer pageNumber,
            String sectionTitle,
            String text,
            Long textStartOffset,
            Long textEndOffset,
            Long pageTextStartOffset,
            Long pageTextEndOffset,
            Object bbox,
            String sourceUrl,
            String viewerUrl,
            String anchor
    ) {
    }
}
