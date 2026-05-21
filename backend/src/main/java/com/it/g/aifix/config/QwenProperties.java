package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.qwen")
public record QwenProperties(
        String apiKey,
        String baseUrl,
        String chatModel,
        String multimodalModel,
        String visionModel,
        String imageEditModel,
        String embeddingModel,
        String rerankModel,
        String rerankEndpoint,
        Integer timeoutSeconds,
        Integer maxRetries
) {
}
