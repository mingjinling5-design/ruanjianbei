package com.it.g.aifix.service.document;

import java.util.List;

public record ExtractedDocumentText(List<ParsedDocumentSegment> segments) {
    public ExtractedDocumentText {
        segments = segments == null ? List.of() : List.copyOf(segments);
    }

    public String fullText() {
        return segments.stream()
                .map(ParsedDocumentSegment::text)
                .filter(text -> text != null && !text.isBlank())
                .map(String::strip)
                .reduce((left, right) -> left + "\n\n" + right)
                .orElse("");
    }
}
