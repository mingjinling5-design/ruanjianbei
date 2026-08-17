package com.it.g.aifix.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.service.PromptTemplateService;
import com.it.g.aifix.service.SseEventStoreService;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.ai.image.NoopImageDescriptionService;
import com.it.g.aifix.service.ai.image.OpenAiImageDescriptionService;
import com.it.g.aifix.service.ai.image.QwenImageDescriptionService;
import com.it.g.aifix.service.ai.ocr.BaiduOcrService;
import com.it.g.aifix.service.ai.ocr.FallbackOcrService;
import com.it.g.aifix.service.ai.ocr.LocalHttpOcrService;
import com.it.g.aifix.service.ai.ocr.NoopOcrService;
import com.it.g.aifix.service.ai.ocr.OcrService;
import com.it.g.aifix.service.ai.ocr.OcrSpaceService;
import com.it.g.aifix.service.ai.ocr.QwenOcrService;
import com.it.g.aifix.service.ai.visual.DashScopeVisualEmbeddingService;
import com.it.g.aifix.service.ai.visual.LocalHttpVisualEmbeddingService;
import com.it.g.aifix.service.ai.visual.NoopVisualEmbeddingService;
import com.it.g.aifix.service.ai.visual.VisualEmbeddingModelService;
import com.it.g.aifix.service.ai.rerank.NoopRerankService;
import com.it.g.aifix.service.ai.rerank.LocalHttpRerankService;
import com.it.g.aifix.service.ai.rerank.LocalLexicalRerankService;
import com.it.g.aifix.service.ai.rerank.QwenRerankService;
import com.it.g.aifix.service.ai.rerank.RerankService;
import com.it.g.aifix.service.model.ConversationContextService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.model.LanguageModelService;
import com.it.g.aifix.service.model.LocalHashEmbeddingModelService;
import com.it.g.aifix.service.model.OpenAiCompatibleModelService;
import com.it.g.aifix.service.model.QwenModelService;
import com.it.g.aifix.service.model.VisionModelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;

import java.util.concurrent.Executor;

@Configuration
public class AiCapabilityConfig {

    private static final Logger log = LoggerFactory.getLogger(AiCapabilityConfig.class);

    @Bean
    public QwenModelService qwenModelService(
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService,
            @Qualifier("chatStreamExecutor") Executor chatStreamExecutor,
            @Value("${aifix.chat-stream.timeout-seconds:300}") long chatStreamTimeoutSeconds
    ) {
        return new QwenModelService(aiProperties, qwenProperties, conversationContextService, objectMapper,
                sseEventStoreService, promptTemplateService, chatStreamExecutor, chatStreamTimeoutSeconds);
    }

    @Bean
    public OpenAiCompatibleModelService openAiCompatibleModelService(
            AiProperties aiProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService,
            @Qualifier("chatStreamExecutor") Executor chatStreamExecutor
    ) {
        return new OpenAiCompatibleModelService(aiProperties, conversationContextService, objectMapper, sseEventStoreService, promptTemplateService, chatStreamExecutor);
    }

    @Bean
    public LanguageModelService languageModelService(
            QwenModelService qwenModelService,
            OpenAiCompatibleModelService openAiCompatibleModelService,
            AiProperties aiProperties
    ) {
        String provider = chatProvider(aiProperties);
        if (isOpenAiCompatible(provider)) {
            return openAiCompatibleModelService;
        }
        return qwenModelService;
    }

    @Bean
    public EmbeddingModelService embeddingModelService(
            QwenModelService qwenModelService,
            OpenAiCompatibleModelService openAiCompatibleModelService,
            AiProperties aiProperties
    ) {
        String provider = embeddingProvider(aiProperties);
        if ("local".equalsIgnoreCase(provider) || "local-hash".equalsIgnoreCase(provider)) {
            AiProperties.Capability capability = aiProperties == null ? null : aiProperties.embedding();
            return new LocalHashEmbeddingModelService(capability == null ? null : capability.dimensions());
        }
        if (isOpenAiCompatible(provider)) {
            return openAiCompatibleModelService;
        }
        return qwenModelService;
    }

    @Bean
    public VisionModelService visionModelService(
            QwenModelService qwenModelService,
            OpenAiCompatibleModelService openAiCompatibleModelService,
            AiProperties aiProperties
    ) {
        String provider = visionProvider(aiProperties);
        if (isOpenAiCompatible(provider)) {
            return openAiCompatibleModelService;
        }
        return qwenModelService;
    }

