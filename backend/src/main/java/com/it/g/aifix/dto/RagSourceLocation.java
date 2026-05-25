package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "RagSourceLocation", description = "Clickable source location for a RAG evidence item")
public record RagSourceLocation(
        @Schema(description = "Knowledge document id", example = "12")
        Long documentId,

        @Schema(description = "Text chunk id", example = "34")
        Long chunkId,

        @Schema(description = "Text chunk index", example = "0")
        Integer chunkIndex,

        @Schema(description = "Image asset id", example = "1")
        Long imageId,

        @Schema(description = "Original source file name")
        String fileName,

        @Schema(description = "Original file type", example = "PDF")
        String fileType,

        @Schema(description = "Source extraction type", example = "PDF_NATIVE_TEXT")
        String sourceType,

        @Schema(description = "Page number in the source file", example = "8")
        Integer pageNumber,

        @Schema(description = "Section title around this evidence")
        String sectionTitle,

        @Schema(description = "Text start offset in the normalized document text")
        Long textStartOffset,

        @Schema(description = "Text end offset in the normalized document text")
        Long textEndOffset,

        @Schema(description = "Bounding box from OCR or parser metadata")
        Object bbox,

        @Schema(description = "Raw source file or image URL")
        String sourceUrl,

        @Schema(description = "URL that the frontend can open to jump to the evidence")
        String viewerUrl
) {
}
