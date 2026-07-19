package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.service.LocalLightweightInferenceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/local-inference")
public class LocalInferenceController {

    private final LocalLightweightInferenceService service;

    public LocalInferenceController(LocalLightweightInferenceService service) {
        this.service = service;
    }

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.success(service.health());
    }

    @PostMapping("/classify")
    public ApiResponse<Map<String, Object>> classify(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(service.classify(String.valueOf(body.getOrDefault("text", ""))));
    }

    @PostMapping("/anomaly")
    public ApiResponse<Map<String, Object>> anomaly(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(service.anomaly(body));
    }
}
