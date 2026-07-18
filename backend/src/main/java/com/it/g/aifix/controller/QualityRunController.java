package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.QualityRunIngestRequest;
import com.it.g.aifix.dto.response.QualityRunResponse;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.eval.QualityRunService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/eval/runs")
@RequireRoles(RoleCodes.ADMINISTRATOR)
@Tag(name = "检索质量回归", description = "归档并查询可重复的检索质量回归结果")
public class QualityRunController {

    private final QualityRunService qualityRunService;

    public QualityRunController(QualityRunService qualityRunService) {
        this.qualityRunService = qualityRunService;
    }

    @PostMapping
    @Operation(summary = "归档质量回归结果")
    public ApiResponse<QualityRunResponse> ingest(@Valid @RequestBody QualityRunIngestRequest request) {
        return ApiResponse.success(qualityRunService.ingest(request));
    }

    @GetMapping
    @Operation(summary = "查询最近的质量回归记录")
    public ApiResponse<List<QualityRunResponse>> list(@RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.success(qualityRunService.list(limit));
    }

    @GetMapping("/latest")
    @Operation(summary = "查询最近一次质量回归结果")
    public ApiResponse<QualityRunResponse> latest() {
        return ApiResponse.success(qualityRunService.latest());
    }

    @GetMapping("/{runId}")
    @Operation(summary = "查询质量回归详情")
    public ApiResponse<QualityRunResponse.Detail> detail(@PathVariable String runId) {
        return ApiResponse.success(qualityRunService.detail(runId));
    }
}
