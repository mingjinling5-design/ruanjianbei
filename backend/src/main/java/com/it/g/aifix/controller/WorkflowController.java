package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.service.WorkflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/workflow")
@Tag(name = "\u68c0\u4fee\u6d41\u7a0b")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @GetMapping("/repair-steps")
    @Operation(summary = "\u83b7\u53d6\u68c0\u4fee\u6b65\u9aa4\u6a21\u677f", description = "\u8fd4\u56de\u6807\u51c6\u5316\u68c0\u4fee\u6b65\u9aa4\u6a21\u677f\u3002")
    public ApiResponse<List<Map<String, String>>> repairSteps() {
        return ApiResponse.success(workflowService.repairSteps());
    }

    @PostMapping("/generate-guide")
    @Operation(summary = "\u751f\u6210\u68c0\u4fee\u6307\u5357", description = "\u6839\u636e\u68c0\u4fee\u4f9d\u636e\u751f\u6210\u5206\u6b65\u68c0\u4fee\u6307\u5f15\u3002")
    public ApiResponse<List<Map<String, Object>>> generateGuide(@RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.success(workflowService.generateGuide(body));
    }
}
