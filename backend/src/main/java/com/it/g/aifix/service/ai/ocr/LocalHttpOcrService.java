package com.it.g.aifix.service.ai.ocr;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(this.timeoutSeconds))
                .build();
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
            throw new BusinessException(500, "Local OCR service unavailable: " + exception.getMessage());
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
