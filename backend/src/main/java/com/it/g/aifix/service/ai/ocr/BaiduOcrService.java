package com.it.g.aifix.service.ai.ocr;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.AiProperties;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class BaiduOcrService implements OcrService {

    private static final String DEFAULT_TOKEN_URL = "https://aip.baidubce.com/oauth/2.0/token";
    private static final String DEFAULT_ENDPOINT = "https://aip.baidubce.com/rest/2.0/ocr/v1/general_basic";

    private final String apiKey;
    private final String secretKey;
    private final String tokenUrl;
    private final String endpoint;
    private final String languageType;
    private final boolean detectDirection;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private volatile AccessToken cachedToken;

    public BaiduOcrService(AiProperties.BaiduOcrProvider properties, ObjectMapper objectMapper) {
        this.apiKey = trimToNull(properties == null ? null : properties.apiKey());
        this.secretKey = trimToNull(properties == null ? null : properties.secretKey());
        this.tokenUrl = firstNonBlank(properties == null ? null : properties.tokenUrl(), DEFAULT_TOKEN_URL);
        this.endpoint = firstNonBlank(properties == null ? null : properties.endpoint(), DEFAULT_ENDPOINT);
        this.languageType = firstNonBlank(properties == null ? null : properties.languageType(), "CHN_ENG");
        this.detectDirection = properties == null || properties.detectDirection() == null || properties.detectDirection();
        this.objectMapper = objectMapper;
        int timeout = properties == null || properties.timeout() == null || properties.timeout() <= 0 ? 30 : properties.timeout();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(timeout))
                .build();
    }

    @Override
    public String extractText(String imageUrl, String prompt) {
        ensureConfigured();
        try {
            String imageBase64 = normalizeImageBase64(imageUrl);
            String token = accessToken();
            String requestBody = form(List.of(
                    param("image", imageBase64),
                    param("language_type", languageType),
                    param("detect_direction", String.valueOf(detectDirection))
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint + "?access_token=" + encode(token)))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException(500, "Baidu OCR request failed: HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            if (root.hasNonNull("error_code")) {
                throw new BusinessException(500, "Baidu OCR error " + root.path("error_code").asText() + ": " + root.path("error_msg").asText());
            }
            JsonNode wordsResult = root.path("words_result");
            if (!wordsResult.isArray()) {
                return "";
            }
            List<String> lines = new ArrayList<>();
            for (JsonNode item : wordsResult) {
                String words = item.path("words").asText("");
                if (!words.isBlank()) {
                    lines.add(words.strip());
                }
            }
            return String.join("\n", lines);
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(500, "Baidu OCR service unavailable: " + exception.getMessage());
        }
    }

    @Override
    public OcrResult extractResult(String imageUrl, String prompt) {
        return new OcrResult(extractText(imageUrl, prompt), "baidu-ocr", null);
    }

    private String accessToken() throws Exception {
        AccessToken current = cachedToken;
        if (current != null && current.expiresAt().isAfter(Instant.now().plusSeconds(60))) {
            return current.value();
        }
        synchronized (this) {
            current = cachedToken;
            if (current != null && current.expiresAt().isAfter(Instant.now().plusSeconds(60))) {
                return current.value();
            }
            String body = form(List.of(
                    param("grant_type", "client_credentials"),
                    param("client_id", apiKey),
                    param("client_secret", secretKey)
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(tokenUrl))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException(500, "Baidu OCR token request failed: HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            String token = root.path("access_token").asText("");
            if (token.isBlank()) {
                throw new BusinessException(500, "Baidu OCR token response is missing access_token");
            }
            long expiresIn = Math.max(300L, root.path("expires_in").asLong(2_592_000L));
            cachedToken = new AccessToken(token, Instant.now().plusSeconds(expiresIn));
            return token;
        }
    }

    private void ensureConfigured() {
        if (apiKey == null || secretKey == null) {
            throw new BusinessException(500, "Baidu OCR is not configured");
        }
    }

    private String normalizeImageBase64(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            throw new BusinessException(500, "OCR image input is empty");
        }
        String value = imageUrl.strip();
        int commaIndex = value.indexOf(',');
        if (value.startsWith("data:image/") && commaIndex >= 0 && commaIndex < value.length() - 1) {
            return value.substring(commaIndex + 1);
        }
        return value;
    }

    private List<String> param(String name, String value) {
        return List.of(name, value == null ? "" : value);
    }

    private String form(List<List<String>> params) {
        List<String> encoded = new ArrayList<>();
        for (List<String> param : params) {
            encoded.add(encode(param.get(0)) + "=" + encode(param.get(1)));
        }
        return String.join("&", encoded);
    }

    private String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String firstNonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.strip();
    }

    private record AccessToken(String value, Instant expiresAt) {
    }
}
