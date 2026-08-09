package com.it.g.aifix.service.ai.ocr;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;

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
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ???? Tesseract OCR HTTP ???LoongArch ? systemd ????? 18082??
 * ???{"imageUrl": "<data-url ? http url>", "prompt": "..."}
 * ???{"text": "..."}
 */
public class LocalHttpOcrService implements OcrService {

    private static final String DEFAULT_BASE_URL = "http://127.0.0.1:18082";

    private final String baseUrl;
    private final int timeoutSeconds;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public LocalHttpOcrService(String baseUrl, Integer timeoutSeconds, ObjectMapper objectMapper) {
        this.baseUrl = firstNonBlank(baseUrl, DEFAULT_BASE_URL).replaceAll("/+$", "");
        this.timeoutSeconds = timeoutSeconds == null || timeoutSeconds <= 0 ? 60 : timeoutSeconds;
        this.objectMapper = objectMapper;
        this.httpClient = newTrustAllHttpClient(this.timeoutSeconds);
    }

    /** frp 隧道使用自签证书：与其他 local-http 模型客户端（rerank/视觉 embedding）一致，信任任意证书。 */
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
                    .sslContext(sslContext)
                    .sslParameters(sslParameters)
                    .build();
        } catch (Exception exception) {
            return HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(connectTimeoutSeconds))
                    .build();
        }
    }

    @Override
    public String extractText(String imageUrl, String prompt) {
        return extractResult(imageUrl, prompt).content();
    }

    @Override
    public OcrResult extractResult(String imageUrl, String prompt) {
        if (imageUrl == null || imageUrl.isBlank()) {
            throw new BusinessException(500, "OCR image input is empty");
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("imageUrl", imageUrl);
            body.put("prompt", prompt == null ? "" : prompt);
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/ocr"))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException(500, "Local OCR HTTP " + response.statusCode() + ": " + response.body());
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode textNode = root.path("text");
            String content = textNode.isTextual() ? textNode.asText() : "";
            return new OcrResult(content == null ? "" : content.strip(), "local-ocr", "tesseract");
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            String reason = exception.getClass().getSimpleName()
                    + (exception.getMessage() == null ? "" : ": " + exception.getMessage());
            throw new BusinessException(500, "Local OCR service unavailable: " + reason);
        }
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
