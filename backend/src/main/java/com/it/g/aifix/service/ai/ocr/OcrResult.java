package com.it.g.aifix.service.ai.ocr;

public record OcrResult(
        String content,
        String provider,
        String model
) {
}
