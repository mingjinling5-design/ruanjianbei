package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.KnowledgeGraphService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/knowledge/graph")
@Tag(name = "Knowledge Graph", description = "Lightweight entity and relation graph for approved maintenance knowledge")
public class KnowledgeGraphController {
    private final KnowledgeGraphService knowledgeGraphService;

    public KnowledgeGraphController(KnowledgeGraphService knowledgeGraphService) {
        this.knowledgeGraphService = knowledgeGraphService;
    }

    @GetMapping
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Query knowledge graph")
    public ApiResponse<Map<String, Object>> graph(
            @RequestParam(required = false) Long documentId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer limit
    ) {
        return ApiResponse.success(knowledgeGraphService.graph(documentId, keyword, limit));
    }

    @PostMapping("/{documentId}/rebuild")
    @RequireRoles({RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Rebuild graph for approved document")
    public ApiResponse<Map<String, Object>> rebuild(@PathVariable Long documentId) {
        return ApiResponse.success(knowledgeGraphService.rebuildDocument(documentId));
    }
}
