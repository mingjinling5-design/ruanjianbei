package com.it.g.aifix.service.ai.ocr;

import java.math.BigDecimal;
import java.util.Map;

public record OcrResult(
        String content,
        String provider,
        String model,
        BigDecimal confidence,
        String bboxJson,
        Map<String, Object> metadata
) {
    public OcrResult {
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public OcrResult(String content, String provider, String model) {
        this(content, provider, model, null, null, Map.of());
    }
}