    @Bean
    public OcrService ocrService(AiProperties aiProperties, QwenProperties qwenProperties, QwenModelService qwenModelService, ObjectMapper objectMapper) {
        AiProperties.Capability capability = aiProperties == null ? null : aiProperties.ocr();
        String primaryProvider = firstNonBlank(provider(capability), "baidu");
        String fallbackProvider = firstNonBlank(fallbackProvider(capability), "ocrspace");
        if ("none".equalsIgnoreCase(primaryProvider) && "none".equalsIgnoreCase(fallbackProvider)) {
            return new NoopOcrService();
        }
        return new FallbackOcrService(
                buildOcrProvider(primaryProvider, aiProperties, qwenProperties, qwenModelService, objectMapper, capability),
                primaryProvider,
                buildOcrProvider(fallbackProvider, aiProperties, qwenProperties, qwenModelService, objectMapper, capability),
                fallbackProvider
        );
    }

    @Bean
    public ImageDescriptionService imageDescriptionService(
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            QwenModelService qwenModelService,
            OpenAiCompatibleModelService openAiCompatibleModelService,
            PromptTemplateService promptTemplateService
    ) {
        String provider = firstNonBlank(
                aiProperties == null || aiProperties.imageDescription() == null
                        ? null
                        : provider(aiProperties.imageDescription()),
                aiProperties == null ? null : aiProperties.defaultProvider(),
                "qwen"
        );
        if (isOpenAiCompatible(provider)) {
            return new OpenAiImageDescriptionService(
                    openAiCompatibleModelService,
                    promptTemplateService,
                    firstNonBlank(
                            model(aiProperties.imageDescription()),
                            model(aiProperties.vision()),
                            model(aiProperties.chat())
                    )
            );
        }
        if (isQwenEnabled(aiProperties, aiProperties.imageDescription(), qwenProperties)) {
            return new QwenImageDescriptionService(qwenModelService, firstNonBlank(model(aiProperties.imageDescription()), qwenProperties.visionModel()), promptTemplateService);
        }
        return new NoopImageDescriptionService();
    }

