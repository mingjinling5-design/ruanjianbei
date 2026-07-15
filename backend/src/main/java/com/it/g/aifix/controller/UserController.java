package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.service.UserService;
import com.it.g.aifix.service.UserPreferenceService;
import com.it.g.aifix.service.AuthService;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "\u7528\u6237\u7ba1\u7406")
public class UserController {

    private final UserService userService;
    private final UserPreferenceService userPreferenceService;
    private final AuthService authService;

    public UserController(UserService userService, UserPreferenceService userPreferenceService, AuthService authService) {
        this.userService = userService;
        this.userPreferenceService = userPreferenceService;
        this.authService = authService;
    }

    @GetMapping("/users")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "\u67e5\u8be2\u7528\u6237\u5217\u8868", description = "\u8fd4\u56de\u7cfb\u7edf\u7528\u6237\u4e0e\u89d2\u8272\u5217\u8868\u3002")
    public ApiResponse<List<Map<String, Object>>> users() {
        return ApiResponse.success(userService.listUsers());
    }

    @GetMapping("/users/me")
    @Operation(summary = "查询当前用户资料")
    public ApiResponse<Map<String, Object>> currentUser() {
        return ApiResponse.success(userService.getCurrentUser());
    }

    @PutMapping("/users/me")
    @Operation(summary = "更新当前用户资料")
    public ApiResponse<Map<String, Object>> updateCurrentUser(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(userService.updateCurrentUser(body));
    }

    @PostMapping(value = "/users/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传当前用户头像")
    public ApiResponse<Map<String, Object>> updateCurrentUserAvatar(@RequestPart("file") MultipartFile file) {
        return ApiResponse.success(userService.updateCurrentUserAvatar(file));
    }

    @GetMapping("/users/me/avatar")
    @Operation(summary = "读取当前用户头像")
    public ResponseEntity<Resource> currentUserAvatar() {
        var storedFile = userService.getCurrentUserAvatar();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(storedFile.contentType()))
                .body(storedFile.resource());
    }

    @GetMapping("/users/me/preferences")
    @Operation(summary = "查询当前用户通知偏好")
    public ApiResponse<Map<String, Object>> currentPreferences() {
        return ApiResponse.success(userPreferenceService.getCurrentPreferences());
    }

    @PutMapping("/users/me/preferences")
    @Operation(summary = "保存当前用户通知偏好")
    public ApiResponse<Map<String, Object>> updateCurrentPreferences(@RequestBody Map<String, Object> body) {
        return ApiResponse.success(userPreferenceService.updateCurrentPreferences(body));
    }

    @PostMapping("/users/me/password")
    @Operation(summary = "修改当前用户密码")
    public ApiResponse<Void> changeCurrentPassword(@RequestBody Map<String, Object> body) {
        authService.changeCurrentPassword(body);
        return ApiResponse.success();
    }
}
