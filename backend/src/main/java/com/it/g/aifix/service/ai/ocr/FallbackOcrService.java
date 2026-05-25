package com.it.g.aifix.service.ai.ocr;

import com.it.g.aifix.common.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FallbackOcrService implements OcrService {

    private static final Logger log = LoggerFactory.getLogger(FallbackOcrService.class);

    private final OcrService primary;
    private final String primaryName;
    private final OcrService fallback;
    private final String fallbackName;

    public FallbackOcrService(OcrService primary, String primaryName, OcrService fallback, String fallbackName) {
        this.primary = primary == null ? new NoopOcrService() : primary;
        this.primaryName = primaryName == null || primaryName.isBlank() ? "primary" : primaryName;
        this.fallback = fallback == null ? new NoopOcrService() : fallback;
        this.fallbackName = fallbackName == null || fallbackName.isBlank() ? "fallback" : fallbackName;
    }

    @Override
    public String extractText(String imageUrl, String prompt) {
        return extractResult(imageUrl, prompt).content();
    }

    @Override
    public OcrResult extractResult(String imageUrl, String prompt) {
        Exception primaryException = null;
        try {
            OcrResult result = primary.extractResult(imageUrl, prompt);
            if (result != null && result.content() != null && !result.content().isBlank()) {
                return result;
            }
            primaryException = new BusinessException(500, primaryName + " OCR returned empty text");
        } catch (Exception exception) {
            primaryException = exception;
            log.warn("{} OCR failed, trying {}", primaryName, fallbackName, exception);
        }

        try {
            OcrResult result = fallback.extractResult(imageUrl, prompt);
            if (result != null && result.content() != null && !result.content().isBlank()) {
                return result;
            }
            throw new BusinessException(500, fallbackName + " OCR returned empty text");
        } catch (Exception fallbackException) {
            String message = "OCR failed. primary=" + primaryName + ": " + message(primaryException)
                    + "; fallback=" + fallbackName + ": " + message(fallbackException);
            throw new BusinessException(500, message);
        }
    }

    private String message(Exception exception) {
        if (exception == null) {
            return "not attempted";
        }
        return exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
    }
}
