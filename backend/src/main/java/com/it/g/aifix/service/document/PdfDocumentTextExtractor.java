package com.it.g.aifix.service.document;

import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.entity.KnowledgeDocument;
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
        if (sourcePath == null || !Files.exists(sourcePath)) {
            return "";
        }
        try (PDDocument pdf = Loader.loadPDF(sourcePath.toFile())) {
            String nativeText = extractNativeText(pdf);
            if (meaningfulLength(nativeText) >= MIN_NATIVE_TEXT_CHARS) {
                return nativeText;
            }
            return extractOcrText(pdf);
        }
    }

    private String extractNativeText(PDDocument pdf) throws Exception {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        return normalize(stripper.getText(pdf));
    }

    private String extractOcrText(PDDocument pdf) throws Exception {
        PDFRenderer renderer = new PDFRenderer(pdf);
        int pageCount = pdf.getNumberOfPages();
        int pagesToProcess = maxOcrPages <= 0 ? pageCount : Math.min(pageCount, maxOcrPages);
        List<String> pageTexts = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (int pageIndex = 0; pageIndex < pagesToProcess; pageIndex++) {
            int pageNo = pageIndex + 1;
            try {
                BufferedImage image = renderer.renderImageWithDPI(pageIndex, OCR_DPI, ImageType.RGB);
                String ocrText = ocrService.extractText(toPngDataUrl(image), OCR_PROMPT);
                if (ocrText != null && !ocrText.isBlank()) {
                    pageTexts.add("[OCR Page " + pageNo + "]\n" + ocrText.strip());
                } else {
                    errors.add("page " + pageNo + ": empty OCR text");
                }
            } catch (Exception exception) {
                String message = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
                errors.add("page " + pageNo + ": " + message);
                log.warn("OCR failed for PDF page {}", pageNo, exception);
            }
        }

        if (pageTexts.isEmpty()) {
            throw new IllegalStateException("PDF native text is empty and OCR failed: " + String.join("; ", errors));
        }
        if (!errors.isEmpty()) {
            log.warn("PDF OCR finished with partial page failures: {}", String.join("; ", errors));
        }
        return String.join("\n\n", pageTexts);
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
