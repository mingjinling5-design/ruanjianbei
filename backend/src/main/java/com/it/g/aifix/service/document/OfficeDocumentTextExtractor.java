package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;
import org.apache.poi.hslf.usermodel.HSLFShape;
import org.apache.poi.hslf.usermodel.HSLFSlide;
import org.apache.poi.hslf.usermodel.HSLFSlideShow;
import org.apache.poi.hslf.usermodel.HSLFTextShape;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xslf.usermodel.XSLFShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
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
public class OfficeDocumentTextExtractor implements DocumentTextExtractor {

    @Override
    public boolean supports(KnowledgeDocument document, Path sourcePath) {
        String fileType = document == null ? "" : String.valueOf(document.getFileType());
        String extension = extension(document == null ? null : document.getFileName());
        return fileType.equalsIgnoreCase("SPREADSHEET")
                || fileType.equalsIgnoreCase("PRESENTATION")
                || List.of(".xls", ".xlsx", ".ppt", ".pptx").contains(extension);
    }

    @Override
    public String extractText(KnowledgeDocument document, Path sourcePath) throws Exception {
        return extractDocumentText(document, sourcePath).fullText();
    }

    @Override
    public ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) throws Exception {
        String extension = extension(document == null ? null : document.getFileName());
        String fileType = document == null ? "" : String.valueOf(document.getFileType()).toUpperCase(Locale.ROOT);
        if (fileType.equals("PRESENTATION") || List.of(".ppt", ".pptx").contains(extension)) {
            return new ExtractedDocumentText(extension.equals(".ppt") ? extractPpt(sourcePath) : extractPptx(sourcePath));
        }
        return new ExtractedDocumentText(extractSpreadsheet(sourcePath));
    }

    private List<ParsedDocumentSegment> extractSpreadsheet(Path sourcePath) throws Exception {
        List<SourceLine> lines = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (InputStream inputStream = Files.newInputStream(sourcePath);
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            for (Sheet sheet : workbook) {
                for (Row row : sheet) {
                    List<String> cells = new ArrayList<>();
                    for (Cell cell : row) {
                        cells.add(formatter.formatCellValue(cell).strip());
                    }
                    while (!cells.isEmpty() && cells.get(cells.size() - 1).isBlank()) {
                        cells.remove(cells.size() - 1);
                    }
                    String text = String.join("\t", cells).strip();
                    if (!text.isBlank()) {
                        lines.add(new SourceLine(text, null, sheet.getSheetName(), Map.of(
                                "sheetName", sheet.getSheetName(),
                                "rowIndex", row.getRowNum()
                        )));
                    }
                }
            }
        }
        return toSegments(lines, "SPREADSHEET_TEXT", "poi-spreadsheet-row");
    }

    private List<ParsedDocumentSegment> extractPptx(Path sourcePath) throws Exception {
        List<SourceLine> lines = new ArrayList<>();
        try (InputStream inputStream = Files.newInputStream(sourcePath);
             XMLSlideShow presentation = new XMLSlideShow(inputStream)) {
            int slideIndex = 0;
            for (XSLFSlide slide : presentation.getSlides()) {
                List<String> texts = new ArrayList<>();
                for (XSLFShape shape : slide.getShapes()) {
                    if (shape instanceof XSLFTextShape textShape && !textShape.getText().isBlank()) {
                        texts.add(textShape.getText().strip());
                    }
                }
                if (!texts.isEmpty()) {
                    lines.add(new SourceLine(
                            String.join(System.lineSeparator(), texts),
                            slideIndex + 1,
                            "第" + (slideIndex + 1) + "页",
                            Map.of("slideIndex", slideIndex)
                    ));
                }
                slideIndex++;
            }
        }
        return toSegments(lines, "PRESENTATION_TEXT", "poi-xslf-slide");
    }

    private List<ParsedDocumentSegment> extractPpt(Path sourcePath) throws Exception {
        List<SourceLine> lines = new ArrayList<>();
        try (InputStream inputStream = Files.newInputStream(sourcePath);
             HSLFSlideShow presentation = new HSLFSlideShow(inputStream)) {
            int slideIndex = 0;
            for (HSLFSlide slide : presentation.getSlides()) {
                List<String> texts = new ArrayList<>();
                for (HSLFShape shape : slide.getShapes()) {
                    if (shape instanceof HSLFTextShape textShape && !textShape.getText().isBlank()) {
                        texts.add(textShape.getText().strip());
                    }
                }
                if (!texts.isEmpty()) {
                    lines.add(new SourceLine(
                            String.join(System.lineSeparator(), texts),
                            slideIndex + 1,
                            "第" + (slideIndex + 1) + "页",
                            Map.of("slideIndex", slideIndex)
                    ));
                }
                slideIndex++;
            }
        }
        return toSegments(lines, "PRESENTATION_TEXT", "poi-hslf-slide");
    }

    private List<ParsedDocumentSegment> toSegments(List<SourceLine> lines, String sourceType, String parserName) {
        List<ParsedDocumentSegment> segments = new ArrayList<>();
        long globalOffset = 0L;
        for (int index = 0; index < lines.size(); index++) {
            SourceLine line = lines.get(index);
            long startOffset = globalOffset;
            long endOffset = startOffset + line.text().length();
            Map<String, Object> metadata = new LinkedHashMap<>(line.metadata());
            metadata.put("globalOffset", Map.of("start", startOffset, "end", endOffset));
            segments.add(new ParsedDocumentSegment(
                    line.text(),
                    line.pageNumber(),
                    index,
                    line.sectionTitle(),
                    sourceType,
                    parserName,
                    startOffset,
                    endOffset,
                    null,
                    null,
                    null,
                    "office-" + index,
                    null,
                    null,
                    metadata
            ));
            globalOffset = endOffset + 2;
        }
        return segments;
    }

    private String extension(String fileName) {
        String normalized = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        int index = normalized.lastIndexOf('.');
        return index >= 0 ? normalized.substring(index) : "";
    }

    private record SourceLine(
            String text,
            Integer pageNumber,
            String sectionTitle,
            Map<String, Object> metadata
    ) {
    }
}