    @Bean
    public RerankService rerankService(AiProperties aiProperties, QwenProperties qwenProperties, ObjectMapper objectMapper) {
        AiProperties.Capability capability = aiProperties == null ? null : aiProperties.rerank();
        String provider = firstNonBlank(provider(capability), "local");
        if ("local".equalsIgnoreCase(provider) || "local-lexical".equalsIgnoreCase(provider)) {
            AiProperties.Capability embedding = aiProperties == null ? null : aiProperties.embedding();
            return new LocalLexicalRerankService(embedding == null ? null : embedding.dimensions());
        }
        if ("local-http".equalsIgnoreCase(provider) || "local-rerank".equalsIgnoreCase(provider) || "llama".equalsIgnoreCase(provider)) {
            AiProperties.Capability rerankCapability = capability;
            Integer timeout = firstNonNull(
                    aiProperties == null || aiProperties.providers() == null || aiProperties.providers().openAiCompatible() == null
                            ? null
                            : aiProperties.providers().openAiCompatible().timeout(),
                    qwenProperties == null ? null : qwenProperties.timeoutSeconds()
            );
            return new LocalHttpRerankService(
                    firstNonBlank(rerankCapability == null ? null : rerankCapability.baseUrl()),
                    timeout,
                    objectMapper
            );
        }
        if (isQwenEnabled(aiProperties, capability, qwenProperties)) {
            AiProperties.QwenProvider qwenProvider = aiProperties.providers() == null ? null : aiProperties.providers().qwen();
            return new QwenRerankService(
                    firstNonBlank(qwenProvider == null ? null : qwenProvider.apiKey(), qwenProperties.apiKey()),
                    firstNonBlank(model(capability), qwenProperties.rerankModel()),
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

    private String fallbackProvider(AiProperties.Capability capability) {
        return capability == null ? null : capability.fallbackProvider();
    }

    private String model(AiProperties.Capability capability) {
        return capability == null ? null : capability.model();
    }

    private OcrService buildOcrProvider(
            String provider,
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            QwenModelService qwenModelService,
            ObjectMapper objectMapper,
            AiProperties.Capability capability
    ) {
        if (provider == null || provider.isBlank() || "none".equalsIgnoreCase(provider)) {
            return new NoopOcrService();
        }
        AiProperties.Providers providers = aiProperties == null ? null : aiProperties.providers();
        if ("local-http".equalsIgnoreCase(provider) || "local-ocr".equalsIgnoreCase(provider) || "tesseract".equalsIgnoreCase(provider)) {
            AiProperties.Capability ocrCapability = aiProperties == null ? null : aiProperties.ocr();
            Integer timeout = firstNonNull(
                    aiProperties == null || aiProperties.providers() == null || aiProperties.providers().openAiCompatible() == null
                            ? null
                            : aiProperties.providers().openAiCompatible().timeout(),
                    qwenProperties == null ? null : qwenProperties.timeoutSeconds()
            );
            return new LocalHttpOcrService(
                    firstNonBlank(ocrCapability == null ? null : ocrCapability.baseUrl()),
                    timeout,
                    objectMapper
            );
        }
        if ("baidu".equalsIgnoreCase(provider) || "baidu-ocr".equalsIgnoreCase(provider)) {
            return new BaiduOcrService(providers == null ? null : providers.baiduOcr(), objectMapper);
        }
        if ("ocrspace".equalsIgnoreCase(provider) || "ocr-space".equalsIgnoreCase(provider)) {
            return new OcrSpaceService(providers == null ? null : providers.ocrSpace(), objectMapper);
        }
        if ("qwen".equalsIgnoreCase(provider) && isQwenEnabled(aiProperties, capability, qwenProperties)) {
            return new QwenOcrService(qwenModelService, firstNonBlank(model(capability), qwenProperties.visionModel()));
        }
        return new NoopOcrService();
    }


    @Bean
    public VisualEmbeddingModelService visualEmbeddingModelService(
            VisualEmbeddingProperties properties,
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            ObjectMapper objectMapper
    ) {
        AiProperties.QwenProvider qwenProvider = aiProperties == null || aiProperties.providers() == null
                ? null
                : aiProperties.providers().qwen();
        String apiKey = firstNonBlank(
                qwenProvider == null ? null : qwenProvider.apiKey(),
                qwenProperties == null ? null : qwenProperties.apiKey()
        );
        log.info("Visual embedding config: enabled={}, provider={}, model={}, dimensions={}, apiKeyPresent={}",
                properties.enabled(), properties.resolvedProvider(), properties.resolvedModel(),
                properties.resolvedDimensions(), apiKey != null && !apiKey.isBlank());
        if (!properties.enabled()) {
            return new NoopVisualEmbeddingService(properties);
        }
        String provider = properties.resolvedProvider();
        if (VisualEmbeddingProperties.PROVIDER_DASHSCOPE.equalsIgnoreCase(provider)) {
            return new DashScopeVisualEmbeddingService(
                    properties,
                    apiKey,
                    qwenProperties == null ? null : qwenProperties.timeoutSeconds(),
                    objectMapper
            );
        }
        if (VisualEmbeddingProperties.PROVIDER_LOCAL_HTTP.equalsIgnoreCase(provider)) {
            Integer timeout = firstNonNull(
                    aiProperties == null || aiProperties.providers() == null || aiProperties.providers().openAiCompatible() == null
                            ? null
                            : aiProperties.providers().openAiCompatible().timeout(),
                    qwenProperties == null ? null : qwenProperties.timeoutSeconds()
            );
            return new LocalHttpVisualEmbeddingService(
                    firstNonBlank(properties.baseUrl()),
                    timeout,
                    properties.resolvedDimensions(),
                    objectMapper
            );
        }
        return new NoopVisualEmbeddingService(properties);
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

    private String chatProvider(AiProperties aiProperties) {
        return firstNonBlank(
                aiProperties == null ? null : provider(aiProperties.chat()),
                aiProperties == null ? null : aiProperties.defaultProvider(),
                "qwen"
        );
    }

    private String embeddingProvider(AiProperties aiProperties) {
        return firstNonBlank(
                aiProperties == null ? null : provider(aiProperties.embedding()),
                "local"
        );
    }

    private String visionProvider(AiProperties aiProperties) {
        return firstNonBlank(
                aiProperties == null ? null : provider(aiProperties.vision()),
                aiProperties == null ? null : aiProperties.defaultProvider(),
                "qwen"
        );
    }

    private boolean isOpenAiCompatible(String provider) {
        if (provider == null) {
            return false;
        }
        return "openai-compatible".equalsIgnoreCase(provider) || "mimo".equalsIgnoreCase(provider);
    }
}

