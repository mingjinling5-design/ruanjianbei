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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 调用本地/网关 llama.cpp server 的 /rerank 端点（OpenAI 兼容格式）。
 * 请求体:{"query": "...", "documents": ["...", ...], "top_n": N}
 * 响应:{"results": [{"index": 0, "score": 0.98}, ...]}
 * HttpClient 信任 frp HTTPS 网关的自签证书。
 */
public class LocalHttpRerankService implements RerankService {

    private static final Logger log = LoggerFactory.getLogger(LocalHttpRerankService.class);

    /** 候选上限：精排只需覆盖 topK 附近；显式命中候选由上层 keepExplicitAndCap 保护，不会因此丢失。 */
    private static final int MAX_CANDIDATES = 10;
    /**
     * 龙芯 llama.cpp server 物理批上限：默认 n_batch=512，服务已改为 --batch-size 2048 --ubatch-size 2048。
     * 预算按 1400 设置（留足与真实 token 数的偏差余量），超预算时由 splitBatches 自动拆成更小批（单文档 1 批），仅变慢不失败。
     */
    private static final int BATCH_TOKEN_BUDGET = 1400;
    /** 单个候选文本截断长度：rerank 只需足够文本判断相关性，避免长 chunk 撑爆物理 batch。 */
    private static final int MAX_CANDIDATE_CHARS = 300;
    private static final String DEFAULT_BASE_URL = "https://***REMOVED***:31780";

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
                .map(candidate -> new RerankCandidate(
                        candidate.id(),
                        candidate.text().length() <= MAX_CANDIDATE_CHARS
                                ? candidate.text()
                                : candidate.text().substring(0, MAX_CANDIDATE_CHARS),
                        candidate.score()))
                .toList();
        if (limitedCandidates.isEmpty()) {
            return List.of();
        }
        int topN = Math.min(Math.min(topK, limitedCandidates.size()), MAX_CANDIDATES);
        try {
            // 龙芯 llama.cpp rerank 服务物理 batch（默认 512 token）限制：总输入超限返回 500。
            // 按估计 token 预算分批请求，再合并按分数取全局 topN，避免服务端拒绝。
            List<RerankResult> merged = new ArrayList<>();
            for (List<RerankCandidate> batch : splitBatches(query, limitedCandidates)) {
                merged.addAll(rerankBatch(query, batch, Math.min(topN, batch.size())));
            }
            merged.sort(Comparator.comparing((RerankResult result) -> result.score()).reversed());
            List<RerankResult> results = new ArrayList<>();
            int rank = 1;
            for (RerankResult result : merged.stream().limit(topN).toList()) {
                results.add(new RerankResult(result.candidate(), result.score(), rank++));
            }
            return results;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Local rerank interrupted", exception);
        } catch (Exception exception) {
            String detail = exception.getMessage() == null
                    ? exception.getClass().getSimpleName()
                    : exception.getMessage();
            throw new IllegalStateException("Local rerank request failed: " + detail, exception);
        }
    }

    /** 按估计 token 预算分批；估算用文本长度（中文 1 字≈1 token，英文偏保守），预算扣 query。 */
    private List<List<RerankCandidate>> splitBatches(String query, List<RerankCandidate> candidates) {
        int queryTokens = estimateTokens(query);
        int budget = Math.max(64, BATCH_TOKEN_BUDGET - queryTokens);
        List<List<RerankCandidate>> batches = new ArrayList<>();
        List<RerankCandidate> current = new ArrayList<>();
        int currentTokens = 0;
        for (RerankCandidate candidate : candidates) {
            int candidateTokens = estimateTokens(candidate.text());
            if (!current.isEmpty() && currentTokens + candidateTokens > budget) {
                batches.add(current);
                current = new ArrayList<>();
                currentTokens = 0;
            }
            current.add(candidate);
            currentTokens += candidateTokens;
        }
        if (!current.isEmpty()) {
            batches.add(current);
        }
        return batches;
    }

    /**
     * 估算 token：bge-reranker-v2-m3 的 XLM-R tokenizer 对中文单字约 1~2 token、英文约 2~3 字符 1 token，
     * 中文按 1.5、英文按 2.5 字符保守估算，避免低估导致单批超物理 batch 被服务端 500 拒绝。
     */
    private int estimateTokens(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        int cjk = 0;
        int ascii = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch < 0x80) {
                ascii++;
            } else {
                cjk++;
            }
        }
        return Math.max(1, (int) Math.ceil(cjk * 1.5D + ascii / 2.5D));
    }

    /** 单批 rerank 请求；响应 index 为批内索引，由本方法映射回批内候选。 */
    private List<RerankResult> rerankBatch(String query, List<RerankCandidate> batch, int topN) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", query);
        body.put("documents", batch.stream().map(RerankCandidate::text).toList());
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
        return parseResponse(response.body(), batch);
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
