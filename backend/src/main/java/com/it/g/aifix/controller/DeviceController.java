package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.CreateDeviceRequest;
import com.it.g.aifix.dto.response.DeviceListItemResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.DeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "设备管理", description = "设备增删查基础接口")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    /**
     * 创建设备。
     *
     * @param request 设备创建请求
     * @return 统一响应包装的设备实体
     */
    @PostMapping("/devices")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    @Operation(
            summary = "创建设备",
            description = "写入设备基础信息，返回新建设备实体。",
            security = @SecurityRequirement(name = "Authorization")
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "创建设备成功",
            content = @Content(schema = @Schema(implementation = ApiResponse.class))
    )
    public ApiResponse<Device> create(@Valid @RequestBody CreateDeviceRequest request) {
        return ApiResponse.success(deviceService.create(request));
    }

    /**
     * 查询设备列表。
     *
     * @param keyword 设备关键字
     * @return 统一响应包装的设备列表
     */
    @GetMapping("/devices")
    @Operation(
            summary = "查询设备列表",
            description = "根据关键字模糊匹配设备名称、型号、编码，返回真实数据库中的设备列表。"
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "查询成功",
            content = @Content(schema = @Schema(implementation = ApiResponse.class))
    )
    public ApiResponse<List<DeviceListItemResponse>> list(
            @Parameter(description = "设备关键字，可匹配名称、型号、编码", example = "DX-2025")
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(deviceService.list(keyword));
    }

    /**
     * 查询设备详情。
     *
     * @param id 设备ID
     * @return 统一响应包装的设备详情
     */
    @GetMapping("/devices/{id}")
    @Operation(summary = "查询设备详情", description = "根据设备ID查询设备详情。")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "查询成功",
            content = @Content(schema = @Schema(implementation = ApiResponse.class))
    )
    public ApiResponse<Device> getById(
            @Parameter(description = "设备ID", example = "1")
            @PathVariable Long id
    ) {
        return ApiResponse.success(deviceService.getById(id));
    }

    @PutMapping("/devices/{id}")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    @Operation(summary = "Update device", description = "Compatibility endpoint for migrated admin device management.")
    public ApiResponse<Device> update(
            @Parameter(description = "Device ID", example = "1")
            @PathVariable Long id,
            @RequestBody Map<String, Object> body
    ) {
        return ApiResponse.success(deviceService.update(id, body));
    }

    @GetMapping("/devices/{id}/health")
    @Operation(summary = "Device health", description = "Compatibility health summary for migrated device detail pages.")
    public ApiResponse<Map<String, Object>> health(
            @Parameter(description = "Device ID", example = "1")
            @PathVariable Long id
    ) {
        return ApiResponse.success(deviceService.health(id));
    }

    @GetMapping("/equipment/models")
    @Operation(summary = "获取设备型号列表", description = "返回前端下拉选择使用的设备型号列表。")
    public ApiResponse<List<Map<String, String>>> equipmentModels() {
        return ApiResponse.success(deviceService.listEquipmentModels());
    }
}
