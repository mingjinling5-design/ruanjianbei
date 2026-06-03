package com.it.g.aifix.service.model;

import java.util.List;

public interface EmbeddingModelService {

    List<Double> embedText(String text);
}
