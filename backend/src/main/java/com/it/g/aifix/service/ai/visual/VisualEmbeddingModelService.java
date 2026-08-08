package com.it.g.aifix.service.ai.visual;

import java.util.List;

/**
 * 视觉 embedding 模型服务：把图片（base64 data URL 或公网 URL）转为稠密向量。
 * 预留本地模型接口，便于以后把 DashScope HTTP 替换为本地多模态模型。
 */
public interface VisualEmbeddingModelService {

    /** 是否已配置可用（provider 非 none 且具备凭据）。 */
    boolean isAvailable();

    /** 视觉向量维度（用于创建 Milvus 集合）。 */
    int dimensions();

    /** 是否支持文本输入（多模态 embedding 的文本塔）。 */
    boolean supportsText();

    /** 图片 -> 视觉向量。imageInput 为 data:image/...;base64,... 或 http(s) URL。 */
    List<Double> embedImage(String imageInput);

    /** 文本 -> 视觉向量（文本塔）；不支持时抛出明确异常。 */
    List<Double> embedText(String text);
}
