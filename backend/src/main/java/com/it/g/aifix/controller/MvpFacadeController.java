package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.response.AuditListItemResponse;
import com.it.g.aifix.service.MvpFacadeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "MVP 门面接口", description = "面向前端联调的 MVP 聚合接口")
public class MvpFacadeController {

    private final MvpFacadeService mvpFacadeService;

    public MvpFacadeController(MvpFacadeService mvpFacadeService) {
        this.mvpFacadeService = mvpFacadeService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "获取首页仪表盘", description = "返回 Dashboard 所需的统计、待办和风险信息。")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.success(mvpFacadeService.dashboard());
    }

    @GetMapping("/work-orders")
    @Operation(summary = "查询工单列表", description = "按状态和关键字查询工单列表。")
    public ApiResponse<List<Map<String, Object>>> workOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(mvpFacadeService.workOrders(status, keyword));
    }

    @GetMapping("/work-orders/my")
    @Operation(summary = "查询我的工单", description = "查询当前用户维度的工单列表。")
    public ApiResponse<List<Map<String, Object>>> myWorkOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(mvpFacadeService.myWorkOrders(status, keyword));
    }

    @GetMapping("/work-orders/{id}")
    @Operation(summary = "查询工单详情", description = "根据工单 ID 查询工单详情。")
    public ApiResponse<Map<String, Object>> workOrderDetail(@PathVariable String id) {
        return ApiResponse.success(mvpFacadeService.workOrderDetail(id));
    }

    @PostMapping("/work-orders")
    @Operation(summary = "创建工单", description = "根据提交的故障信息创建工单。")
    public ApiResponse<Map<String, Object>> createWorkOrder(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(mvpFacadeService.createWorkOrder(body));
    }

    @PutMapping("/work-orders/{id}")
    @Operation(summary = "更新工单", description = "更新工单状态、优先级和处理记录。")
    public ApiResponse<Map<String, Object>> updateWorkOrder(@PathVariable String id, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(mvpFacadeService.updateWorkOrder(id, body));
    }

    @PostMapping("/work-orders/{id}/close")
    @Operation(summary = "关闭工单", description = "关闭工单并记录完成时间。")
    public ApiResponse<Map<String, Object>> closeWorkOrder(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        return ApiResponse.success(mvpFacadeService.closeWorkOrder(id, body == null ? Map.of() : body));
    }

    @PostMapping("/work-orders/summary")
    @Operation(summary = "生成工单总结", description = "根据处理过程生成工单总结结果。")
    public ApiResponse<Map<String, Object>> workOrderSummary(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(mvpFacadeService.workOrderSummary(body));
    }

    @PostMapping("/work-orders/smart-submit")
    @Operation(summary = "智能提交工单", description = "基于 AI 处理总结生成并提交工单。")
    public ApiResponse<Map<String, Object>> smartSubmitWorkOrder(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(mvpFacadeService.smartSubmitWorkOrder(body));
    }

    @GetMapping("/equipment/models")
    @Operation(summary = "获取设备型号列表", description = "返回前端下拉选择使用的设备型号列表。")
    public ApiResponse<List<Map<String, String>>> equipmentModels() {
        return ApiResponse.success(mvpFacadeService.equipmentModels());
    }

    @PostMapping("/search/multimodal")
    @Operation(summary = "多模态检索", description = "支持文本、设备型号与图片的聚合检索接口。")
    public ApiResponse<List<Map<String, Object>>> multimodalSearch(
            @RequestParam(required = false) String text,
            @RequestParam(required = false) String deviceModel,
            @RequestParam(required = false) Integer topK,
            @RequestParam(required = false) MultipartFile image,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        Object bodyText = body == null ? null : body.get("keyword");
        String keyword = text != null ? text : String.valueOf(bodyText == null ? "" : bodyText);
        String model = deviceModel;
        Integer effectiveTopK = topK;
        if (model == null && body != null) {
            model = String.valueOf(body.getOrDefault("deviceModel", ""));
            if (model.isBlank()) model = null;
        }
        if (effectiveTopK == null && body != null) {
            Object tk = body.get("topK");
            if (tk instanceof Number n) effectiveTopK = n.intValue();
        }
        return ApiResponse.success(mvpFacadeService.search(keyword, model, effectiveTopK));
    }

    @PostMapping("/chat")
    @Operation(summary = "智能问答", description = "调用真实通义千问模型返回同步问答结果。")
    public ApiResponse<Object> chat(@RequestBody Map<String, String> request) {
        return ApiResponse.success(mvpFacadeService.chat(request));
    }

    @GetMapping("/workflow/repair-steps")
    @Operation(summary = "获取检修步骤模板", description = "返回标准化检修步骤模板。")
    public ApiResponse<List<Map<String, String>>> repairSteps() {
        return ApiResponse.success(mvpFacadeService.repairSteps());
    }

    @PostMapping("/workflow/generate-guide")
    @Operation(summary = "生成检修指引", description = "根据检索依据生成分步骤检修指引。")
    public ApiResponse<List<Map<String, Object>>> generateGuide(@RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.success(mvpFacadeService.generateGuide(body));
    }

    @PostMapping("/knowledge")
    @Operation(summary = "提交知识条目", description = "提交知识文档条目，返回待审核状态。")
    public ApiResponse<Map<String, String>> uploadKnowledge(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(mvpFacadeService.uploadKnowledge(body));
    }

    @PostMapping("/cases")
    @Operation(summary = "提交案例条目", description = "提交现场检修案例，返回待审核状态。")
    public ApiResponse<Map<String, String>> uploadCase(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(mvpFacadeService.uploadCase(body));
    }

    @GetMapping("/audit/list")
    @Operation(summary = "查询审核队列", description = "查询当前待审核知识文档队列。")
    public ApiResponse<List<AuditListItemResponse>> auditList(@RequestParam(required = false) String type) {
        return ApiResponse.success(mvpFacadeService.auditList(type));
    }

    @PostMapping("/audit/{id}/approve")
    @Operation(summary = "审核通过", description = "审核通过指定知识文档。")
    public ApiResponse<Map<String, String>> approveAudit(
            @PathVariable Long id,
            @RequestParam(required = false) String remark
    ) {
        return ApiResponse.success(mvpFacadeService.approveAudit(id, remark));
    }

    @PostMapping("/audit/{id}/reject")
    @Operation(summary = "审核驳回", description = "驳回指定知识文档并记录原因。")
    public ApiResponse<Map<String, String>> rejectAudit(
            @PathVariable Long id,
            @RequestParam(required = false) String reason,
            @RequestParam(required = false) String remark
    ) {
        return ApiResponse.success(mvpFacadeService.rejectAudit(id, reason, remark));
    }

    @GetMapping("/feedback")
    @Operation(summary = "查询反馈列表", description = "返回反馈展示列表。")
    public ApiResponse<List<Map<String, String>>> feedbackList() {
        return ApiResponse.success(mvpFacadeService.feedbackList());
    }

    @PostMapping("/feedback/{id}")
    @Operation(summary = "提交反馈处理结果", description = "提交指定反馈的处理结果。")
    public ApiResponse<Map<String, String>> submitFeedback(@PathVariable String id, @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.success(mvpFacadeService.submitFeedback(id, body == null ? Map.of() : body));
    }

    @GetMapping("/users")
    @Operation(summary = "查询用户列表", description = "返回系统用户与角色列表。")
    public ApiResponse<List<Map<String, String>>> users() {
        return ApiResponse.success(mvpFacadeService.users());
    }
}
