package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.WorkOrderService;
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
import java.util.Map;

@RestController
@RequestMapping("/api/work-orders")
@Tag(name = "工单管理", description = "工单列表、详情、创建和智能提交接口")
public class WorkOrderController {

    private final WorkOrderService workOrderService;

    public WorkOrderController(WorkOrderService workOrderService) {
        this.workOrderService = workOrderService;
    }

    @GetMapping
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "查询工单列表", description = "按状态和关键字查询工单列表。")
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(workOrderService.list(status, keyword));
    }

    @GetMapping("/my")
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "查询我的工单", description = "查询当前用户可见的工单列表。")
    public ApiResponse<List<Map<String, Object>>> myWorkOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(workOrderService.listByUser(UserContextHolder.get().username(), status, keyword));
    }

    @GetMapping("/{id}")
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "查询工单详情", description = "根据工单 ID 或工单号查询详情。")
    public ApiResponse<Map<String, Object>> detail(@PathVariable String id) {
        return ApiResponse.success(workOrderService.detail(id));
    }

    @PostMapping
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "创建工单", description = "根据提交信息创建工单。")
    public ApiResponse<Map<String, Object>> create(@Valid @RequestBody Map<String, Object> body) {
        return ApiResponse.success(workOrderService.create(body));
    }

    @PostMapping("/smart-submit")
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "智能提交工单", description = "基于 AI 处理总结生成并提交工单。")
    public ApiResponse<Map<String, Object>> smartSubmit(@Valid @RequestBody Map<String, Object> body) {
        return ApiResponse.success(workOrderService.smartSubmit(body));
    }

    @PostMapping("/summary")
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "生成工单总结", description = "根据处理过程生成工单总结。")
    public ApiResponse<Map<String, Object>> summary(@Valid @RequestBody Map<String, Object> body) {
        return ApiResponse.success(workOrderService.summary(body));
    }
}
