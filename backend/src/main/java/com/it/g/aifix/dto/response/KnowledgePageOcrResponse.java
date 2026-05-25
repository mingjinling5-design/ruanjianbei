package com.it.g.aifix.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(name = "KnowledgePageOcrResponse", description = "Page-level OCR and bbox metadata for viewer")
public record KnowledgePageOcrResponse(
        @Schema(description = "Knowledge document id", example = "1")
        Long documentId,

        @Schema(description = "Knowledge document title")
        String title,

        @Schema(description = "Original file type", example = "PDF")
        String fileType,

        @Schema(description = "Page number", example = "23")
        Integer pageNumber,

        @Schema(description = "Authenticated source file URL")
        String sourceUrl,

        @Schema(description = "Frontend viewer URL")
        String viewerUrl,

        @Schema(description = "Text chunks on this page")
        List<PageTextBlock> textBlocks,

        @Schema(description = "OCR or parser bbox highlights on this page")
        List<PageHighlight> highlights,

        @Schema(description = "Image assets extracted from this page")
        List<KnowledgeDocumentImageResponse> images
) {
    @Schema(name = "PageTextBlock", description = "One chunk or OCR text block on a page")
    public record PageTextBlock(
            Long chunkId,
            Integer chunkIndex,
            String sourceType,
            String text,
            String sectionTitle,
            Long pageTextStartOffset,
            Long pageTextEndOffset,
            Object bbox,
            String anchor,
            String viewerUrl,
            String ocrProvider,
            BigDecimal ocrConfidence
    ) {
    }

    @Schema(name = "PageHighlight", description = "One bbox highlight on a page")
    public record PageHighlight(
            Long chunkId,
            Long imageId,
            String text,
            Object bbox,
            String sourceType,
            String ocrProvider,
            BigDecimal ocrConfidence
    ) {
    }
}
