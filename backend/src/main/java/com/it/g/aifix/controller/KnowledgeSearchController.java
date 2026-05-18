package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.KnowledgeSearchResponse;
import com.it.g.aifix.service.KnowledgeSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/knowledge/search")
@Tag(name = "知识检索", description = "知识库文本检索与多模态检索接口")
public class KnowledgeSearchController {

    private final KnowledgeSearchService knowledgeSearchService;

    public KnowledgeSearchController(KnowledgeSearchService knowledgeSearchService) {
        this.knowledgeSearchService = knowledgeSearchService;
    }

    @PostMapping
    @Operation(summary = "多模态知识检索", description = "支持文本、设备型号和图片输入的知识检索接口。")
    public ApiResponse<KnowledgeSearchResponse> search(
            @RequestParam(required = false) String text,
            @RequestParam(required = false) String deviceModel,
            @RequestParam(required = false) Integer topK,
            @RequestPart(required = false) MultipartFile image
    ) {
        return ApiResponse.success(knowledgeSearchService.search(text, image, deviceModel, topK));
    }

    @PostMapping(consumes = "application/json")
    @Operation(summary = "JSON 文本知识检索", description = "通过 JSON 请求体提交检索关键词和设备型号进行知识检索。")
    public ApiResponse<KnowledgeSearchResponse> searchByJson(@RequestBody(required = false) Map<String, Object> body) {
        String text = body == null ? null : String.valueOf(body.getOrDefault("text", ""));
        String deviceModel = body == null ? null : String.valueOf(body.getOrDefault("deviceModel", body.getOrDefault("model", "")));
        Integer topK = null;
        if (body != null && body.get("topK") != null) {
            topK = Integer.valueOf(String.valueOf(body.get("topK")));
        }
        return ApiResponse.success(knowledgeSearchService.search(text, null, deviceModel, topK));
    }
}
