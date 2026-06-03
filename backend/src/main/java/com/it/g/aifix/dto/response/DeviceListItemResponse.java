package com.it.g.aifix.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "设备列表项")
public record DeviceListItemResponse(
        @Schema(description = "设备ID", example = "1")
        Long id,
        @Schema(description = "设备编码", example = "DX-2025")
        String deviceCode,
        @Schema(description = "设备名称", example = "DX-2025 电机控制柜")
        String deviceName,
        @Schema(description = "设备型号", example = "DX-2025")
        String model,
        @Schema(description = "设备分类", example = "电气控制柜")
        String type,
        @Schema(description = "生产厂商或站点", example = "东线一号")
        String manufacturer,
        @Schema(description = "设备状态等级", example = "A")
        String level,
        @Schema(description = "状态码：1启用，0停用", example = "1")
        Integer status
) {
}
