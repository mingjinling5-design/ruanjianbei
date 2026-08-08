package com.it.g.aifix.service.ai.visual;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.QwenProperties;
import com.it.g.aifix.config.VisualEmbeddingProperties;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * DashScope ????? embedding?HTTP??????????? HTTP??
 *
 * <p>?????2026-08 ?? Multimodal-Embedding API?input ??? + contents ????</p>
 * <pre>
 * POST /api/v1/services/embeddings/multimodal-embedding/multimodal-embedding
 * {"model":"qwen2.5-vl-embedding","input":{"contents":[{"image":"data:image/png;base64,..."}]},"parameters":{"dimension":1024}}
 * </pre>
 */
public class DashScopeVisualEmbeddingService implements VisualEmbeddingModelService {

    private final VisualEmbeddingProperties properties;
    private final String apiKey;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final int timeoutSeconds;
    private final int maxRetries;

    public DashScopeVisualEmbeddingService(
            VisualEmbeddingProperties properties,
            String apiKey,
            Integer qwenTimeoutSeconds,
            ObjectMapper objectMapper
    ) {
        this(properties, apiKey, qwenTimeoutSeconds, objectMapper, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build());
    }

    DashScopeVisualEmbeddingService(
            VisualEmbeddingProperties properties,
            String apiKey,
            Integer qwenTimeoutSeconds,
            ObjectMapper objectMapper,
            HttpClient httpClient
    ) {
        this.properties = properties == null ? new VisualEmbeddingProperties("dashscope", null, null, null, null) : properties;
        this.apiKey = apiKey;
        this.objectMapper = objectMapper == null ? new ObjectMapper() : objectMapper;
        this.httpClient = httpClient;
        this.timeoutSeconds = qwenTimeoutSeconds == null || qwenTimeoutSeconds <= 0 ? 60 : qwenTimeoutSeconds;
        this.maxRetries = 2;
    }

    @Override
    public boolean isAvailable() {
        return apiKey != null && !apiKey.isBlank();
    }

    @Override
    public int dimensions() {
        return properties.resolvedDimensions();
    }

    @Override
    public boolean supportsText() {
        return true;
    }

    @Override
    public List<Double> embedImage(String imageInput) {
        if (imageInput == null || imageInput.isBlank()) {
            throw new BusinessException("Visual embedding image input must not be blank");
        }
        return embed(input(imageInput, "image"));
    }

    @Override
    public List<Double> embedText(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("Visual embedding text must not be blank");
        }
        return embed(input(text, "text"));
    }

    private ObjectNode input(String value, String field) {
        ObjectNode content = objectMapper.createObjectNode();
        content.put(field, value);
        ArrayNode contents = objectMapper.createArrayNode();
        contents.add(content);
        ObjectNode input = objectMapper.createObjectNode();
        input.set("contents", contents);
        ObjectNode parameters = objectMapper.createObjectNode();
        parameters.put("dimension", properties.resolvedDimensions());
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", properties.resolvedModel());
        body.set("input", input);
        body.set("parameters", parameters);
        return body;
    }

    private List<Double> embed(ObjectNode body) {
        if (!isAvailable()) {
            throw new BusinessException("Visual embedding model is not configured: DASHSCOPE_API_KEY is missing");
        }
        String baseUrl = properties.baseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://dashscope.aliyuncs.com/api/v1/services/embeddings/multimodal-embedding/multimodal-embedding";
        }
        String url = baseUrl.replaceAll("/+$", "");
        RuntimeException lastFailure = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(timeoutSeconds))
                        .header("Authorization", "Bearer " + apiKey)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    return parseEmbedding(response.body());
                }
                if (response.statusCode() >= 500 || response.statusCode() == 429) {
                    lastFailure = new BusinessException("Visual embedding model HTTP " + response.statusCode() + ": " + safeMessage(response.body()));
                    continue;
                }
                throw new BusinessException("Visual embedding model HTTP " + response.statusCode() + ": " + safeMessage(response.body()));
            } catch (BusinessException exception) {
                throw exception;
            } catch (Exception exception) {
                lastFailure = new BusinessException("Visual embedding model request failed: " + messageOf(exception));
            }
        }
        throw lastFailure == null
                ? new BusinessException("Visual embedding model request failed")
                : lastFailure;
    }

    private List<Double> parseEmbedding(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode output = root == null ? null : root.get("output");
            JsonNode embeddings = output == null ? null : output.get("embeddings");
            JsonNode embedding = null;
            if (embeddings != null && embeddings.isArray() && !embeddings.isEmpty()) {
                JsonNode first = embeddings.get(0);
                embedding = first == null ? null : first.get("embedding");
            }
            if (embedding == null && output != null) {
                embedding = output.get("text_embedding");
            }
            if (embedding == null || !embedding.isArray() || embedding.isEmpty()) {
                throw new BusinessException("Visual embedding model returned no embedding");
            }
            List<Double> vector = new ArrayList<>(embedding.size());
            for (JsonNode value : embedding) {
                vector.add(value.asDouble());
            }
            if (vector.size() != properties.resolvedDimensions()) {
                throw new BusinessException("Visual embedding dimension mismatch: expected "
                        + properties.resolvedDimensions() + " but got " + vector.size());
            }
            return vector;
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException("Visual embedding response parse failed: " + messageOf(exception));
        }
    }

    private String safeMessage(String body) {
        if (body == null || body.isBlank()) {
            return "empty response";
        }
        return body.length() <= 300 ? body : body.substring(0, 300);
    }

    private String messageOf(Exception exception) {
        return exception == null || exception.getMessage() == null
                ? (exception == null ? "unknown" : exception.getClass().getSimpleName())
                : exception.getMessage();
    }
}
