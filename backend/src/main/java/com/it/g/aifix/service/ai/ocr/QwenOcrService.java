package com.it.g.aifix.service.ai.ocr;

import com.it.g.aifix.service.model.QwenModelService;

public class QwenOcrService implements OcrService {

    private static final String DEFAULT_PROMPT = "请提取图片中的文字、标记、编号、设备参数、铭牌信息和可检索维修线索。";

    private final QwenModelService qwenModelService;
    private final String model;

    public QwenOcrService(QwenModelService qwenModelService, String model) {
        this.qwenModelService = qwenModelService;
        this.model = model;
    }

    @Override
    public String extractText(String imageUrl, String prompt) {
        return extractResult(imageUrl, prompt).content();
    }

    @Override
    public OcrResult extractResult(String imageUrl, String prompt) {
        String finalPrompt = prompt == null || prompt.isBlank() ? DEFAULT_PROMPT : prompt.strip();
        return new OcrResult(
                qwenModelService.extractTextFromImageWithModel(imageUrl, finalPrompt, model),
                "qwen",
                model
        );
    }
}
