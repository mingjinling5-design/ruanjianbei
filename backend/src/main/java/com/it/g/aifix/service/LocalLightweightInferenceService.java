package com.it.g.aifix.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class LocalLightweightInferenceService {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final boolean enabled;
    private final String endpoint;
    private final int timeoutSeconds;

    public LocalLightweightInferenceService(ObjectMapper objectMapper,
                                            @Value("${aifix.local-inference.enabled:false}") boolean enabled,
                                            @Value("${aifix.local-inference.endpoint:http://127.0.0.1:8091}") String endpoint,
                                            @Value("${aifix.local-inference.timeout-seconds:3}") int timeoutSeconds) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.endpoint = endpoint == null ? "" : endpoint.replaceAll("/+$", "");
        this.timeoutSeconds = Math.max(1, Math.min(timeoutSeconds, 30));
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(this.timeoutSeconds)).build();
    }

    public Map<String, Object> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("enabled", enabled);
        result.put("endpoint", endpoint);
        result.put("architecture", System.getProperty("os.arch"));
        result.put("operatingSystem", System.getProperty("os.name"));
        result.put("fallbackMode", "RULE_ENGINE");
        if (!enabled || endpoint.isBlank()) {
            result.put("available", true);
            result.put("remoteAvailable", false);
            result.put("mode", "RULE_ENGINE");
            return result;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint + "/health"))
                    .timeout(Duration.ofSeconds(timeoutSeconds)).GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            boolean remoteAvailable = response.statusCode() >= 200 && response.statusCode() < 300;
            result.put("available", true);
            result.put("remoteAvailable", remoteAvailable);
            result.put("mode", remoteAvailable ? "LOCAL_ONNX_HTTP" : "RULE_ENGINE_FALLBACK");
            if (remoteAvailable) result.put("details", objectMapper.readValue(response.body(), new TypeReference<Map<String, Object>>() {}));
            else result.put("warning", "本地推理服务健康检查异常，已切换内置规则模式");
        } catch (Exception exception) {
            result.put("available", true);
            result.put("remoteAvailable", false);
            result.put("mode", "RULE_ENGINE_FALLBACK");
            result.put("warning", "本地推理服务不可用，已切换内置规则模式");
        }
        return result;
    }

    public Map<String, Object> classify(String text) {
        String input = text == null ? "" : text.strip();
        if (enabled && !endpoint.isBlank()) {
            try {
                Map<String, Object> response = post("/classify", Map.of("text", input));
                response.putIfAbsent("mode", "LOCAL_ONNX_HTTP");
                return response;
            } catch (Exception ignored) {
                // Deterministic fallback is required for offline maintenance.
            }
        }
        String label = ruleLabel(input);
        return Map.of(
                "label", label,
                "confidence", input.isBlank() ? 0.2 : 0.72,
                "mode", enabled ? "RULE_ENGINE_FALLBACK" : "RULE_ENGINE",
                "keywords", matchedKeywords(input)
        );
    }

    public Map<String, Object> anomaly(Map<String, Object> request) {
        if (enabled && !endpoint.isBlank() && request.get("features") instanceof List<?>) {
            try {
                Map<String, Object> response = post("/anomaly", request);
                response.putIfAbsent("mode", "LOCAL_ONNX_HTTP");
                return response;
            } catch (Exception ignored) {
                // Fall through to deterministic threshold evaluation.
            }
        }
        double value = number(request.get("value"));
        Double min = nullableNumber(request.get("min"));
        Double max = nullableNumber(request.get("max"));
        boolean anomaly = (min != null && value < min) || (max != null && value > max);
        double severity = 0;
        if (min != null && value < min) severity = Math.min(1, (min - value) / Math.max(Math.abs(min), 1));
        if (max != null && value > max) severity = Math.min(1, (value - max) / Math.max(Math.abs(max), 1));
        return Map.of(
                "anomaly", anomaly,
                "severity", Math.round(severity * 1000.0) / 1000.0,
                "label", anomaly ? "OUT_OF_RANGE" : "NORMAL",
                "mode", "LOCAL_RULE_ANOMALY"
        );
    }

    private Map<String, Object> post(String path, Map<String, Object> body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint + path))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException("local inference HTTP " + response.statusCode());
        return new LinkedHashMap<>(objectMapper.readValue(response.body(), new TypeReference<Map<String, Object>>() {}));
    }

    private String ruleLabel(String input) {
        String value = input.toLowerCase(Locale.ROOT);
        if (contains(value, "振动", "异响", "轴承", "偏心")) return "MECHANICAL_VIBRATION";
        if (contains(value, "温升", "过热", "高温", "散热")) return "THERMAL";
        if (contains(value, "漏油", "泄漏", "压力", "流量")) return "FLUID_SYSTEM";
        if (contains(value, "短路", "断路", "电流", "电压", "跳闸")) return "ELECTRICAL";
        if (contains(value, "保养", "巡检", "润滑", "清洁")) return "PREVENTIVE_MAINTENANCE";
        return "GENERAL_MAINTENANCE";
    }

    private List<String> matchedKeywords(String input) {
        List<String> terms = List.of("振动", "异响", "轴承", "温升", "过热", "漏油", "压力", "电流", "电压", "保养", "巡检");
        return terms.stream().filter(input::contains).toList();
    }

    private boolean contains(String value, String... terms) {
        for (String term : terms) if (value.contains(term)) return true;
        return false;
    }

    private double number(Object value) {
        try { return Double.parseDouble(String.valueOf(value)); }
        catch (Exception exception) { return 0; }
    }

    private Double nullableNumber(Object value) {
        if (value == null || String.valueOf(value).isBlank()) return null;
        return number(value);
    }
}
