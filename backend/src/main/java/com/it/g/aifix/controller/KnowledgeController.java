package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.response.KnowledgeListItemResponse;
import com.it.g.aifix.service.KnowledgeDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(knowledgeDocumentService.listForMvp(keyword));
    }
}
