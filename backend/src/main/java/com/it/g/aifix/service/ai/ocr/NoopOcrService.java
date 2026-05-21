package com.it.g.aifix.service.ai.ocr;

public class NoopOcrService implements OcrService {

    @Override
    public String extractText(String imageUrl, String prompt) {
        return "";
    }
}
