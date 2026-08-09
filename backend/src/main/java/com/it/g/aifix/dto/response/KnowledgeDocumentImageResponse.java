package com.it.g.aifix.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(name = "KnowledgeDocumentImageResponse", description = "Knowledge document image asset response")
public record KnowledgeDocumentImageResponse(
        @Schema(description = "Image asset id", example = "1")
        Long id,

        @Schema(description = "Knowledge document id", example = "12")
        Long documentId,

        @Schema(description = "Related text chunk id", example = "34")
        Long chunkId,

        @Schema(description = "Stable image key", example = "doc-12-page-3-img-1")
        String imageKey,

        @Schema(description = "Public image URL", example = "/files/document-images/doc-12/page-3-img-1.png")
        String imageUrl,

        @Schema(description = "Stored image file name", example = "page-3-img-1.png")
        String fileName,

        @Schema(description = "Manual page number", example = "3")
        Integer pageNo,

        @Schema(description = "Image index in page", example = "1")
        Integer imageIndex,

        @Schema(description = "Chapter title")
        String chapterTitle,

        @Schema(description = "Section title")
        String sectionTitle,

        @Schema(description = "Image type", example = "marking diagram")
        String imageType,

        @Schema(description = "Generated image description")
        String description,

        @Schema(description = "Description quality from LLM self assessment", example = "HIGH")
        String descriptionQuality,

        @Schema(description = "Searchable text used by image embedding")
        String searchableText,

        @Schema(description = "Related chunk id JSON array")
        String relatedChunkIdsJson,

        @Schema(description = "Image metadata JSON")
        String metadataJson,

        @Schema(description = "Vector id", example = "img-1")
        String vectorId,

        @Schema(description = "Vector index status", example = "INDEXED")
        String vectorStatus,

        @Schema(description = "Image parse status", example = "PARSED")
        String parseStatus,

        @Schema(description = "Last processing error message")
        String errorMessage,

        @Schema(description = "Created time")
        LocalDateTime createdAt,

        @Schema(description = "Updated time")
        LocalDateTime updatedAt
) {
}
