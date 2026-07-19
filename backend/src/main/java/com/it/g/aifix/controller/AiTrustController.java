package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.service.AiTrustService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai/trust")
public class AiTrustController {

    private final AiTrustService aiTrustService;

    public AiTrustController(AiTrustService aiTrustService) {
        this.aiTrustService = aiTrustService;
    }

    @PostMapping("/evaluate")
    public ApiResponse<Map<String, Object>> evaluate(@RequestBody TrustRequest request) {
        return ApiResponse.success(aiTrustService.evaluate(
                request.question(), request.answer(), request.evidences(), Boolean.TRUE.equals(request.degraded())
        ));
    }

    public record TrustRequest(String question, String answer, List<RagEvidence> evidences, Boolean degraded) {
    }
}
