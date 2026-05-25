package com.it.g.aifix.service.document;

import java.math.BigDecimal;
import java.util.Map;

public record DocumentTextSegment(
        String text,
        Integer pageNumber,
        String sectionTitle,
        String sourceType,
        String parserName,
        String ocrProvider,
        BigDecimal ocrConfidence,
        String bboxJson,
        Map<String, Object> metadata
) {
    public DocumentTextSegment {
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public ParsedDocumentSegment toParsedDocumentSegment() {
        return new ParsedDocumentSegment(
                text,
                pageNumber,
                null,
                sectionTitle,
                sourceType,
                parserName,
                null,
                null,
                null,
                null,
                bboxJson,
                null,
                ocrProvider,
                ocrConfidence,
                metadata
        );
    }
}
