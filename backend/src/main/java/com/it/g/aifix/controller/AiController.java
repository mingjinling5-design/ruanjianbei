package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.ChatRequest;
import com.it.g.aifix.dto.EmbeddingRequest;
import com.it.g.aifix.dto.VisionRequest;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.model.LanguageModelService;
import com.it.g.aifix.service.model.VisionModelService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final LanguageModelService languageModelService;
    private final EmbeddingModelService embeddingModelService;
    private final VisionModelService visionModelService;

    public AiController(
            LanguageModelService languageModelService,
            EmbeddingModelService embeddingModelService,
            VisionModelService visionModelService
    ) {
        this.languageModelService = languageModelService;
        this.embeddingModelService = embeddingModelService;
        this.visionModelService = visionModelService;
    }

    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@Valid @RequestBody ChatRequest request) {
        return languageModelService.streamChat(request.conversationId(), request.prompt());
    }

    @PostMapping("/chat/stream")
    public SseEmitter streamChat(@Valid @RequestBody ChatRequest request) {
        return languageModelService.streamChat(request.conversationId(), request.prompt());
    }

    @PostMapping("/embedding")
    public ApiResponse<Map<String, Object>> embedding(@Valid @RequestBody EmbeddingRequest request) {
        List<Double> vector = embeddingModelService.embedText(request.text());
        return ApiResponse.success(Map.of("dimension", vector.size(), "embedding", vector));
    }

    @PostMapping("/vision/extract")
    public ApiResponse<Map<String, String>> extractFromImage(@Valid @RequestBody VisionRequest request) {
        return ApiResponse.success(Map.of("content", visionModelService.extractTextFromImage(request.imageUrl(), request.prompt())));
    }
}
