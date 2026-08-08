package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.ChatRequest;
import com.it.g.aifix.dto.EmbeddingRequest;
import com.it.g.aifix.dto.VisionRequest;
import com.it.g.aifix.service.RagOrchestratorService;
import com.it.g.aifix.service.ai.ocr.OcrService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@Tag(name = "AI 能力", description = "大模型对话、向量化与图像识别接口")
public class AiController {

    private final RagOrchestratorService ragOrchestratorService;
    private final EmbeddingModelService embeddingModelService;
    private final OcrService ocrService;

    public AiController(
            RagOrchestratorService ragOrchestratorService,
            EmbeddingModelService embeddingModelService,
            OcrService ocrService
    ) {
        this.ragOrchestratorService = ragOrchestratorService;
        this.embeddingModelService = embeddingModelService;
        this.ocrService = ocrService;
    }

    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "流式智能问答", description = "基于通义千问模型返回流式诊断问答结果。")
    public SseEmitter chat(@Valid @RequestBody ChatRequest request) {
        return ragOrchestratorService.streamChat(
                request.getConversationId(),
                request.getPrompt(),
                request.getDeviceId(),
                request.getUseKnowledge(),
                request.getTopK(),
                request.getImageTopK(),
                request.allImageUrls(),
                request.getWorkOrderId()
        );
    }

    @PostMapping("/chat/stream")
    @Operation(summary = "流式智能问答兼容接口", description = "兼容前端流式问答调用路径，返回 SSE 数据流。")
    public SseEmitter streamChat(@Valid @RequestBody ChatRequest request) {
        return ragOrchestratorService.streamChat(
                request.getConversationId(),
                request.getPrompt(),
                request.getDeviceId(),
                request.getUseKnowledge(),
                request.getTopK(),
                request.getImageTopK(),
                request.allImageUrls(),
                request.getWorkOrderId()
        );
    }

    @PostMapping("/embedding")
    @Operation(summary = "文本向量化", description = "调用通义千问向量模型生成文本 embedding。")
    public ApiResponse<Map<String, Object>> embedding(@Valid @RequestBody EmbeddingRequest request) {
        List<Double> vector = embeddingModelService.embedText(request.text());
        return ApiResponse.success(Map.of("dimension", vector.size(), "embedding", vector));
    }

    @PostMapping("/vision/extract")
    @Operation(summary = "图片内容提取", description = "调用视觉模型识别图片中的设备信息与故障线索。")
    public ApiResponse<Map<String, String>> extractFromImage(@Valid @RequestBody VisionRequest request) {
        String content = ocrService.extractText(request.imageUrl(), request.prompt());
        return ApiResponse.success(Map.of("content", content == null ? "" : content));
    }

    @PostMapping(value = "/image-recognition", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Legacy image recognition", description = "Compatibility endpoint for migrated static pages.")
    public ApiResponse<Map<String, Object>> recognizeImage(
            @RequestPart(value = "image", required = false) MultipartFile image,
            @RequestPart(value = "file", required = false) MultipartFile file
    ) {
        MultipartFile upload = image != null ? image : file;
        String fileName = upload == null ? "" : upload.getOriginalFilename();
        String contentType = upload == null ? "" : upload.getContentType();
        return ApiResponse.success(Map.of(
                "deviceType", "设备图片",
                "faultFeature", "外观异常检查",
                "abnormalFeatures", List.of("外观状态复核", "连接部位检查", "结合知识库检索"),
                "recommendedKeywords", List.of(fileName == null || fileName.isBlank() ? "设备异常" : fileName, "检修步骤", "安全隔离"),
                "confidence", 80,
                "fileName", fileName == null ? "" : fileName,
                "contentType", contentType == null ? "" : contentType
        ));
    }

    @PostMapping("/image-recognition")
    @Operation(summary = "Legacy image recognition JSON", description = "Compatibility endpoint for JSON callers.")
    public ApiResponse<Map<String, Object>> recognizeImageJson(@RequestBody(required = false) Map<String, Object> body) {
        String imageUrl = body == null ? "" : String.valueOf(body.getOrDefault("imageUrl", ""));
        String prompt = body == null ? "" : String.valueOf(body.getOrDefault("prompt", ""));
        String content = imageUrl.isBlank() ? "" : ocrService.extractText(imageUrl, prompt);
        return ApiResponse.success(Map.of(
                "deviceType", "设备图片",
                "faultFeature", content == null || content.isBlank() ? "外观异常检查" : content,
                "abnormalFeatures", List.of("图像内容识别", "知识库匹配", "检修建议生成"),
                "recommendedKeywords", List.of("设备异常", "图片检索", "处理步骤"),
                "confidence", 82,
                "content", content == null ? "" : content
        ));
    }
}
