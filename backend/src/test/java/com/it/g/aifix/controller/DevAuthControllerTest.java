package com.it.g.aifix.controller;

import com.it.g.aifix.common.GlobalExceptionHandler;
import com.it.g.aifix.config.DevAuthProperties;
import com.it.g.aifix.dto.LoginRequest;
import com.it.g.aifix.dto.LoginResponse;
import com.it.g.aifix.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DevAuthControllerTest {

    @Test
    void tokenRejectsMissingDevAuthKey() throws Exception {
        AuthService authService = mock(AuthService.class);
        MockMvc mockMvc = mockMvc(authService);

        mockMvc.perform(post("/api/dev/auth/token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void tokenAcceptsConfiguredDevAuthKey() throws Exception {
        AuthService authService = mock(AuthService.class);
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new LoginResponse("token", 1L, "dev-user", "user", List.of("USER")));
        MockMvc mockMvc = mockMvc(authService);

        mockMvc.perform(post("/api/dev/auth/token")
                        .header("X-Dev-Auth-Key", "test-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").value("token"));

        verify(authService).login(any(LoginRequest.class));
    }

    private MockMvc mockMvc(AuthService authService) {
        DevAuthProperties properties = new DevAuthProperties(
                true,
                "test-key",
                "dev-user",
                "dev-password",
                "dev-admin",
                "dev-password"
        );
        return MockMvcBuilders
                .standaloneSetup(new DevAuthController(properties, authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }
}
