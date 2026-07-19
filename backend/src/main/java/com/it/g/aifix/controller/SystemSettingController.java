package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.SystemSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/system-settings")
@RequireRoles({RoleCodes.ADMINISTRATOR})
@Tag(name = "系统设置", description = "管理员读取和更新全系统配置")
public class SystemSettingController {

    private final SystemSettingService systemSettingService;

    public SystemSettingController(SystemSettingService systemSettingService) {
        this.systemSettingService = systemSettingService;
    }

    @GetMapping
    @Operation(summary = "读取系统设置")
    public ApiResponse<Map<String, Object>> getSettings() {
        return ApiResponse.success(systemSettingService.getSettings());
    }

    @PutMapping
    @Operation(summary = "保存系统设置")
    public ApiResponse<Map<String, Object>> updateSettings(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(systemSettingService.updateSettings(body));
    }
}
