package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.RejectRequest;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.KnowledgeDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/knowledge/documents")
@Tag(name = "知识文档", description = "知识文档上传、查询与审核接口")
public class KnowledgeDocumentController {

    private final KnowledgeDocumentService knowledgeDocumentService;

    public KnowledgeDocumentController(KnowledgeDocumentService knowledgeDocumentService) {
        this.knowledgeDocumentService = knowledgeDocumentService;
    }

    @PostMapping
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "上传知识文档", description = "上传知识文档文件并写入文档元数据，进入审核流程。")
    public ApiResponse<KnowledgeDocument> upload(
            @RequestParam @NotBlank String title,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) Long deviceId,
            @RequestPart("file") MultipartFile file
    ) {
        return ApiResponse.success(knowledgeDocumentService.upload(title, sourceType, deviceId, file));
    }

    @GetMapping
    @Operation(summary = "查询知识文档列表", description = "按审核状态筛选知识文档列表。")
    public ApiResponse<List<KnowledgeDocument>> list(@RequestParam(required = false) String reviewStatus) {
        return ApiResponse.success(knowledgeDocumentService.list(reviewStatus));
    }

    @GetMapping("/{id}")
    @Operation(summary = "View knowledge document detail", description = "Return metadata for one knowledge document.")
    public ApiResponse<KnowledgeDocument> detail(@PathVariable Long id) {
        return ApiResponse.success(knowledgeDocumentService.detail(id));
    }

    @PostMapping("/{id}/reindex")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Reindex knowledge document", description = "Creates a fresh parse or text-index task after an indexing failure or provider change.")
    public ApiResponse<KnowledgeDocument> reindex(@PathVariable Long id) {
        return ApiResponse.success(knowledgeDocumentService.reindex(id));
    }

    @PostMapping("/batch")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Batch operate knowledge documents", description = "Approve, reject, or delete selected knowledge documents.")
    public ApiResponse<Map<String, Object>> batch(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(knowledgeDocumentService.batch(body));
    }

    @PostMapping("/{id}/approve")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "通过知识文档审核", description = "审核通过指定知识文档，并记录审核备注。")
    public ApiResponse<KnowledgeDocument> approve(
            @PathVariable Long id,
            @RequestParam(required = false) String remark
    ) {
        return ApiResponse.success(knowledgeDocumentService.approve(id, remark));
    }

    @PostMapping("/{id}/reject")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "驳回知识文档审核", description = "驳回指定知识文档，并记录驳回原因与备注。")
    public ApiResponse<KnowledgeDocument> reject(@PathVariable Long id, @Valid @org.springframework.web.bind.annotation.RequestBody RejectRequest request) {
        return ApiResponse.success(knowledgeDocumentService.reject(id, request.reason(), request.remark()));
    }
}
