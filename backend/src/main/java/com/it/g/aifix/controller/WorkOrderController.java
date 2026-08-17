package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.AgentOrchestratorService;
import com.it.g.aifix.service.WorkOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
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
@Tag(name = "工单管理", description = "工单创建、查询、总结及智能提交接口")
public class WorkOrderController {

    private final WorkOrderService workOrderService;
    private final AgentOrchestratorService agentOrchestratorService;

    @Autowired
    public WorkOrderController(WorkOrderService workOrderService, AgentOrchestratorService agentOrchestratorService) {
        this.workOrderService = workOrderService;
        this.agentOrchestratorService = agentOrchestratorService;
    }

    public WorkOrderController(WorkOrderService workOrderService) {
        this(workOrderService, null);
    }

    @GetMapping("/work-orders")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "查询工单列表", description = "按状态和关键字查询工单列表。")
    public ApiResponse<List<Map<String, Object>>> workOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(workOrderService.list(status, keyword));
    }

    @GetMapping("/work-orders/my")
    @Operation(summary = "查询我的工单", description = "查询当前用户维度的工单列表。")
    public ApiResponse<List<Map<String, Object>>> myWorkOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(workOrderService.myWorkOrders(status, keyword));
    }

    @GetMapping("/work-orders/{id}")
    @Operation(summary = "查询工单详情", description = "根据工单 ID 查询工单详情。")
    public ApiResponse<Map<String, Object>> workOrderDetail(@PathVariable String id) {
        return ApiResponse.success(workOrderService.detail(id));
    }

    @GetMapping("/work-orders/{id}/revisions")
    @Operation(summary = "查询工单修订留痕", description = "查询 AI 生成、员工修正和管理员人工复检的前后版本。")
    public ApiResponse<List<Map<String, Object>>> workOrderRevisions(@PathVariable String id) {
        return ApiResponse.success(workOrderService.revisions(id));
    }

    @PostMapping("/work-orders")
    @Operation(summary = "创建工单", description = "根据提交的故障信息创建工单。")
    public ApiResponse<Map<String, Object>> createWorkOrder(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(workOrderService.create(body));
    }

    @PutMapping("/work-orders/{id}")
    @Operation(summary = "Update work order", description = "Compatibility endpoint for demo work-order status and record updates.")
    public ApiResponse<Map<String, Object>> updateWorkOrder(
            @PathVariable String id,
            @RequestBody Map<String, Object> body
    ) {
        return ApiResponse.success(workOrderService.update(id, body));
    }

    @PostMapping("/work-orders/batch")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Batch update work orders", description = "Compatibility endpoint for admin work-order batch actions.")
    public ApiResponse<Map<String, Object>> batchWorkOrders(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(workOrderService.batch(body));
    }

    @PostMapping("/work-orders/{id}/close")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Close work order", description = "Compatibility endpoint for demo work-order closure.")
    public ApiResponse<Map<String, Object>> closeWorkOrder(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        return ApiResponse.success(workOrderService.close(id, body));
    }

    @PostMapping("/work-orders/summary")
    @Operation(summary = "生成工单总结", description = "根据处理过程生成工单总结结果。")
    public ApiResponse<Map<String, Object>> workOrderSummary(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(workOrderService.summary(body));
    }

    @PostMapping("/work-orders/smart-submit")
    @Operation(summary = "智能提交工单", description = "基于 AI 处理总结生成并提交工单。")
    public ApiResponse<Map<String, Object>> smartSubmitWorkOrder(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(workOrderService.smartSubmit(body));
    }
    @PostMapping("/work-orders/{id}/ai-adopt")
    @Operation(summary = "生成采纳到工单草稿", description = "基于对话检修建议与引用证据生成结构化回填草稿（真实 AgentRun，DRAFT_DISPOSAL 模式，仅预览不落库），字段：draft/runId/workOrderId/conversationId/status/outputSummary。")
    public ApiResponse<Map<String, Object>> generateAdoptDraft(
            @PathVariable String id,
            @RequestBody Map<String, Object> body
    ) {
        if (agentOrchestratorService == null) {
            throw BusinessException.internalError("Agent 服务不可用，请稍后重试");
        }
        return ApiResponse.success(agentOrchestratorService.generateAdoptDraft(id, body));
    }
}
