package com.it.g.aifix.service.document;

import java.math.BigDecimal;
import java.util.Map;

public record ParsedDocumentSegment(
        String text,
        Integer pageNumber,
        Integer paragraphIndex,
        String sectionTitle,
        String sourceType,
        String parserName,
        Long textStartOffset,
        Long textEndOffset,
        Long pageTextStartOffset,
        Long pageTextEndOffset,
        String bboxJson,
        String anchor,
        String ocrProvider,
        BigDecimal ocrConfidence,
        Map<String, Object> metadata
) {
    public ParsedDocumentSegment {
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public ParsedDocumentSegment withOffsets(Long startOffset, Long endOffset) {
        return new ParsedDocumentSegment(
                text,
                pageNumber,
                paragraphIndex,
                sectionTitle,
                sourceType,
                parserName,
                startOffset,
                endOffset,
                pageTextStartOffset,
                pageTextEndOffset,
                bboxJson,
                anchor,
                ocrProvider,
                ocrConfidence,
                metadata
        );
    }
}
