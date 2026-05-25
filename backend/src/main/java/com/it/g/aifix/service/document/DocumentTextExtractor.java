package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public interface DocumentTextExtractor {

    boolean supports(KnowledgeDocument document, Path sourcePath);

    String extractText(KnowledgeDocument document, Path sourcePath) throws Exception;

    default ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) throws Exception {
        String text = extractText(document, sourcePath);
        long length = text == null ? 0L : text.length();
        return new ExtractedDocumentText(List.of(new ParsedDocumentSegment(
                text,
                null,
                null,
                null,
                defaultSourceType(document),
                parserName(),
                0L,
                length,
                null,
                null,
                null,
                "text-0-" + length,
                null,
                null,
                Map.of("globalOffset", Map.of("start", 0L, "end", length))
        )));
    }

    default String parserName() {
        return getClass().getSimpleName();
    }

    default String defaultSourceType(KnowledgeDocument document) {
        String fileType = document == null ? "" : document.getFileType();
        if (fileType == null || fileType.isBlank()) {
            return "DOCUMENT_TEXT";
        }
        return fileType.strip().toUpperCase(Locale.ROOT) + "_TEXT";
    }
}
