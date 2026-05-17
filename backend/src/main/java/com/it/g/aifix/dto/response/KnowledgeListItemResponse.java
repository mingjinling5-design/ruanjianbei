package com.it.g.aifix.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "知识库列表项")
public record KnowledgeListItemResponse(
        @Schema(description = "知识文档ID", example = "1")
        Long id,
        @Schema(description = "知识标题", example = "DX-2025 控制柜维护手册")
        String title,
        @Schema(description = "关联设备型号", example = "DX-2025")
        String device,
        @Schema(description = "文件类型", example = "PDF")
        String type,
        @Schema(description = "审核状态", example = "PENDING")
        String status,
        @Schema(description = "解析状态", example = "UPLOADED")
        String parseStatus,
        @Schema(description = "向量化状态", example = "NOT_INDEXED")
        String vectorStatus,
        @Schema(description = "文件访问地址", example = "/files/example.pdf")
        String fileUrl,
        @Schema(description = "创建时间")
        LocalDateTime createdAt
) {
}
