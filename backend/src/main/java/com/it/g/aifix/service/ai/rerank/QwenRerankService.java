package com.it.g.aifix.service.ai.rerank;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.util.CommonUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class QwenRerankService implements RerankService {

    private static final int MAX_CANDIDATES = 20;
    private static final String DEFAULT_ENDPOINT = "https://dashscope.aliyuncs.com/api/v1/services/rerank/text-rerank/text-rerank";

    private final String apiKey;
    private final String model;
    private final String endpoint;
    private final int timeoutSeconds;
    private final int maxRetries;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public QwenRerankService(
            String apiKey,
            String model,
            String endpoint,
            Integer timeoutSeconds,
            Integer maxRetries,
            ObjectMapper objectMapper
    ) {
        this.apiKey = apiKey;
        this.model = firstNonBlank(model, "qwen3-rerank");
        this.endpoint = firstNonBlank(endpoint, DEFAULT_ENDPOINT);
        this.timeoutSeconds = timeoutSeconds == null || timeoutSeconds <= 0 ? 30 : timeoutSeconds;
        this.maxRetries = maxRetries == null || maxRetries < 0 ? 1 : maxRetries;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(this.timeoutSeconds))
                .build();
    }

    @Override
    public List<RerankResult> rerank(String query, List<RerankCandidate> candidates, int topK) {
        if (apiKey == null || apiKey.isBlank() || query == null || query.isBlank()
                || candidates == null || candidates.isEmpty() || topK <= 0) {
            return List.of();
        }
        List<RerankCandidate> limitedCandidates = candidates.stream()
                .filter(candidate -> candidate != null && candidate.text() != null && !candidate.text().isBlank())
                .limit(MAX_CANDIDATES)
                .toList();
        if (limitedCandidates.isEmpty()) {
            return List.of();
        }

        Map<String, Object> requestBody = buildRequestBody(query, limitedCandidates, topK);
        return callWithRetry(requestBody, limitedCandidates);
    }

    private Map<String, Object> buildRequestBody(String query, List<RerankCandidate> candidates, int topK) {
        List<String> documents = candidates.stream().map(RerankCandidate::text).toList();
        int topN = Math.min(Math.min(topK, candidates.size()), MAX_CANDIDATES);
        if (model.toLowerCase().startsWith("qwen3-rerank")) {
            return Map.of(
                    "model", model,
                    "query", query,
                    "documents", documents,
                    "top_n", topN
            );
        }
        return Map.of(
                "model", model,
                "input", Map.of(
                        "query", query,
                        "documents", documents
                ),
                "parameters", Map.of(
                        "top_n", topN,
                        "return_documents", false
                )
        );
    }

    private List<RerankResult> callWithRetry(Map<String, Object> requestBody, List<RerankCandidate> candidates) {
        RuntimeException lastException = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                return callOnce(requestBody, candidates);
            } catch (RuntimeException exception) {
                lastException = exception;
            }
        }
        throw lastException == null ? new IllegalStateException("DashScope rerank failed") : lastException;
    }

    private List<RerankResult> callOnce(Map<String, Object> requestBody, List<RerankCandidate> candidates) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(requestBody)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("DashScope rerank HTTP " + response.statusCode());
            }
            return parseResponse(response.body(), candidates);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("DashScope rerank interrupted", exception);
        } catch (Exception exception) {
            throw new IllegalStateException("DashScope rerank request failed", exception);
        }
    }

    private List<RerankResult> parseResponse(String body, List<RerankCandidate> candidates) throws Exception {
        JsonNode root = objectMapper.readTree(body);
        JsonNode results = root.path("results");
        if (!results.isArray()) {
            results = root.path("output").path("results");
        }
        if (!results.isArray() || results.isEmpty()) {
            return List.of();
        }
        List<RerankResult> rerankResults = new ArrayList<>();
        int rank = 1;
        for (JsonNode result : results) {
            int index = result.path("index").asInt(-1);
            if (index < 0 || index >= candidates.size()) {
                continue;
            }
            double score = readScore(result);
            rerankResults.add(new RerankResult(candidates.get(index), score, rank++));
        }
        return deduplicateByCandidate(rerankResults);
    }

    private double readScore(JsonNode result) {
        if (result.has("relevance_score")) {
            return result.path("relevance_score").asDouble(0.0D);
        }
        if (result.has("score")) {
            return result.path("score").asDouble(0.0D);
        }
        return 0.0D;
    }

    private List<RerankResult> deduplicateByCandidate(List<RerankResult> results) {
        Map<String, RerankResult> byId = new LinkedHashMap<>();
        for (RerankResult result : results) {
            RerankResult existing = byId.get(result.candidate().id());
            if (existing == null || safeScore(result.score()) > safeScore(existing.score())) {
                byId.put(result.candidate().id(), result);
            }
        }
        List<RerankResult> ordered = new ArrayList<>(byId.values());
        ordered.sort(Comparator.comparing((RerankResult result) -> safeScore(result.score())).reversed());
        List<RerankResult> ranked = new ArrayList<>(ordered.size());
        for (int index = 0; index < ordered.size(); index++) {
            RerankResult result = ordered.get(index);
            ranked.add(new RerankResult(result.candidate(), result.score(), index + 1));
        }
        return ranked;
    }

    private double safeScore(Double score) {
        return score == null ? 0.0D : score;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
