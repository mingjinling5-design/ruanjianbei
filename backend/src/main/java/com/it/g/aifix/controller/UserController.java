package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "\u7528\u6237\u7ba1\u7406")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/users")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "\u67e5\u8be2\u7528\u6237\u5217\u8868", description = "\u8fd4\u56de\u7cfb\u7edf\u7528\u6237\u4e0e\u89d2\u8272\u5217\u8868\u3002")
    public ApiResponse<List<Map<String, String>>> users() {
        return ApiResponse.success(userService.listUsers());
    }
}
