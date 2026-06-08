package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.LoginRequest;
import com.it.g.aifix.dto.LoginResponse;
import com.it.g.aifix.dto.RegisterRequest;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth", description = "User registration, login, token refresh, and logout APIs")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register", description = "Register a new user and return the login token.")
    public ApiResponse<LoginResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.success(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Login", description = "Login with username and password, then return JWT and role info.")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh token", description = "Issue a new JWT from the current authenticated session.")
    public ApiResponse<LoginResponse> refresh() {
        return ApiResponse.success(authService.refreshToken());
    }

    @GetMapping("/me")
    @Operation(summary = "Current user", description = "Compatibility endpoint used by migrated legacy pages.")
    public ApiResponse<Map<String, Object>> currentUser() {
        AuthPrincipal principal = UserContextHolder.get();
        return ApiResponse.success(Map.of(
                "userId", principal.userId(),
                "username", principal.username(),
                "role", principal.roles().stream().anyMatch(role -> "ADMINISTRATOR".equals(role) || "REVIEWER".equals(role)) ? "admin" : "user",
                "roles", principal.roles()
        ));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password compatibility", description = "Compatibility response for the migrated frontend forgot-password flow.")
    public ApiResponse<Map<String, Object>> resetPassword(@RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.success(Map.of(
                "accepted", true,
                "phone", body == null ? "" : String.valueOf(body.getOrDefault("phone", "")),
                "message", "Password reset flow is reserved for demo integration."
        ));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout", description = "Revoke the current JWT session.")
    public ApiResponse<Void> logout() {
        authService.logout();
        return ApiResponse.success();
    }
}
