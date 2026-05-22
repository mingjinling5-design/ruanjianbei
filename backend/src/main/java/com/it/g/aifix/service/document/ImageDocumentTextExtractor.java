package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.service.ai.ocr.OcrService;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;

@Service
public class ImageDocumentTextExtractor implements DocumentTextExtractor {

    private static final String OCR_PROMPT = """
            Extract all readable equipment maintenance text, labels, part numbers, model numbers,
            warnings, parameters, and searchable repair clues from this image.
            Return plain searchable text only.
            """;

    private final OcrService ocrService;

    public ImageDocumentTextExtractor(OcrService ocrService) {
        this.ocrService = ocrService;
    }

    @Override
    public boolean supports(KnowledgeDocument document, Path sourcePath) {
        return document != null && "IMAGE".equalsIgnoreCase(document.getFileType());
    }

    @Override
    public String extractText(KnowledgeDocument document, Path sourcePath) throws Exception {
        String text = ocrService.extractText(toDataUrl(sourcePath), OCR_PROMPT);
        return text == null ? "" : text.strip();
    }

    private String toDataUrl(Path sourcePath) throws Exception {
        byte[] bytes = Files.readAllBytes(sourcePath);
        return "data:image/" + imageType(sourcePath) + ";base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private String imageType(Path sourcePath) {
        String fileName = sourcePath == null || sourcePath.getFileName() == null ? "" : sourcePath.getFileName().toString().toLowerCase(Locale.ROOT);
        int index = fileName.lastIndexOf('.');
        String extension = index >= 0 && index < fileName.length() - 1 ? fileName.substring(index + 1) : "png";
        return switch (extension) {
            case "jpg" -> "jpeg";
            case "jpeg", "png", "bmp", "webp" -> extension;
            default -> "png";
        };
    }
}
