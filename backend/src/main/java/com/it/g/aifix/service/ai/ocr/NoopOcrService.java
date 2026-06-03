package com.it.g.aifix.service.ai.ocr;

import com.it.g.aifix.common.BusinessException;

public class NoopOcrService implements OcrService {

    @Override
    public String extractText(String imageUrl, String prompt) {
        throw new BusinessException(500, "OCR is disabled or not configured");
    }
}
