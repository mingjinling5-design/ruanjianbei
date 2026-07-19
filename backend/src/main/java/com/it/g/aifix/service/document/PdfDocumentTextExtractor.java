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
import java.util.List;
import java.util.Map;

@Service
public class PdfDocumentTextExtractor implements DocumentTextExtractor {

    private static final Logger log = LoggerFactory.getLogger(PdfDocumentTextExtractor.class);
    private static final int MIN_NATIVE_TEXT_CHARS = 20;
    private static final int OCR_DPI = 180;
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
        this.maxOcrPages = configuredMaxPages == null ? 20 : configuredMaxPages;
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
            String nativeText = extractNativeText(pdf);
            if (meaningfulLength(nativeText) >= MIN_NATIVE_TEXT_CHARS) {
                return new ExtractedDocumentText(extractNativeSegments(pdf));
            }
            return new ExtractedDocumentText(extractOcrSegments(pdf));
        }
    }

    private String extractNativeText(PDDocument pdf) throws Exception {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        return normalize(stripper.getText(pdf));
    }

    private List<ParsedDocumentSegment> extractNativeSegments(PDDocument pdf) throws Exception {
        List<ParsedDocumentSegment> segments = new ArrayList<>();
        int pageCount = pdf.getNumberOfPages();
        long globalOffset = 0L;
        for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
            int pageNo = pageIndex + 1;
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setStartPage(pageNo);
            stripper.setEndPage(pageNo);
            String pageText = normalize(stripper.getText(pdf));
            if (!pageText.isBlank()) {
                long startOffset = globalOffset;
                long endOffset = startOffset + pageText.length();
                segments.add(new ParsedDocumentSegment(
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
                ));
                globalOffset = endOffset + 2;
            }
        }
        return segments;
    }

    private List<ParsedDocumentSegment> extractOcrSegments(PDDocument pdf) throws Exception {
        PDFRenderer renderer = new PDFRenderer(pdf);
        int pageCount = pdf.getNumberOfPages();
        int pagesToProcess = maxOcrPages <= 0 ? pageCount : Math.min(pageCount, maxOcrPages);
        List<ParsedDocumentSegment> segments = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        long globalOffset = 0L;

        for (int pageIndex = 0; pageIndex < pagesToProcess; pageIndex++) {
            int pageNo = pageIndex + 1;
            try {
                BufferedImage image = renderer.renderImageWithDPI(pageIndex, OCR_DPI, ImageType.RGB);
                OcrResult ocrResult = ocrService.extractResult(toPngDataUrl(image), OCR_PROMPT);
                String ocrText = ocrResult == null ? "" : ocrResult.content();
                if (ocrText != null && !ocrText.isBlank()) {
                    String segmentText = "[OCR Page " + pageNo + "]\n" + ocrText.strip();
                    long startOffset = globalOffset;
                    long endOffset = startOffset + segmentText.length();
                    Map<String, Object> metadata = new java.util.LinkedHashMap<>();
                    metadata.put("pageIndex", pageIndex);
                    metadata.put("ocrDpi", OCR_DPI);
                    if (ocrResult != null && ocrResult.model() != null) {
                        metadata.put("ocrModel", ocrResult.model());
                    }
                    if (ocrResult != null && ocrResult.metadata() != null && !ocrResult.metadata().isEmpty()) {
                        metadata.put("ocrMetadata", ocrResult.metadata());
                    }
                    segments.add(new ParsedDocumentSegment(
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
                    ));
                    globalOffset = endOffset + 2;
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
        return segments;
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
