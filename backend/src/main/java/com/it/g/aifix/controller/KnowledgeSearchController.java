package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.KnowledgeSearchResponse;
import com.it.g.aifix.dto.VisualImageSearchResponse;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchRequest;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchResponse;
import com.it.g.aifix.service.KnowledgeSearchService;
import com.it.g.aifix.service.VisualImageSearchService;
import com.it.g.aifix.service.UnifiedKnowledgeSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/knowledge/search")
@Tag(name = "Knowledge Search", description = "Knowledge base search APIs")
public class KnowledgeSearchController {

    private final KnowledgeSearchService knowledgeSearchService;
    private final VisualImageSearchService visualImageSearchService;
    private final UnifiedKnowledgeSearchService unifiedKnowledgeSearchService;

    public KnowledgeSearchController(
            KnowledgeSearchService knowledgeSearchService,
            UnifiedKnowledgeSearchService unifiedKnowledgeSearchService,
            VisualImageSearchService visualImageSearchService
    ) {
        this.knowledgeSearchService = knowledgeSearchService;
        this.unifiedKnowledgeSearchService = unifiedKnowledgeSearchService;
        this.visualImageSearchService = visualImageSearchService;
    }


    @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "以图搜图（视觉向量检索）", description = "上传图片 -> 视觉 embedding -> 视觉集合 ANN，返回视觉相似图片（含预览/页码/分数）；可选 text/deviceModel/topK，视觉模型不可用时按配置回退描述向量检索。")
    public ApiResponse<VisualImageSearchResponse> searchImage(
            @RequestParam("image") MultipartFile image,
            @RequestParam(required = false) String text,
            @RequestParam(required = false) String deviceModel,
            @RequestParam(required = false) Integer topK
    ) {
        return ApiResponse.success(visualImageSearchService.search(image, text, deviceModel, topK));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Legacy multimodal knowledge search", description = "Compatibility endpoint for text, image, and device-model search.")
    public ApiResponse<KnowledgeSearchResponse> search(
            @RequestParam(required = false) String text,
            @RequestParam(required = false) String deviceModel,
            @RequestParam(required = false) Long documentId,
            @RequestParam(required = false) String fileType,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) Integer topK,
            @RequestPart(required = false) MultipartFile image
    ) {
        return ApiResponse.success(knowledgeSearchService.search(text, image, deviceModel, documentId, fileType, sourceType, topK));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Unified knowledge search", description = "One endpoint for vector, keyword, exact, and hybrid knowledge search.")
    public ApiResponse<UnifiedKnowledgeSearchResponse> searchByJson(
            @Valid @RequestBody UnifiedKnowledgeSearchRequest request
    ) {
        return ApiResponse.success(unifiedKnowledgeSearchService.search(request));
    }
}

