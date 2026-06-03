package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class WordDocumentTextExtractor implements DocumentTextExtractor {

    @Override
    public boolean supports(KnowledgeDocument document, Path sourcePath) {
        return document != null && "WORD".equalsIgnoreCase(document.getFileType());
    }

    @Override
    public String extractText(KnowledgeDocument document, Path sourcePath) throws Exception {
        return extractDocumentText(document, sourcePath).fullText();
    }

    @Override
    public ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) throws Exception {
        String extension = extension(document == null ? null : document.getFileName());
        if (".doc".equals(extension)) {
            return new ExtractedDocumentText(extractDocSegments(sourcePath));
        }
        return new ExtractedDocumentText(extractDocxSegments(sourcePath));
    }

    private List<ParsedDocumentSegment> extractDocxSegments(Path sourcePath) throws Exception {
        try (InputStream inputStream = Files.newInputStream(sourcePath);
             XWPFDocument document = new XWPFDocument(inputStream);
             XWPFWordExtractor ignored = new XWPFWordExtractor(document)) {
            List<ParagraphDraft> paragraphs = new ArrayList<>();
            List<XWPFParagraph> sourceParagraphs = document.getParagraphs();
            for (int index = 0; index < sourceParagraphs.size(); index++) {
                XWPFParagraph paragraph = sourceParagraphs.get(index);
                String text = normalize(paragraph.getText());
                if (!text.isBlank()) {
                    Map<String, Object> metadata = new LinkedHashMap<>();
                    metadata.put("paragraphIndex", index);
                    if (paragraph.getStyle() != null) {
                        metadata.put("style", paragraph.getStyle());
                    }
                    paragraphs.add(new ParagraphDraft(index, text, paragraph.getStyle(), metadata));
                }
            }
            return toSegments(paragraphs, "DOCX_TEXT", "poi-xwpf-paragraph");
        }
    }

    private List<ParsedDocumentSegment> extractDocSegments(Path sourcePath) throws Exception {
        try (InputStream inputStream = Files.newInputStream(sourcePath);
             HWPFDocument document = new HWPFDocument(inputStream);
             WordExtractor extractor = new WordExtractor(document)) {
            String[] paragraphTexts = extractor.getParagraphText();
            List<ParagraphDraft> paragraphs = new ArrayList<>();
            for (int index = 0; index < paragraphTexts.length; index++) {
                String text = normalize(paragraphTexts[index]);
                if (!text.isBlank()) {
                    paragraphs.add(new ParagraphDraft(
                            index,
                            text,
                            null,
                            Map.of("paragraphIndex", index)
                    ));
                }
            }
            return toSegments(paragraphs, "DOC_TEXT", "poi-hwpf-paragraph");
        }
    }

    private List<ParsedDocumentSegment> toSegments(List<ParagraphDraft> paragraphs, String sourceType, String parserName) {
        List<ParsedDocumentSegment> segments = new ArrayList<>();
        long globalOffset = 0L;
        for (ParagraphDraft paragraph : paragraphs) {
            long startOffset = globalOffset;
            long endOffset = startOffset + paragraph.text().length();
            String sectionTitle = sectionTitle(paragraph.text(), paragraph.style());
            Map<String, Object> metadata = new LinkedHashMap<>(paragraph.metadata());
            metadata.put("globalOffset", Map.of("start", startOffset, "end", endOffset));
            segments.add(new ParsedDocumentSegment(
                    paragraph.text(),
                    null,
                    paragraph.index(),
                    sectionTitle,
                    sourceType,
                    parserName,
                    startOffset,
                    endOffset,
                    null,
                    null,
                    null,
                    "paragraph-" + paragraph.index(),
                    null,
                    null,
                    metadata
            ));
            globalOffset = endOffset + 2;
        }
        return segments;
    }

    private String sectionTitle(String text, String style) {
        if (style != null && style.toLowerCase(Locale.ROOT).contains("heading")) {
            return text;
        }
        if (text != null && text.length() <= 80 && text.matches("^\\s*(\\d+(\\.\\d+)*[\\.、)]\\s*)?.{2,80}\\s*$")) {
            return text;
        }
        return null;
    }

    private String extension(String fileName) {
        String normalized = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        int index = normalized.lastIndexOf('.');
        return index >= 0 ? normalized.substring(index) : "";
    }

    private String normalize(String text) {
        return text == null ? "" : text.replace("\u0000", "").strip();
    }

    private record ParagraphDraft(Integer index, String text, String style, Map<String, Object> metadata) {
    }
}
