package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.dto.response.KnowledgeListItemResponse;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.KnowledgeDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge")
@Tag(name = "知识库查询", description = "前端联调用知识库列表查询接口")
public class KnowledgeController {

    private final KnowledgeDocumentService knowledgeDocumentService;

    public KnowledgeController(KnowledgeDocumentService knowledgeDocumentService) {
        this.knowledgeDocumentService = knowledgeDocumentService;
    }

    /**
     * 查询知识库列表。
     *
     * @param keyword 知识关键字
     * @param reviewStatus 审核状态，可用于只返回已审核知识
     * @return 统一响应包装的知识库列表
     */
    @GetMapping
    @Operation(
            summary = "查询知识库列表",
            description = "根据关键字查询知识库文档列表，返回真实数据库中的知识文档记录。"
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "查询成功",
            content = @Content(schema = @Schema(implementation = ApiResponse.class))
    )
    public ApiResponse<List<KnowledgeListItemResponse>> list(
            @Parameter(description = "知识标题/文件名/来源类型关键字", example = "DX-2025")
            @RequestParam(required = false) String keyword,
            @Parameter(description = "审核状态", example = "APPROVED")
            @RequestParam(required = false) String reviewStatus
    ) {
        return ApiResponse.success(knowledgeDocumentService.listForMvp(keyword, reviewStatus));
    }

    @PostMapping("/upload")
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "上传本地文件入库", description = "接收本地文件，解析文本后作为已审核知识保存。支持 .txt、.md、.pdf、.docx。")
    public ApiResponse<KnowledgeDocument> uploadLocalFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) Long deviceId
    ) {
        return ApiResponse.success(knowledgeDocumentService.uploadLocalFile(file, title, deviceId));
    }
}
