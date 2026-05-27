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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/workflow")
@Tag(name = "标准作业", description = "SOP 模板查询、执行记录和检修步骤接口")
public class SopController {

    private final SopService sopService;

    public SopController(SopService sopService) {
        this.sopService = sopService;
    }

    @GetMapping("/template")
    @Operation(summary = "查询 SOP 模板", description = "根据设备型号和点检级别查询 SOP 模板。")
    public ApiResponse<SopTemplate> getTemplate(
            @RequestParam @NotBlank String deviceModel,
            @RequestParam @NotBlank String inspectionLevel
    ) {
        return ApiResponse.success(sopService.getTemplate(deviceModel, inspectionLevel));
    }

    @GetMapping("/repair-steps")
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "获取检修步骤", description = "返回 SOP 模板解析后的检修步骤列表。")
    public ApiResponse<List<Map<String, String>>> repairSteps() {
        return ApiResponse.success(sopService.repairSteps());
    }

    @PostMapping("/generate-guide")
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "生成检修指南", description = "根据检修依据生成结构化维修指南。")
    public ApiResponse<List<Map<String, Object>>> generateGuide(@RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.success(sopService.generateGuide(body));
    }

    @PostMapping("/record")
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "提交 SOP 执行记录", description = "提交标准作业流程执行记录。")
    public ApiResponse<SopRecord> submitRecord(@Valid @RequestBody SubmitSopRecordRequest request) {
        return ApiResponse.success(sopService.submitRecord(request));
    }
}
