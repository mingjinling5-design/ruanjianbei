package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchRequest;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchResponse;
import com.it.g.aifix.service.UnifiedKnowledgeSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
@RequestMapping("/api")
@Tag(name = "\u77e5\u8bc6\u68c0\u7d22")
public class SearchController {

    private static final Logger log = LoggerFactory.getLogger(SearchController.class);

    private final UnifiedKnowledgeSearchService unifiedKnowledgeSearchService;

    public SearchController(UnifiedKnowledgeSearchService unifiedKnowledgeSearchService) {
        this.unifiedKnowledgeSearchService = unifiedKnowledgeSearchService;
    }

    @PostMapping("/search/multimodal")
    @Operation(summary = "\u591a\u6a21\u6001\u68c0\u7d22", description = "\u652f\u6301\u6587\u672c\u3001\u8bbe\u5907\u578b\u53f7\u4e0e\u56fe\u7247\u7684\u805a\u5408\u68c0\u7d22\u63a5\u53e3\u3002")
    public ApiResponse<List<Map<String, Object>>> multimodalSearch(
            @RequestParam(required = false) String text,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String deviceModel,
            @RequestParam(required = false) Integer topK,
            @RequestParam(required = false) MultipartFile image,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        Object bodyText = body == null ? null : body.getOrDefault("query", body.getOrDefault("text", body.get("keyword")));
        String requestText = text != null ? text : query;
        String keyword = requestText != null ? requestText : String.valueOf(bodyText == null ? "" : bodyText);
        String model = deviceModel;
        Integer effectiveTopK = topK;
        if (model == null && body != null) {
            model = String.valueOf(body.getOrDefault("model", body.getOrDefault("deviceModel", "")));
            if (model.isBlank()) model = null;
        }
        if (effectiveTopK == null && body != null) {
            Object tk = body.get("topK");
            if (tk instanceof Number n) effectiveTopK = n.intValue();
        }

        if (keyword == null || keyword.isBlank()) keyword = "\u8bbe\u5907\u5f02\u5e38";
        int finalTopK = (effectiveTopK == null || effectiveTopK <= 0) ? 10 : Math.min(effectiveTopK, 20);
        try {
            UnifiedKnowledgeSearchRequest request = new UnifiedKnowledgeSearchRequest(
                    keyword, "hybrid", null, model,
                    null, null, null, null, null, null,
                    finalTopK, null, null);
            UnifiedKnowledgeSearchResponse response = unifiedKnowledgeSearchService.search(request);
            if (response.results() == null) {
                return ApiResponse.success(List.of());
            }
            List<Map<String, Object>> results = response.results().stream()
                    .map(r -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("id", r.documentId() != null ? r.documentId() : r.chunkId());
                        item.put("documentId", r.documentId());
                        item.put("chunkId", r.chunkId());
                        item.put("imageId", r.imageId());
                        item.put("pageNo", r.pageNumber());
                        item.put("pageNumber", r.pageNumber());
                        item.put("title", r.title() != null ? r.title() : "");
                        String snippet = r.snippet() != null ? r.snippet() : "";
                        item.put("desc", snippet.length() > 200 ? snippet.substring(0, 200) : snippet);
                        item.put("source", r.sourceType());
                        item.put("score", r.score());
                        item.put("sourceUrl", r.sourceUrl());
                        item.put("viewerUrl", r.viewerUrl());
                        item.put("tags", r.sourceType() == null ? List.of() : List.of(r.sourceType()));
                        return item;
                    })
                    .toList();
            return ApiResponse.success(results);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Multimodal search failed", e);
            throw BusinessException.internalError("多模态检索失败：知识库检索服务不可用，请检查后端日志和 Milvus/Zilliz 状态");
        }
    }
}
