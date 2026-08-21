package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.RegisterRequest;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.DashboardService;
import com.it.g.aifix.service.FrontendIntegrationService;
import com.it.g.aifix.service.NotificationService;
import com.it.g.aifix.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "前端联调接口", description = "静态页面和 Vue 页面共用的补充联调接口")
public class FrontendIntegrationController {
    private final FrontendIntegrationService integrationService;
    private final DashboardService dashboardService;
    private final NotificationService notificationService;

    public FrontendIntegrationController(
            FrontendIntegrationService integrationService,
            DashboardService dashboardService,
            NotificationService notificationService
    ) {
        this.integrationService = integrationService;
        this.dashboardService = dashboardService;
        this.notificationService = notificationService;
    }

    @GetMapping("/admin/overview")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "管理员总览")
    public ApiResponse<Map<String, Object>> adminOverview() {
        return ApiResponse.success(integrationService.adminOverview());
    }

    @GetMapping("/user/overview")
    @Operation(summary = "普通用户总览")
    public ApiResponse<Map<String, Object>> userOverview() {
        return ApiResponse.success(dashboardService.dashboard());
    }

    @GetMapping("/knowledge/libraries")
    @Operation(summary = "查询知识库目录")
    public ApiResponse<List<Map<String, Object>>> knowledgeLibraries() {
        return ApiResponse.success(integrationService.listLibraries());
    }

    @PostMapping("/knowledge/libraries")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "创建知识库目录", description = "知识空间是目录管理操作，仅管理员可创建；普通员工通过上传知识条目进入审核流程。")
    public ApiResponse<Map<String, Object>> createKnowledgeLibrary(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(integrationService.createLibrary(body));
    }

    @PutMapping("/knowledge/libraries/{id}")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "更新知识库目录")
    public ApiResponse<Map<String, Object>> updateKnowledgeLibrary(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(integrationService.updateLibrary(id, body));
    }

    @DeleteMapping("/knowledge/libraries/{id}")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "删除知识库目录", description = "仅允许删除不包含有效知识条目的空知识库，采用逻辑删除保留历史记录。")
    public ApiResponse<Map<String, Object>> deleteKnowledgeLibrary(@PathVariable Long id) {
        return ApiResponse.success(integrationService.deleteLibrary(id));
    }

    @GetMapping("/knowledge/{id}")
    @Operation(summary = "查询知识条目详情")
    public ApiResponse<Map<String, Object>> knowledgeDetail(@PathVariable Long id) {
        return ApiResponse.success(integrationService.knowledgeDetail(id));
    }

    @PostMapping("/knowledge/items")
    @Operation(summary = "新增文本知识条目")
    public ApiResponse<Map<String, Object>> createKnowledgeItem(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(integrationService.createKnowledgeItem(body));
    }

    @PutMapping("/knowledge/items/{id}")
    @Operation(summary = "更新知识条目")
    public ApiResponse<Map<String, Object>> updateKnowledgeItem(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(integrationService.updateKnowledgeItem(id, body));
    }

    @DeleteMapping("/knowledge/items/{id}")
    @Operation(summary = "删除知识条目")
    public ApiResponse<Map<String, Object>> deleteKnowledgeItem(@PathVariable Long id) {
        return ApiResponse.success(integrationService.deleteKnowledgeItem(id));
    }

    @PostMapping("/attachments")
    @Operation(summary = "创建附件记录")
    public ApiResponse<Map<String, Object>> createAttachment(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(integrationService.createAttachment(body));
    }

    @PostMapping("/attachments/upload")
    @Operation(summary = "上传附件")
    public ApiResponse<Map<String, Object>> uploadAttachment(@RequestPart("file") MultipartFile file) {
        return ApiResponse.success(integrationService.uploadAttachment(file));
    }

    @GetMapping("/attachments/{id}")
    @Operation(summary = "查询附件详情")
    public ApiResponse<Map<String, Object>> attachmentDetail(@PathVariable Long id) {
        return ApiResponse.success(integrationService.getAttachment(id));
    }

    @GetMapping("/attachments/{id}/file")
    @Operation(summary = "下载附件")
    public ResponseEntity<Resource> attachmentFile(@PathVariable Long id) {
        FileStorageService.StoredFile file = integrationService.downloadAttachment(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.resource());
    }

    @DeleteMapping("/attachments/{id}")
    @Operation(summary = "删除附件")
    public ApiResponse<Map<String, Object>> deleteAttachment(@PathVariable Long id) {
        return ApiResponse.success(integrationService.deleteAttachment(id));
    }

    @PostMapping("/experiences")
    @Operation(summary = "提交个人经验")
    public ApiResponse<Map<String, Object>> submitExperience(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(integrationService.submitExperience(body));
    }

    @GetMapping("/experiences")
    @Operation(summary = "查询个人经验")
    public ApiResponse<List<Map<String, Object>>> experiences(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.success(integrationService.listExperiences(status, keyword));
    }

    @PostMapping("/experiences/{id}/approve")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "审核通过个人经验")
    public ApiResponse<Map<String, Object>> approveExperience(@PathVariable Long id) {
        return ApiResponse.success(integrationService.reviewExperience(id, true, null));
    }

    @PostMapping("/experiences/{id}/reject")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "驳回个人经验")
    public ApiResponse<Map<String, Object>> rejectExperience(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        String reason = body == null ? null : String.valueOf(body.getOrDefault("reason", ""));
        return ApiResponse.success(integrationService.reviewExperience(id, false, reason));
    }

    @DeleteMapping("/experiences/{id}")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "删除个人经验")
    public ApiResponse<Map<String, Object>> deleteExperience(@PathVariable Long id) {
        return ApiResponse.success(integrationService.deleteExperience(id));
    }

    @PatchMapping("/users/{id}/status")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "更新用户启停状态")
    public ApiResponse<Map<String, Object>> updateUserStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(integrationService.updateUserStatus(id, String.valueOf(body.getOrDefault("status", ""))));
    }

    @PostMapping("/admin/users")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "新增普通用户")
    public ApiResponse<Map<String, Object>> createUser(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.success(integrationService.createUser(request));
    }

    @PatchMapping("/admin/users/{id}")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "更新用户权限档案")
    public ApiResponse<Map<String, Object>> updateUser(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.success(integrationService.updateUser(id, body));
    }

    @PostMapping("/admin/users/{id}/reset-password")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "管理员重置用户密码")
    public ApiResponse<Void> resetUserPassword(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        integrationService.resetUserPassword(id, String.valueOf(body.getOrDefault("newPassword", "")));
        return ApiResponse.success();
    }

    @GetMapping("/admin/logs")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "查询管理员操作日志")
    public ApiResponse<List<Map<String, Object>>> adminLogs(@RequestParam(required = false) String keyword) {
        return ApiResponse.success(integrationService.listAdminLogs(keyword));
    }

    @PostMapping("/admin/logs")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "记录管理员操作日志")
    public ApiResponse<Map<String, Object>> createAdminLog(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(integrationService.createLog(
                String.valueOf(body.getOrDefault("action", "")),
                String.valueOf(body.getOrDefault("detail", ""))));
    }

    @PostMapping("/admin/export")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "生成数据导出摘要")
    public ApiResponse<Map<String, Object>> exportData(@RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.success(integrationService.exportData(body == null ? Map.of() : body));
    }

    @GetMapping("/notifications")
    @Operation(summary = "查询通知")
    public ApiResponse<List<Map<String, Object>>> notifications(@RequestParam(required = false) String status) {
        return ApiResponse.success(notificationService.listNotifications(status));
    }

    @PostMapping("/notifications/{id}/read")
    @Operation(summary = "标记通知已读")
    public ApiResponse<Map<String, Object>> markNotificationRead(@PathVariable String id) {
        return ApiResponse.success(notificationService.markNotificationRead(id));
    }
}
