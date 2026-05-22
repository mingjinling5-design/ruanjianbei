package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

@Service
public class WordDocumentTextExtractor implements DocumentTextExtractor {

    @Override
    public boolean supports(KnowledgeDocument document, Path sourcePath) {
        return document != null && "WORD".equalsIgnoreCase(document.getFileType());
    }

    @Override
    public String extractText(KnowledgeDocument document, Path sourcePath) throws Exception {
        String extension = extension(document == null ? null : document.getFileName());
        if (".doc".equals(extension)) {
            return extractDoc(sourcePath);
        }
        return extractDocx(sourcePath);
    }

    private String extractDocx(Path sourcePath) throws Exception {
        try (InputStream inputStream = Files.newInputStream(sourcePath);
             XWPFDocument document = new XWPFDocument(inputStream);
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return normalize(extractor.getText());
        }
    }

    private String extractDoc(Path sourcePath) throws Exception {
        try (InputStream inputStream = Files.newInputStream(sourcePath);
             HWPFDocument document = new HWPFDocument(inputStream);
             WordExtractor extractor = new WordExtractor(document)) {
            return normalize(extractor.getText());
        }
    }

    private String extension(String fileName) {
        String normalized = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        int index = normalized.lastIndexOf('.');
        return index >= 0 ? normalized.substring(index) : "";
    }

    private String normalize(String text) {
        return text == null ? "" : text.replace("\u0000", "").strip();
    }
}
