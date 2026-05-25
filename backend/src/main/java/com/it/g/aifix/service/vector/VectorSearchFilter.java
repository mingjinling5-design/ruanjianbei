package com.it.g.aifix.service.vector;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public record VectorSearchFilter(
        Long deviceId,
        Long documentId,
        String fileType,
        String sourceType,
        List<Long> documentIds,
        List<String> fileTypes
) {
    public VectorSearchFilter {
        documentIds = normalizeDocumentIds(documentId, documentIds);
        fileTypes = normalizeFileTypes(fileType, fileTypes);
        documentId = documentId == null && !documentIds.isEmpty() ? documentIds.get(0) : documentId;
        fileType = blankToNull(fileType);
        fileType = fileType == null && !fileTypes.isEmpty() ? fileTypes.get(0) : normalizeFileType(fileType);
        sourceType = blankToNull(sourceType);
    }

    public VectorSearchFilter(Long deviceId, Long documentId, String fileType, String sourceType) {
        this(deviceId, documentId, fileType, sourceType, List.of(), List.of());
    }

    public static VectorSearchFilter device(Long deviceId) {
        return new VectorSearchFilter(deviceId, null, null, null);
    }

    public static VectorSearchFilter of(
            Long deviceId,
            List<Long> documentIds,
            List<String> fileTypes,
            String sourceType
    ) {
        return new VectorSearchFilter(deviceId, null, null, sourceType, documentIds, fileTypes);
    }

    public List<Long> effectiveDocumentIds() {
        return documentIds;
    }

    public List<String> effectiveFileTypes() {
        return fileTypes;
    }

    private static List<Long> normalizeDocumentIds(Long documentId, List<Long> documentIds) {
        LinkedHashSet<Long> values = new LinkedHashSet<>();
        if (documentId != null) {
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

    private static List<String> normalizeFileTypes(String fileType, List<String> fileTypes) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        String normalizedSingle = normalizeFileType(fileType);
        if (normalizedSingle != null) {
            values.add(normalizedSingle);
        }
        if (fileTypes != null) {
            for (String value : fileTypes) {
                String normalized = normalizeFileType(value);
                if (normalized != null) {
                    values.add(normalized);
                }
            }
        }
        return List.copyOf(values);
    }

    private static String normalizeFileType(String value) {
        String text = blankToNull(value);
        return text == null ? null : text.toUpperCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
