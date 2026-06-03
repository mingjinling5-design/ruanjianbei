package com.it.g.aifix.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

@Schema(name = "UnifiedKnowledgeSearchRequest", description = "Unified knowledge search request")
public record UnifiedKnowledgeSearchRequest(
        @NotBlank(message = "query must not be blank")
        @JsonAlias("text")
        @Schema(description = "Search query", example = "spark plug gap 0.8mm")
        String query,

        @Schema(description = "Search mode: vector, keyword, exact, or hybrid", example = "hybrid")
        String mode,

        @Schema(description = "Recall channels: vector, keyword, exact")
        List<String> searchTypes,

        @Schema(description = "Optional device model filter", example = "DX-2025")
        String deviceModel,

        @Schema(description = "Optional document id filters")
        List<Long> documentIds,

        @JsonAlias("documentId")
        @Schema(description = "Optional single document id filter", example = "1")
        Long documentId,

        @Schema(description = "Optional file type filters, for example PDF, WORD, TXT, IMAGE")
        List<String> fileTypes,

        @JsonAlias("fileType")
        @Schema(description = "Optional single file type filter", example = "PDF")
        String fileType,

        @Schema(description = "Optional source type filters, currently the first item is used")
        List<String> sourceTypes,

        @JsonAlias("sourceType")
        @Schema(description = "Optional single source extraction type", example = "PDF_NATIVE_TEXT")
        String sourceType,

        @Schema(description = "Maximum merged result count", example = "10")
        Integer topK,

        @Schema(description = "Optional image evidence topK. Defaults to topK")
        Integer imageTopK,

        @Schema(description = "Whether to return structured highlights", example = "true")
        Boolean withHighlights
) {
    public List<Long> effectiveDocumentIds() {
        LinkedHashSet<Long> values = new LinkedHashSet<>();
        if (documentId != null && documentId > 0) {
            values.add(documentId);
        }
        if (documentIds != null) {
            for (Long value : documentIds) {
                if (value != null && value > 0) {
                    values.add(value);
                }
            }
        }
        return List.copyOf(values);
    }

    public List<String> effectiveFileTypes() {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        addNormalizedFileType(values, fileType);
        if (fileTypes != null) {
            for (String value : fileTypes) {
                addNormalizedFileType(values, value);
            }
        }
        return List.copyOf(values);
    }

    public String effectiveSourceType() {
        String single = blankToNull(sourceType);
        if (single != null) {
            return single;
        }
        if (sourceTypes == null || sourceTypes.isEmpty()) {
            return null;
        }
        for (String value : sourceTypes) {
            String normalized = blankToNull(value);
            if (normalized != null) {
                return normalized;
            }
        }
        return null;
    }

    public boolean highlightsEnabled() {
        return Boolean.TRUE.equals(withHighlights);
    }

    public int normalizedTopK() {
        if (topK == null || topK <= 0) {
            return 10;
        }
        return Math.min(topK, 20);
    }

    public int normalizedImageTopK() {
        if (imageTopK == null || imageTopK <= 0) {
            return normalizedTopK();
        }
        return Math.min(imageTopK, 20);
    }

    private static void addNormalizedFileType(LinkedHashSet<String> target, String value) {
        String normalized = blankToNull(value);
        if (normalized != null) {
            target.add(normalized.toUpperCase(Locale.ROOT));
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
