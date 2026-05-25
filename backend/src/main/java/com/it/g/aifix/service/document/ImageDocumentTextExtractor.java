package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.service.ai.ocr.OcrResult;
import com.it.g.aifix.service.ai.ocr.OcrService;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
        return extractDocumentText(document, sourcePath).fullText();
    }

    @Override
    public ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) throws Exception {
        OcrResult result = ocrService.extractResult(toDataUrl(sourcePath), OCR_PROMPT);
        String text = result == null || result.content() == null ? "" : result.content().strip();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("imageType", imageType(sourcePath));
        if (result != null && result.model() != null) {
            metadata.put("ocrModel", result.model());
        }
        if (result != null && result.metadata() != null && !result.metadata().isEmpty()) {
            metadata.put("ocrMetadata", result.metadata());
        }
        long length = text.length();
        return new ExtractedDocumentText(List.of(new ParsedDocumentSegment(
                text,
                null,
                null,
                null,
                "IMAGE_OCR_TEXT",
                "image-ocr",
                0L,
                length,
                null,
                null,
                result == null ? null : result.bboxJson(),
                "image-ocr-0-" + length,
                result == null ? null : result.provider(),
                result == null ? null : result.confidence(),
                metadata
        )));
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
