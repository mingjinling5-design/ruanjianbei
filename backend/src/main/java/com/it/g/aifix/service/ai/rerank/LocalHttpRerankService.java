package com.it.g.aifix.service.ai.rerank;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 调用本地/网关 llama.cpp server 的 /rerank 端点（OpenAI 兼容格式）。
 * 请求体:{"query": "...", "documents": ["...", ...], "top_n": N}
 * 响应:{"results": [{"index": 0, "score": 0.98}, ...]}
 * HttpClient 信任网关自签证书（模型网关经 frp 隧道提供 HTTPS）。
 */
public class LocalHttpRerankService implements RerankService {

    private static final Logger log = LoggerFactory.getLogger(LocalHttpRerankService.class);

    private static final int MAX_CANDIDATES = 20;
    private static final String DEFAULT_BASE_URL = "http://127.0.0.1:18080";

    private final String baseUrl;
    private final int timeoutSeconds;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public LocalHttpRerankService(String baseUrl, Integer timeoutSeconds, ObjectMapper objectMapper) {
        this.baseUrl = firstNonBlank(baseUrl, DEFAULT_BASE_URL).replaceAll("/+$", "");
        this.timeoutSeconds = timeoutSeconds == null || timeoutSeconds <= 0 ? 30 : timeoutSeconds;
        this.objectMapper = objectMapper;
        this.httpClient = newTrustAllHttpClient(this.timeoutSeconds);
    }

    @Override
    public List<RerankResult> rerank(String query, List<RerankCandidate> candidates, int topK) {
        if (query == null || query.isBlank() || candidates == null || candidates.isEmpty() || topK <= 0) {
            return List.of();
        }
        List<RerankCandidate> limitedCandidates = candidates.stream()
                .filter(candidate -> candidate != null && candidate.text() != null && !candidate.text().isBlank())
                .limit(MAX_CANDIDATES)
                .toList();
        if (limitedCandidates.isEmpty()) {
            return List.of();
        }
        int topN = Math.min(Math.min(topK, limitedCandidates.size()), MAX_CANDIDATES);
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("query", query);
            body.put("documents", limitedCandidates.stream().map(RerankCandidate::text).toList());
            body.put("top_n", topN);

            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/rerank"))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Local rerank HTTP " + response.statusCode() + ": " + response.body());
            }
            return parseResponse(response.body(), limitedCandidates);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Local rerank interrupted", exception);
        } catch (Exception exception) {
            throw new IllegalStateException("Local rerank request failed: " + exception.getMessage(), exception);
        }
    }

    private List<RerankResult> parseResponse(String body, List<RerankCandidate> candidates) throws Exception {
        JsonNode root = objectMapper.readTree(body);
        JsonNode results = root.path("results");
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
        return rerankResults;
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

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private HttpClient newTrustAllHttpClient(int connectTimeoutSeconds) {
        try {
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, new TrustManager[]{new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return new X509Certificate[0];
                }
            }}, new SecureRandom());
            javax.net.ssl.SSLParameters sslParameters = new javax.net.ssl.SSLParameters();
            sslParameters.setEndpointIdentificationAlgorithm("");
            return HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(connectTimeoutSeconds))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .sslContext(sslContext)
                    .sslParameters(sslParameters)
                    .build();
        } catch (Exception exception) {
            log.warn("Failed to build trust-all SSLContext, using default: {}", exception.getMessage());
            return HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(connectTimeoutSeconds))
                    .build();
        }
    }
}
