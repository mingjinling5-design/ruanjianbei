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
            String model,
            Integer dimensions
    ) {
    }

    public record Providers(
            QwenProvider qwen
    ) {
    }

    public record QwenProvider(
            String apiKey,
            String baseUrl,
            Integer timeout,
            Integer maxRetries
    ) {
    }
}
