package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.DeviceConditionService;
import com.it.g.aifix.service.MaintenanceOperationsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@Tag(name = "检修运营增强", description = "设备监测、安全许可、工单分派、可靠性、备件和预防性维护")
public class MaintenanceOperationsController {

    private final DeviceConditionService conditionService;
    private final MaintenanceOperationsService operationsService;

    public MaintenanceOperationsController(DeviceConditionService conditionService,
                                           MaintenanceOperationsService operationsService) {
        this.conditionService = conditionService;
        this.operationsService = operationsService;
    }

    @PostMapping("/devices/{deviceId}/measurements")
    @Operation(summary = "录入设备检测数据")
    public ApiResponse<Map<String, Object>> addMeasurement(@PathVariable Long deviceId,
                                                           @RequestBody Map<String, Object> body) {
        return ApiResponse.success(conditionService.addMeasurement(deviceId, body));
    }

    @GetMapping("/devices/{deviceId}/measurements")
    @Operation(summary = "查询设备检测趋势")
    public ApiResponse<List<Map<String, Object>>> measurements(@PathVariable Long deviceId,
                                                               @RequestParam(required = false) String metricCode,
                                                               @RequestParam(required = false) Integer limit) {
        return ApiResponse.success(conditionService.measurements(deviceId, metricCode, limit));
    }

    @GetMapping("/devices/health/overview")
    @Operation(summary = "设备健康监测总览")
    public ApiResponse<Map<String, Object>> healthOverview() {
        return ApiResponse.success(conditionService.overview());
    }

