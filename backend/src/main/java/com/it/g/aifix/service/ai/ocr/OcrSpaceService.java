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
import java.util.ArrayList;
import java.util.List;

public class OcrSpaceService implements OcrService {

    private static final String DEFAULT_ENDPOINT = "https://api.ocr.space/parse/image";

    private final String apiKey;
    private final String endpoint;
    private final String language;
    private final Integer engine;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final int timeoutSeconds;

    public OcrSpaceService(AiProperties.OcrSpaceProvider properties, ObjectMapper objectMapper) {
        this.apiKey = trimToNull(properties == null ? null : properties.apiKey());
        this.endpoint = firstNonBlank(properties == null ? null : properties.endpoint(), DEFAULT_ENDPOINT);
        this.language = firstNonBlank(properties == null ? null : properties.language(), "chs");
        this.engine = properties == null || properties.engine() == null || properties.engine() <= 0 ? 2 : properties.engine();
        this.objectMapper = objectMapper;
        this.timeoutSeconds = properties == null || properties.timeout() == null || properties.timeout() <= 0 ? 30 : properties.timeout();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                .build();
    }

    @Override
    public String extractText(String imageUrl, String prompt) {
        ensureConfigured();
        try {
            String requestBody = form(List.of(
                    param("apikey", apiKey),
                    param("base64Image", normalizeDataUrl(imageUrl)),
                    param("language", language),
                    param("OCREngine", String.valueOf(engine)),
                    param("scale", "true"),
                    param("isOverlayRequired", "false")
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException(500, "OCR.space request failed: HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            if (root.path("IsErroredOnProcessing").asBoolean(false)) {
                throw new BusinessException(500, "OCR.space error: " + errorMessage(root));
            }
            JsonNode parsedResults = root.path("ParsedResults");
            if (!parsedResults.isArray()) {
                return "";
            }
            List<String> texts = new ArrayList<>();
            for (JsonNode parsedResult : parsedResults) {
                String text = parsedResult.path("ParsedText").asText("");
                if (!text.isBlank()) {
                    texts.add(text.strip());
                }
            }
            return String.join("\n", texts);
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(500, "OCR.space service unavailable: " + exception.getMessage());
        }
    }

    @Override
    public OcrResult extractResult(String imageUrl, String prompt) {
        return new OcrResult(extractText(imageUrl, prompt), "ocr-space", null);
    }

    private void ensureConfigured() {
        if (apiKey == null) {
            throw new BusinessException(500, "OCR.space is not configured");
        }
    }

    private String normalizeDataUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            throw new BusinessException(500, "OCR image input is empty");
        }
        String value = imageUrl.strip();
        if (value.startsWith("data:image/")) {
            return value;
        }
        return "data:image/png;base64," + value;
    }

    private String errorMessage(JsonNode root) {
        JsonNode message = root.path("ErrorMessage");
        if (message.isArray() && !message.isEmpty()) {
            return message.get(0).asText();
        }
        if (message.isTextual()) {
            return message.asText();
        }
        return root.path("ErrorDetails").asText("unknown error");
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
}
