package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.CreateDeviceRequest;
import com.it.g.aifix.dto.DeviceBatchRequest;
import com.it.g.aifix.dto.response.DeviceListItemResponse;
import com.it.g.aifix.dto.response.DeviceStatisticsResponse;
import com.it.g.aifix.dto.response.PageResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.DeviceConditionService;
import com.it.g.aifix.service.DeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "设备管理", description = "设备资产台账、筛选、统计、批量操作与导出接口")
public class DeviceController {

    private final DeviceService deviceService;
    private final DeviceConditionService deviceConditionService;

    public DeviceController(DeviceService deviceService, DeviceConditionService deviceConditionService) {
        this.deviceService = deviceService;
        this.deviceConditionService = deviceConditionService;
    }

    @PostMapping("/devices")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    @Operation(summary = "创建设备", security = @SecurityRequirement(name = "Authorization"))
    public ApiResponse<Device> create(@Valid @RequestBody CreateDeviceRequest request) {
        return ApiResponse.success(deviceService.create(request));
    }

    @GetMapping(value = "/devices", params = "page")
    @Operation(summary = "分页查询设备", description = "支持多条件组合过滤和分页。")
    public ApiResponse<PageResponse<DeviceListItemResponse>> listPage(
            @RequestParam(required = false) Map<String, Object> params
    ) {
        return ApiResponse.success(deviceService.listPage(params == null ? Map.of() : params));
    }

    @GetMapping("/devices")
    @Operation(summary = "查询设备列表", description = "兼容旧前端，未传 page 时返回数组。")
    public ApiResponse<List<DeviceListItemResponse>> list(
            @Parameter(description = "设备关键字，可匹配名称、型号、编号", example = "DX-2025")
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(deviceService.list(keyword));
    }

    @GetMapping("/devices/{id}")
    @Operation(summary = "查询设备详情")
    public ApiResponse<Device> getById(@PathVariable Long id) {
        return ApiResponse.success(deviceService.getById(id));
    }

    @PutMapping("/devices/{id}")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    @Operation(summary = "编辑设备")
    public ApiResponse<Device> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(deviceService.update(id, body));
    }

    @DeleteMapping("/devices/{id}")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    @Operation(summary = "删除设备", description = "逻辑删除设备，保留历史关联。")
    public ApiResponse<Map<String, Object>> delete(@PathVariable Long id) {
        return ApiResponse.success(deviceService.delete(id));
    }

    @PostMapping("/devices/batch")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    @Operation(summary = "批量操作设备", description = "action 支持 edit、status、delete。")
    public ApiResponse<Map<String, Object>> batch(@RequestBody DeviceBatchRequest request) {
        return ApiResponse.success(deviceService.batch(request));
    }

    @GetMapping("/devices/export")
    @Operation(summary = "导出设备台账", description = "按当前筛选条件导出 CSV 或 XLSX。format=csv/xlsx")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Map<String, Object> params) {
        DeviceService.ExportFile file = deviceService.export(params == null ? Map.of() : params);
        String encodedName = URLEncoder.encode(file.filename(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedName)
                .body(file.bytes());
    }

    @GetMapping("/devices/statistics")
    @Operation(summary = "设备统计", description = "返回仪表卡、状态概览、类型分布、保养到期分布。")
    public ApiResponse<DeviceStatisticsResponse> statistics(@RequestParam(required = false) Map<String, Object> params) {
        return ApiResponse.success(deviceService.statistics(params == null ? Map.of() : params));
    }

    @PostMapping("/devices/{id}/attachments")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    @Operation(summary = "上传设备附件", description = "支持图片、PDF、Office、TXT、MD，限制 20MB。")
    public ApiResponse<Device> uploadAttachment(@PathVariable Long id, @RequestPart("file") MultipartFile file) {
        return ApiResponse.success(deviceService.uploadAttachment(id, file));
    }

    @GetMapping("/devices/{id}/health")
    @Operation(summary = "设备健康摘要")
    public ApiResponse<Map<String, Object>> health(@PathVariable Long id) {
        return ApiResponse.success(deviceConditionService.health(id));
    }

    @GetMapping("/equipment/models")
    @Operation(summary = "获取设备型号列表")
    public ApiResponse<List<Map<String, String>>> equipmentModels() {
        return ApiResponse.success(deviceService.listEquipmentModels());
    }
}
