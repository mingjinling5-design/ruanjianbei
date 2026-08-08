package com.it.g.aifix.service.document;

import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.service.ai.ocr.OcrResult;
import com.it.g.aifix.service.ai.ocr.OcrService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PdfDocumentTextExtractor implements DocumentTextExtractor {

    private static final Logger log = LoggerFactory.getLogger(PdfDocumentTextExtractor.class);
    private static final int MIN_NATIVE_TEXT_CHARS = 20;
    private static final int OCR_DPI = 180;
    private static final int DEFAULT_MAX_OCR_PAGES = 100;
    private static final String OCR_PROMPT = """
            Extract all readable maintenance-manual text from this page.
            Keep equipment model, part number, warning, torque, clearance, direction, and label text.
            Return plain searchable text only.
            """;

    private final OcrService ocrService;
    private final int maxOcrPages;

    public PdfDocumentTextExtractor(OcrService ocrService, AiProperties aiProperties) {
        this.ocrService = ocrService;
        Integer configuredMaxPages = aiProperties == null || aiProperties.ocr() == null ? null : aiProperties.ocr().maxPages();
        this.maxOcrPages = configuredMaxPages == null || configuredMaxPages <= 0 ? DEFAULT_MAX_OCR_PAGES : configuredMaxPages;
    }

    @Override
    public boolean supports(KnowledgeDocument document, Path sourcePath) {
        return document != null && "PDF".equalsIgnoreCase(document.getFileType());
    }

    @Override
    public String extractText(KnowledgeDocument document, Path sourcePath) throws Exception {
        return extractDocumentText(document, sourcePath).fullText();
    }

    @Override
    public ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) throws Exception {
        if (sourcePath == null || !Files.exists(sourcePath)) {
            return new ExtractedDocumentText(List.of());
        }
        try (PDDocument pdf = Loader.loadPDF(sourcePath.toFile())) {
            return new ExtractedDocumentText(extractPageSegments(pdf));
        }
    }

    /**
     * 页级解析：每页原生文本有效字符 &gt;= MIN_NATIVE_TEXT_CHARS 使用原生文本，
     * 否则对该页单独 OCR；超过 maxOcrPages 上限的缺字页打告警日志并跳过（不静默丢页）。
     */
    private List<ParsedDocumentSegment> extractPageSegments(PDDocument pdf) throws Exception {
        PDFRenderer renderer = new PDFRenderer(pdf);
        int pageCount = pdf.getNumberOfPages();
        List<ParsedDocumentSegment> segments = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Integer> skippedOcrPages = new ArrayList<>();
        int ocrPageCount = 0;
        long globalOffset = 0L;

        for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
            int pageNo = pageIndex + 1;
            String pageNativeText = extractPageNativeText(pdf, pageNo);
            if (meaningfulLength(pageNativeText) >= MIN_NATIVE_TEXT_CHARS) {
                if (!pageNativeText.isBlank()) {
                    ParsedDocumentSegment segment = nativeSegment(pageNativeText, pageNo, pageIndex, globalOffset);
                    segments.add(segment);
                    globalOffset = segment.textEndOffset() + 2;
                }
                continue;
            }

            if (ocrPageCount >= maxOcrPages) {
                skippedOcrPages.add(pageNo);
                continue;
            }
            ocrPageCount++;
            try {
                BufferedImage image = renderer.renderImageWithDPI(pageIndex, OCR_DPI, ImageType.RGB);
                OcrResult ocrResult = ocrService.extractResult(toPngDataUrl(image), OCR_PROMPT);
                String ocrText = ocrResult == null ? "" : ocrResult.content();
                if (ocrText != null && !ocrText.isBlank()) {
                    ParsedDocumentSegment segment = ocrSegment(ocrText, pageNo, pageIndex, ocrResult, globalOffset);
                    segments.add(segment);
                    globalOffset = segment.textEndOffset() + 2;
                } else {
                    errors.add("page " + pageNo + ": empty OCR text");
                }
            } catch (Exception exception) {
                String message = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
                errors.add("page " + pageNo + ": " + message);
                log.warn("OCR failed for PDF page {}: {}", pageNo, message);
                log.debug("OCR failure details for PDF page {}", pageNo, exception);
            }
        }

        if (segments.isEmpty()) {
            throw new IllegalStateException("PDF native text is empty and OCR failed: " + String.join("; ", errors));
        }
        if (!errors.isEmpty()) {
            log.warn("PDF OCR finished with partial page failures: {}", String.join("; ", errors));
        }
        if (!skippedOcrPages.isEmpty()) {
            log.warn("PDF OCR page limit reached: maxOcrPages={}, {} page(s) without native text were skipped: {}",
                    maxOcrPages, skippedOcrPages.size(), skippedOcrPages);
        }
        return segments;
    }

    private String extractPageNativeText(PDDocument pdf, int pageNo) throws Exception {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        stripper.setStartPage(pageNo);
        stripper.setEndPage(pageNo);
        return normalize(stripper.getText(pdf));
    }

    private ParsedDocumentSegment nativeSegment(String pageText, int pageNo, int pageIndex, long globalOffset) {
        long startOffset = globalOffset;
        long endOffset = startOffset + pageText.length();
        return new ParsedDocumentSegment(
                pageText,
                pageNo,
                null,
                null,
                "PDF_NATIVE_TEXT",
                "pdfbox-text-stripper",
                startOffset,
                endOffset,
                0L,
                (long) pageText.length(),
                null,
                "page-" + pageNo + ":text-0-" + pageText.length(),
                null,
                null,
                Map.of("pageIndex", pageIndex)
        );
    }

    private ParsedDocumentSegment ocrSegment(String ocrText, int pageNo, int pageIndex, OcrResult ocrResult, long globalOffset) {
        String segmentText = "[OCR Page " + pageNo + "]\n" + ocrText.strip();
        long startOffset = globalOffset;
        long endOffset = startOffset + segmentText.length();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("pageIndex", pageIndex);
        metadata.put("ocrDpi", OCR_DPI);
        if (ocrResult != null && ocrResult.model() != null) {
            metadata.put("ocrModel", ocrResult.model());
        }
        if (ocrResult != null && ocrResult.metadata() != null && !ocrResult.metadata().isEmpty()) {
            metadata.put("ocrMetadata", ocrResult.metadata());
        }
        return new ParsedDocumentSegment(
                segmentText,
                pageNo,
                null,
                null,
                "PDF_OCR_TEXT",
                "pdfbox-rendered-ocr",
                startOffset,
                endOffset,
                0L,
                (long) segmentText.length(),
                ocrResult == null ? null : ocrResult.bboxJson(),
                "page-" + pageNo + ":ocr-0-" + segmentText.length(),
                ocrResult == null ? null : ocrResult.provider(),
                ocrResult == null ? null : ocrResult.confidence(),
                metadata
        );
    }

    private String toPngDataUrl(BufferedImage image) throws Exception {
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, "png", outputStream)) {
                throw new IllegalStateException("No ImageIO writer found for PNG");
            }
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(outputStream.toByteArray());
        }
    }

    private String normalize(String text) {
        return text == null ? "" : text.replace("\u0000", "").strip();
    }

    private int meaningfulLength(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return text.replaceAll("\\s+", "").length();
    }
}