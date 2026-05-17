package com.it.g.aifix.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "审核列表项")
public record AuditListItemResponse(
        @Schema(description = "审核对象ID", example = "1")
        Long id,
        @Schema(description = "标题", example = "DX-2025 控制柜维护手册")
        String title,
        @Schema(description = "类型", example = "文档")
        String type,
        @Schema(description = "提交人", example = "张工")
        String submitter,
        @Schema(description = "提交时间", example = "2026-05-17 22:10:03")
        String time,
        @Schema(description = "审核状态", example = "待审核")
        String status
) {
}
