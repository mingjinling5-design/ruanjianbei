package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 视觉 embedding（以图搜图）配置。独立于文本 embedding：
 * 视觉向量与描述文本向量属于不同向量空间，禁止混用。
 */
@ConfigurationProperties(prefix = "aifix.ai.visual-embedding")
public record VisualEmbeddingProperties(
        String provider,
        String baseUrl,
        String model,
        Integer dimensions,
        Boolean fallbackToDescription
) {

    public static final String PROVIDER_NONE = "none";
    public static final String PROVIDER_DASHSCOPE = "dashscope";
    public static final String PROVIDER_LOCAL_HTTP = "local-http";
    public static final String DEFAULT_MODEL = "qwen2.5-vl-embedding";
    public static final int DEFAULT_DIMENSIONS = 1024;

    public boolean enabled() {
        return provider != null
                && !provider.isBlank()
                && !PROVIDER_NONE.equalsIgnoreCase(provider.strip());
    }

    public String resolvedProvider() {
        return provider == null || provider.isBlank() ? PROVIDER_NONE : provider.strip();
    }

    public String resolvedModel() {
        return model == null || model.isBlank() ? DEFAULT_MODEL : model.strip();
    }

    public int resolvedDimensions() {
        return dimensions == null || dimensions <= 0 ? DEFAULT_DIMENSIONS : dimensions;
    }

    public boolean shouldFallbackToDescription() {
        return fallbackToDescription == null || fallbackToDescription;
    }
}
