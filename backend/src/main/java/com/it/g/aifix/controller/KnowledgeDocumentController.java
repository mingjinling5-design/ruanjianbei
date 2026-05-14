package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.RejectRequest;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.KnowledgeDocumentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge/documents")
public class KnowledgeDocumentController {

    private final KnowledgeDocumentService knowledgeDocumentService;

    public KnowledgeDocumentController(KnowledgeDocumentService knowledgeDocumentService) {
        this.knowledgeDocumentService = knowledgeDocumentService;
    }

    @PostMapping
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    public ApiResponse<KnowledgeDocument> upload(
            @RequestParam @NotBlank String title,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) Long deviceId,
            @RequestPart("file") MultipartFile file
    ) {
        return ApiResponse.success(knowledgeDocumentService.upload(title, sourceType, deviceId, file));
    }

    @GetMapping
    public ApiResponse<List<KnowledgeDocument>> list(@RequestParam(required = false) String reviewStatus) {
        return ApiResponse.success(knowledgeDocumentService.list(reviewStatus));
    }

    @PostMapping("/{id}/approve")
    @RequireRoles({RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    public ApiResponse<KnowledgeDocument> approve(
            @PathVariable Long id,
            @RequestParam(required = false) String remark
    ) {
        return ApiResponse.success(knowledgeDocumentService.approve(id, remark));
    }

    @PostMapping("/{id}/reject")
    @RequireRoles({RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    public ApiResponse<KnowledgeDocument> reject(@PathVariable Long id, @Valid @org.springframework.web.bind.annotation.RequestBody RejectRequest request) {
        return ApiResponse.success(knowledgeDocumentService.reject(id, request.reason(), request.remark()));
    }
}
