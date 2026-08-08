package com.it.g.aifix.service.model;

import java.util.ArrayList;
import java.util.List;

public interface EmbeddingModelService {

    List<Double> embedText(String text);

    /**
     * Embed a batch of texts. Implementations that support native batch HTTP calls
     * should override this to send a single request (e.g. OpenAI-compatible
     * {@code POST /v1/embeddings} with an {@code input} array); the default
     * implementation falls back to calling {@link #embedText(String)} per item.
     */
    default List<List<Double>> embedTexts(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        List<List<Double>> result = new ArrayList<>(texts.size());
        for (String text : texts) {
            result.add(embedText(text));
        }
        return result;
    }
}