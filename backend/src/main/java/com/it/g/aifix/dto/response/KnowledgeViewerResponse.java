package com.it.g.aifix.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

@Schema(name = "KnowledgeViewerResponse", description = "Knowledge document viewer metadata")
public record KnowledgeViewerResponse(
        @Schema(description = "Knowledge document id", example = "1")
        Long documentId,

        @Schema(description = "Knowledge document title")
        String title,

        @Schema(description = "Original file name")
        String fileName,

        @Schema(description = "Original file type", example = "PDF")
        String fileType,

        @Schema(description = "Document parse status", example = "PARSED")
        String parseStatus,

        @Schema(description = "Document vector status", example = "INDEXED")
        String vectorStatus,

        @Schema(description = "Original stored public file URL")
        String originalFileUrl,

        @Schema(description = "Authenticated source file URL for the viewer")
        String sourceUrl,

        @Schema(description = "Frontend viewer URL")
        String viewerUrl,

        @Schema(description = "Default page number when available")
        Integer defaultPageNumber,

        @Schema(description = "Default chunk id when available")
        Long defaultChunkId,

        @Schema(description = "Viewer feature flags")
        Map<String, Boolean> capabilities
) {
}
