package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Service
public class TxtDocumentTextExtractor implements DocumentTextExtractor {

    @Override
    public boolean supports(KnowledgeDocument document, Path sourcePath) {
        return document != null && "TXT".equalsIgnoreCase(document.getFileType());
    }

    @Override
    public String extractText(KnowledgeDocument document, Path sourcePath) throws Exception {
        return Files.readString(sourcePath, StandardCharsets.UTF_8);
    }

    @Override
    public ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) throws Exception {
        String text = extractText(document, sourcePath);
        long length = text == null ? 0L : text.length();
        return new ExtractedDocumentText(List.of(new ParsedDocumentSegment(
                text,
                null,
                null,
                null,
                "TXT_TEXT",
                parserName(),
                0L,
                length,
                null,
                null,
                null,
                "text-0-" + length,
                null,
                null,
                Map.of("charset", StandardCharsets.UTF_8.name(), "globalOffset", Map.of("start", 0L, "end", length))
        )));
    }
}
