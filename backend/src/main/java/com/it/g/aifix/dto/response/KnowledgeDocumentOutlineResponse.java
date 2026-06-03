package com.it.g.aifix.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(name = "KnowledgeDocumentOutlineResponse", description = "Knowledge document outline for viewer navigation")
public record KnowledgeDocumentOutlineResponse(
        @Schema(description = "Knowledge document id", example = "1")
        Long documentId,

        @Schema(description = "Knowledge document title")
        String title,

        @Schema(description = "Original file type", example = "PDF")
        String fileType,

        @Schema(description = "Outline items")
        List<OutlineItem> items
) {
    @Schema(name = "OutlineItem", description = "One document outline or navigation anchor")
    public record OutlineItem(
            String type,
            String title,
            Integer pageNumber,
            Long chunkId,
            Integer chunkIndex,
            String anchor,
            String viewerUrl
    ) {
    }
}