    @PostMapping("/safety/permits")
    @Operation(summary = "创建安全作业许可证")
    public ApiResponse<Map<String, Object>> createSafetyPermit(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.createSafetyPermit(body));
    }

    @GetMapping("/safety/permits")
    @Operation(summary = "查询安全作业许可证")
    public ApiResponse<List<Map<String, Object>>> safetyPermits(@RequestParam(required = false) String status,
                                                                @RequestParam(required = false) String workOrderId) {
        return ApiResponse.success(operationsService.safetyPermits(status, workOrderId));
    }

    @GetMapping("/safety/permits/{id}")
    public ApiResponse<Map<String, Object>> safetyPermit(@PathVariable Long id) {
        return ApiResponse.success(operationsService.safetyPermit(id));
    }

    @PostMapping("/safety/permits/{id}/submit")
    public ApiResponse<Map<String, Object>> submitSafetyPermit(@PathVariable Long id,
                                                               @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.submitSafetyPermit(id, body));
    }

    @PutMapping("/safety/permits/{id}")
    public ApiResponse<Map<String, Object>> updateSafetyPermit(@PathVariable Long id,
                                                               @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.updateSafetyPermit(id, body));
    }

    @PostMapping("/safety/permits/{id}/approve")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Map<String, Object>> approveSafetyPermit(@PathVariable Long id,
                                                                @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.approveSafetyPermit(id, body));
    }

    @PostMapping("/safety/permits/{id}/reject")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Map<String, Object>> rejectSafetyPermit(@PathVariable Long id,
                                                                @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.rejectSafetyPermit(id, body));
    }

    @PostMapping("/safety/permits/{id}/close")
    public ApiResponse<Map<String, Object>> closeSafetyPermit(@PathVariable Long id,
                                                              @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.success(operationsService.closeSafetyPermit(id, body));
    }

    @PostMapping("/work-orders/{id}/assign")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    @Operation(summary = "分派或转派工单")
    public ApiResponse<Map<String, Object>> assign(@PathVariable String id, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.assignWorkOrder(id, body));
    }

    @PostMapping("/work-orders/{id}/accept")
    @Operation(summary = "责任人接单")
    public ApiResponse<Map<String, Object>> accept(@PathVariable String id) {
        return ApiResponse.success(operationsService.acceptWorkOrder(id));
    }

    @PostMapping("/work-orders/{id}/pause")
    public ApiResponse<Map<String, Object>> pause(@PathVariable String id, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.pauseWorkOrder(id, body));
    }

    @PostMapping("/work-orders/{id}/resume")
    public ApiResponse<Map<String, Object>> resume(@PathVariable String id) {
        return ApiResponse.success(operationsService.resumeWorkOrder(id));
    }

    @GetMapping("/work-orders/{id}/assignment-history")
    public ApiResponse<List<Map<String, Object>>> assignmentHistory(@PathVariable String id) {
        return ApiResponse.success(operationsService.assignmentHistory(id));
    }

    @PostMapping("/work-orders/{id}/maintenance-event")
    @Operation(summary = "登记标准化故障维修历史")
    public ApiResponse<Map<String, Object>> maintenanceEvent(@PathVariable String id,
                                                             @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.saveMaintenanceEvent(id, body));
    }

    @GetMapping("/devices/{deviceId}/reliability")
    public ApiResponse<Map<String, Object>> reliability(@PathVariable Long deviceId) {
        return ApiResponse.success(operationsService.reliability(deviceId));
    }

    @GetMapping("/reliability/overview")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Map<String, Object>> reliabilityOverview() {
        return ApiResponse.success(operationsService.reliabilityOverview());
    }

    @PostMapping("/spare-parts")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Map<String, Object>> createSparePart(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.createSparePart(body));
    }

    @GetMapping("/spare-parts")
    public ApiResponse<List<Map<String, Object>>> spareParts(@RequestParam(required = false) String keyword,
                                                             @RequestParam(required = false) Boolean lowStockOnly) {
        return ApiResponse.success(operationsService.spareParts(keyword, lowStockOnly));
    }

    @PostMapping("/spare-parts/{partId}/transactions")
    public ApiResponse<Map<String, Object>> inventoryTransaction(@PathVariable Long partId,
                                                                 @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.inventoryTransaction(partId, body));
    }

    @GetMapping("/spare-parts/{partId}/transactions")
    public ApiResponse<List<Map<String, Object>>> inventoryTransactions(@PathVariable Long partId,
                                                                         @RequestParam(required = false) Integer limit) {
        return ApiResponse.success(operationsService.inventoryTransactions(partId, limit));
    }

    @PutMapping("/spare-parts/{partId}")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Map<String, Object>> updateSparePart(@PathVariable Long partId,
                                                            @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.updateSparePart(partId, body));
    }

    @DeleteMapping("/spare-parts/{partId}")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Void> deleteSparePart(@PathVariable Long partId) {
        operationsService.deleteSparePart(partId);
        return ApiResponse.success();
    }

    @PostMapping("/devices/{deviceId}/bom")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Map<String, Object>> addBom(@PathVariable Long deviceId, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.addBom(deviceId, body));
    }

    @GetMapping("/devices/{deviceId}/bom")
    public ApiResponse<List<Map<String, Object>>> deviceBom(@PathVariable Long deviceId) {
        return ApiResponse.success(operationsService.deviceBom(deviceId));
    }

    @DeleteMapping("/devices/{deviceId}/bom/{bomId}")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Void> removeBom(@PathVariable Long deviceId, @PathVariable Long bomId) {
        operationsService.removeBom(deviceId, bomId);
        return ApiResponse.success();
    }

    @PostMapping("/preventive-plans")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Map<String, Object>> createPreventivePlan(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.createPreventivePlan(body));
    }

    @GetMapping("/preventive-plans")
    public ApiResponse<List<Map<String, Object>>> preventivePlans(@RequestParam(required = false) Long deviceId,
                                                                  @RequestParam(required = false) Boolean dueOnly) {
        return ApiResponse.success(operationsService.preventivePlans(deviceId, dueOnly));
    }

    @PutMapping("/preventive-plans/{planId}")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Map<String, Object>> updatePreventivePlan(@PathVariable Long planId,
                                                                 @RequestBody Map<String, Object> body) {
        return ApiResponse.success(operationsService.updatePreventivePlan(planId, body));
    }

    @DeleteMapping("/preventive-plans/{planId}")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Void> deletePreventivePlan(@PathVariable Long planId) {
        operationsService.deletePreventivePlan(planId);
        return ApiResponse.success();
    }

    @PostMapping("/preventive-plans/run-due")
    @RequireRoles({RoleCodes.ADMINISTRATOR, RoleCodes.REVIEWER})
    public ApiResponse<Map<String, Object>> runDuePreventivePlans() {
        return ApiResponse.success(operationsService.runDuePreventivePlans());
    }
}
