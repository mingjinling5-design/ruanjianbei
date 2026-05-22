package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;

import java.nio.file.Path;

public interface DocumentTextExtractor {

    boolean supports(KnowledgeDocument document, Path sourcePath);

    String extractText(KnowledgeDocument document, Path sourcePath) throws Exception;
}
