package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchRequest;
import com.it.g.aifix.service.UnifiedKnowledgeSearchService;
import com.it.g.aifix.util.CommonUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/search")
@Tag(name = "检索", description = "多模态知识检索接口")
public class SearchController {

    private final UnifiedKnowledgeSearchService unifiedKnowledgeSearchService;

    public SearchController(UnifiedKnowledgeSearchService unifiedKnowledgeSearchService) {
        this.unifiedKnowledgeSearchService = unifiedKnowledgeSearchService;
    }

    @PostMapping("/multimodal")
    @Operation(summary = "多模态检索", description = "支持文本、设备型号和图片的聚合检索。")
    public ApiResponse<List<Map<String, Object>>> multimodalSearch(
            @RequestParam(required = false) String text,
            @RequestParam(required = false) String deviceModel,
            @RequestParam(required = false) Integer topK,
            @RequestParam(required = false) MultipartFile image,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        Map<String, Object> payload = body == null ? new LinkedHashMap<>() : new LinkedHashMap<>(body);
        if (text != null && !text.isBlank()) {
            payload.putIfAbsent("query", text);
        }
        if (deviceModel != null && !deviceModel.isBlank()) {
            payload.putIfAbsent("deviceModel", deviceModel);
        }
        if (topK != null) {
            payload.putIfAbsent("topK", topK);
        }
        Object queryValue = payload.get("query");
        if (queryValue == null || String.valueOf(queryValue).isBlank()) {
            queryValue = payload.get("keyword");
        }
        UnifiedKnowledgeSearchRequest request = new UnifiedKnowledgeSearchRequest(
                String.valueOf(queryValue == null ? "" : queryValue),
                String.valueOf(payload.getOrDefault("mode", "hybrid")),
                CommonUtils.asStringList(payload.get("searchTypes")),
                CommonUtils.asStringOrNull(payload.get("deviceModel")),
                CommonUtils.asLongList(payload.get("documentIds")),
                CommonUtils.asLong(payload.get("documentId")),
                CommonUtils.asStringList(payload.get("fileTypes")),
                CommonUtils.asStringOrNull(payload.get("fileType")),
                CommonUtils.asStringList(payload.get("sourceTypes")),
                CommonUtils.asStringOrNull(payload.get("sourceType")),
                CommonUtils.asInteger(payload.get("topK")),
                CommonUtils.asInteger(payload.get("imageTopK")),
                CommonUtils.asBoolean(payload.get("withHighlights"))
        );
        return ApiResponse.success(convert(unifiedKnowledgeSearchService.search(request)));
    }

    private List<Map<String, Object>> convert(com.it.g.aifix.dto.UnifiedKnowledgeSearchResponse response) {
        if (response == null || response.results() == null) {
            return List.of();
        }
        return response.results().stream()
                .map(result -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("title", result.title() == null ? "" : result.title());
                    item.put("desc", result.snippet() == null ? "" : result.snippet());
                    item.put("tags", List.of());
                    return item;
                })
                .toList();
    }
}
