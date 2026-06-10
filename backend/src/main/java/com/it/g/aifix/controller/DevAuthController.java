package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.DevAuthProperties;
import com.it.g.aifix.dto.LoginRequest;
import com.it.g.aifix.dto.LoginResponse;
import com.it.g.aifix.dto.RegisterRequest;
import com.it.g.aifix.service.AuthService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dev/auth")
@ConditionalOnProperty(prefix = "aifix.dev-auth", name = "enabled", havingValue = "true")
public class DevAuthController {

    private final DevAuthProperties properties;
    private final AuthService authService;

    public DevAuthController(DevAuthProperties properties, AuthService authService) {
        this.properties = properties;
        this.authService = authService;
    }

    @GetMapping("/token")
    public ApiResponse<LoginResponse> getToken(
            @RequestHeader(value = "X-Dev-Auth-Key", required = false) String key,
            @RequestParam(defaultValue = "user") String role
    ) {
        return issueToken(key, role);
    }

    @PostMapping("/token")
    public ApiResponse<LoginResponse> postToken(
            @RequestHeader(value = "X-Dev-Auth-Key", required = false) String key,
            @RequestParam(defaultValue = "user") String role
    ) {
        return issueToken(key, role);
    }

    private ApiResponse<LoginResponse> issueToken(String key, String role) {
        if (properties.key() == null || properties.key().isBlank()) {
            throw BusinessException.forbidden("Development auth key is not configured");
        }
        if (key == null || !properties.key().equals(key)) {
            throw BusinessException.forbidden("Invalid development auth key");
        }
        boolean admin = "admin".equalsIgnoreCase(role);
        String username = admin ? properties.adminUsername() : properties.userUsername();
        String password = admin ? properties.adminPassword() : properties.userPassword();
        LoginResponse response;
        try {
            response = authService.login(new LoginRequest(username, password));
        } catch (BusinessException loginFailure) {
            if (admin) {
                throw loginFailure;
            }
            try {
                response = authService.ensureDevelopmentUser(new RegisterRequest(username, password, "Local maintenance user", null, null));
            } catch (BusinessException registerFailure) {
                throw loginFailure;
            }
        }
        return ApiResponse.success(response);
    }
}
