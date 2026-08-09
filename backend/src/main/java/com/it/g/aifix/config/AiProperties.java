package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.ai")
public record AiProperties(
        String defaultProvider,
        Capability chat,
        Capability embedding,
        Capability vision,
        Capability ocr,
        Capability imageDescription,
        Capability imageEdit,
        Capability rerank,
        Providers providers
) {

    public record Capability(
            String provider,
            String fallbackProvider,
            String model,
            Integer dimensions,
            Integer maxPages,
            String baseUrl
    ) {
    }

    public record Providers(
            QwenProvider qwen,
            OpenAiCompatibleProvider openAiCompatible,
            BaiduOcrProvider baiduOcr,
            OcrSpaceProvider ocrSpace
    ) {
    }

    public record QwenProvider(
            String apiKey,
            String baseUrl,
            Integer timeout,
            Integer maxRetries
    ) {
    }

    public record OpenAiCompatibleProvider(
            String apiKey,
            String baseUrl,
            String model,
            Integer timeout,
            Integer maxRetries
    ) {
        public OpenAiCompatibleProvider(String apiKey, String baseUrl, String model, Integer timeout) {
            this(apiKey, baseUrl, model, timeout, 2);
        }
    }

    public record BaiduOcrProvider(
            String apiKey,
            String secretKey,
            String tokenUrl,
            String endpoint,
            String languageType,
            Boolean detectDirection,
            Integer timeout
    ) {
    }

    public record OcrSpaceProvider(
            String apiKey,
            String endpoint,
            String language,
            Integer engine,
            Integer timeout
    ) {
    }
}
