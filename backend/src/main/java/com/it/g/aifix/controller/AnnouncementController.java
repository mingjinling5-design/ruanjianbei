package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/admin/announcements")
@RequireRoles({RoleCodes.ADMINISTRATOR})
@Tag(name = "通知公告管理", description = "管理员创建、发布、撤回和删除全系统公告")
public class AnnouncementController {

    private final NotificationService notificationService;

    public AnnouncementController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "查询公告管理列表")
    public ApiResponse<List<Map<String, Object>>> list(@RequestParam(required = false) String status) {
        return ApiResponse.success(notificationService.listAdminAnnouncements(status));
    }

    @PostMapping
    @Operation(summary = "新建公告或立即发布")
    public ApiResponse<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(notificationService.createAnnouncement(body));
    }

    @PutMapping("/{id}")
    @Operation(summary = "编辑公告")
    public ApiResponse<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.success(notificationService.updateAnnouncement(id, body));
    }

    @PostMapping("/{id}/publish")
    @Operation(summary = "发布公告")
    public ApiResponse<Map<String, Object>> publish(@PathVariable Long id) {
        return ApiResponse.success(notificationService.publishAnnouncement(id));
    }

    @PostMapping("/{id}/withdraw")
    @Operation(summary = "撤回公告")
    public ApiResponse<Map<String, Object>> withdraw(@PathVariable Long id) {
        return ApiResponse.success(notificationService.withdrawAnnouncement(id));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除公告")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        notificationService.deleteAnnouncement(id);
        return ApiResponse.success(null);
    }
}
