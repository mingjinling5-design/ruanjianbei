package com.it.g.aifix.config;

import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.ai.image.NoopImageDescriptionService;
import com.it.g.aifix.service.ai.image.QwenImageDescriptionService;
import com.it.g.aifix.service.ai.ocr.NoopOcrService;
import com.it.g.aifix.service.ai.ocr.OcrService;
import com.it.g.aifix.service.ai.ocr.QwenOcrService;
import com.it.g.aifix.service.ai.rerank.NoopRerankService;
import com.it.g.aifix.service.ai.rerank.QwenRerankService;
import com.it.g.aifix.service.ai.rerank.RerankService;
import com.it.g.aifix.service.model.QwenModelService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiCapabilityConfig {

    @Bean
    public OcrService ocrService(AiProperties aiProperties, QwenProperties qwenProperties, QwenModelService qwenModelService) {
        if (isQwenEnabled(aiProperties, aiProperties.ocr(), qwenProperties)) {
            return new QwenOcrService(qwenModelService, firstNonBlank(model(aiProperties.ocr()), qwenProperties.visionModel()));
        }
        return new NoopOcrService();
    }

    @Bean
    public ImageDescriptionService imageDescriptionService(AiProperties aiProperties, QwenProperties qwenProperties, QwenModelService qwenModelService) {
        if (isQwenEnabled(aiProperties, aiProperties.imageDescription(), qwenProperties)) {
            return new QwenImageDescriptionService(qwenModelService, firstNonBlank(model(aiProperties.imageDescription()), qwenProperties.visionModel()));
        }
        return new NoopImageDescriptionService();
    }

    @Bean
    public RerankService rerankService(AiProperties aiProperties, QwenProperties qwenProperties, ObjectMapper objectMapper) {
        if (isQwenEnabled(aiProperties, aiProperties.rerank(), qwenProperties)) {
            AiProperties.QwenProvider qwenProvider = aiProperties.providers() == null ? null : aiProperties.providers().qwen();
            return new QwenRerankService(
                    firstNonBlank(qwenProvider == null ? null : qwenProvider.apiKey(), qwenProperties.apiKey()),
                    firstNonBlank(model(aiProperties.rerank()), qwenProperties.rerankModel()),
                    qwenProperties.rerankEndpoint(),
                    firstNonNull(qwenProvider == null ? null : qwenProvider.timeout(), qwenProperties.timeoutSeconds()),
                    firstNonNull(qwenProvider == null ? null : qwenProvider.maxRetries(), qwenProperties.maxRetries()),
                    objectMapper
            );
        }
        return new NoopRerankService();
    }

    private boolean isQwenEnabled(AiProperties aiProperties, AiProperties.Capability capability, QwenProperties qwenProperties) {
        String provider = firstNonBlank(
                provider(capability),
                aiProperties.defaultProvider(),
                "qwen"
        );
        if ("none".equalsIgnoreCase(provider)) {
            return false;
        }
        return "qwen".equalsIgnoreCase(provider) && hasQwenApiKey(aiProperties, qwenProperties);
    }

    private boolean hasQwenApiKey(AiProperties aiProperties, QwenProperties qwenProperties) {
        AiProperties.QwenProvider qwenProvider = aiProperties.providers() == null ? null : aiProperties.providers().qwen();
        return firstNonBlank(qwenProvider == null ? null : qwenProvider.apiKey(), qwenProperties.apiKey()) != null;
    }

    private String provider(AiProperties.Capability capability) {
        return capability == null ? null : capability.provider();
    }

    private String model(AiProperties.Capability capability) {
        return capability == null ? null : capability.model();
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private <T> T firstNonNull(T first, T second) {
        return first == null ? second : first;
    }
}
