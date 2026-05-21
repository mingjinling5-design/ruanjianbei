package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;

import java.nio.file.Path;
import java.util.List;

public interface DocumentImageExtractor {

    boolean supports(KnowledgeDocument document);

    List<ExtractedDocumentImage> extractImages(KnowledgeDocument document, Path sourcePath) throws Exception;
}
