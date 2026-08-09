package com.it.g.aifix.service.ai.visual;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 调用本地/网关 CLIP 双塔服务的视觉 embedding（图片塔 + 文本塔）。
 * 端点:
 *   POST {baseUrl}/image-embeddings  {"image": "data:image/...;base64,..."} -> {"embedding": [512]}
 *   POST {baseUrl}/text-embeddings   {"text": "..."}                       -> {"embedding": [512]}
 * HttpClient 信任网关自签证书（模型网关经 frp 隧道提供 HTTPS）。
 */
public class LocalHttpVisualEmbeddingService implements VisualEmbeddingModelService {

    private static final Logger log = LoggerFactory.getLogger(LocalHttpVisualEmbeddingService.class);

    private static final String DEFAULT_BASE_URL = "https://***REMOVED***:31780/v1";
    private static final int DEFAULT_TIMEOUT_SECONDS = 120;

    private final String baseUrl;
    private final int timeoutSeconds;
    private final int dimensions;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public LocalHttpVisualEmbeddingService(String baseUrl, Integer timeoutSeconds, Integer dimensions, ObjectMapper objectMapper) {
        this.baseUrl = firstNonBlank(baseUrl, DEFAULT_BASE_URL).replaceAll("/+$", "");
        this.timeoutSeconds = timeoutSeconds == null || timeoutSeconds <= 0 ? DEFAULT_TIMEOUT_SECONDS : timeoutSeconds;
        this.dimensions = dimensions == null || dimensions <= 0 ? 512 : dimensions;
        this.objectMapper = objectMapper == null ? new ObjectMapper() : objectMapper;
        this.httpClient = newTrustAllHttpClient(this.timeoutSeconds);
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public int dimensions() {
        return dimensions;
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
        return embed("/image-embeddings", Map.of("image", imageInput));
    }

    @Override
    public List<Double> embedText(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("Visual embedding text must not be blank");
        }
        return embed("/text-embeddings", Map.of("text", text));
    }

    private List<Double> embed(String path, Map<String, Object> body) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>(body);
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException("Local visual embedding HTTP " + response.statusCode() + ": " + safeMessage(response.body()));
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode embedding = root.path("embedding");
            if (!embedding.isArray() || embedding.isEmpty()) {
                throw new BusinessException("Local visual embedding returned no embedding");
            }
            List<Double> vector = new ArrayList<>(embedding.size());
            for (JsonNode value : embedding) {
                vector.add(value.asDouble());
            }
            if (vector.size() != dimensions) {
                throw new BusinessException("Local visual embedding dimension mismatch: expected "
                        + dimensions + " but got " + vector.size());
            }
            return vector;
        } catch (BusinessException exception) {
            throw exception;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BusinessException("Local visual embedding interrupted: " + messageOf(exception));
        } catch (Exception exception) {
            throw new BusinessException("Local visual embedding request failed: " + messageOf(exception));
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
            log.warn("Failed to build trust-all SSLContext, using default: {}", messageOf(exception));
            return HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(connectTimeoutSeconds))
                    .build();
        }
    }
}
