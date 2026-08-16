package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.SubmitSopRecordRequest;
import com.it.g.aifix.entity.SopRecord;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.SopService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/sop")
@Tag(name = "标准作业", description = "SOP 模板查询与执行记录接口")
public class SopController {

    private final SopService sopService;

    public SopController(SopService sopService) {
        this.sopService = sopService;
    }

    @GetMapping("/template")
    @Operation(summary = "查询 SOP 模板（级联兜底）", description = "按 设备型号+检修等级 → 设备型号通用 → 设备族 → 任务类型 → 通用安全基线 的顺序返回已发布模板；均缺失时返回内置通用安全基线（missing=true）。")
    public ApiResponse<Map<String, Object>> getTemplate(
            @RequestParam @NotBlank String deviceModel,
            @RequestParam @NotBlank String inspectionLevel,
            @RequestParam(required = false) String deviceFamily,
            @RequestParam(required = false) String taskType
    ) {
        return ApiResponse.success(sopService.getTemplate(deviceModel, inspectionLevel, deviceFamily, taskType));
    }

    @PostMapping("/record")
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "提交 SOP 执行记录", description = "提交标准作业流程执行记录。")
    public ApiResponse<SopRecord> submitRecord(@Valid @RequestBody SubmitSopRecordRequest request) {
        return ApiResponse.success(sopService.submitRecord(request));
    }
}
