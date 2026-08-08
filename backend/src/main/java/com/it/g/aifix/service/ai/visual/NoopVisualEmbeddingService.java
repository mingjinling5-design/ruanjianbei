package com.it.g.aifix.service.ai.visual;

import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.VisualEmbeddingProperties;

import java.util.List;

/** 视觉 embedding 未启用时的占位实现。 */
public class NoopVisualEmbeddingService implements VisualEmbeddingModelService {

    private final VisualEmbeddingProperties properties;

    public NoopVisualEmbeddingService(VisualEmbeddingProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public int dimensions() {
        return properties == null ? VisualEmbeddingProperties.DEFAULT_DIMENSIONS : properties.resolvedDimensions();
    }

    @Override
    public boolean supportsText() {
        return false;
    }

    @Override
    public List<Double> embedImage(String imageInput) {
        throw new BusinessException("Visual embedding model is not configured (AIFIX_AI_VISUAL_EMBEDDING_PROVIDER)");
    }

    @Override
    public List<Double> embedText(String text) {
        throw new BusinessException("Visual embedding model is not configured (AIFIX_AI_VISUAL_EMBEDDING_PROVIDER)");
    }
}
