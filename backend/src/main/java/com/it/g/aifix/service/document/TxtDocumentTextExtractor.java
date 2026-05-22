package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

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
}
