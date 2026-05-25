package com.it.g.aifix.service.ai.ocr;

import java.util.Map;

public interface OcrService {

    String extractText(String imageUrl, String prompt);

    default OcrResult extractResult(String imageUrl, String prompt) {
        return new OcrResult(
                extractText(imageUrl, prompt),
                getClass().getSimpleName(),
                null,
                null,
                null,
                Map.of()
        );
    }
}
