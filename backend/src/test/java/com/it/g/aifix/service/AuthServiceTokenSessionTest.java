package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.config.JwtProperties;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.LoginRequest;
import com.it.g.aifix.dto.LoginResponse;
import com.it.g.aifix.entity.Role;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.entity.UserRole;
import com.it.g.aifix.mapper.RoleMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.UserRoleMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.JwtTokenProvider;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTokenSessionTest {

    private final UserMapper userMapper = mock(UserMapper.class);
    private final RoleMapper roleMapper = mock(RoleMapper.class);
    private final UserRoleMapper userRoleMapper = mock(UserRoleMapper.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(
            new JwtProperties("test-secret", 24L),
            new ObjectMapper()
    );
    private final CapturingTokenSessionService tokenSessionService = new CapturingTokenSessionService();
    private final AuthService authService = new AuthService(
            userMapper,
            roleMapper,
            userRoleMapper,
            passwordEncoder,
            jwtTokenProvider,
            tokenSessionService
    );

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void loginCreatesRedisTokenSessionWithoutChangingResponseShape() {
        User user = activeUser();
        UserRole userRole = new UserRole();
        userRole.setRoleId(10L);
        Role role = new Role();
        role.setRoleCode(RoleCodes.USER);

        when(userMapper.selectOne(any())).thenReturn(user);
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);
        when(userRoleMapper.selectList(any())).thenReturn(List.of(userRole));
        when(roleMapper.selectById(10L)).thenReturn(role);

        LoginResponse response = authService.login(new LoginRequest("alice", "pw"));

        assertNotNull(response.token());
        assertEquals(1L, response.userId());
        assertEquals("alice", response.username());
        assertEquals("user", response.role());
        assertEquals(List.of(RoleCodes.USER), response.roles());
        assertEquals(response.token(), tokenSessionService.createdTokenDetails.token());
        assertEquals(1L, tokenSessionService.createdUserId);
        assertEquals("alice", tokenSessionService.createdUsername);
        assertEquals(List.of(RoleCodes.USER), tokenSessionService.createdRoles);
        assertEquals(Duration.ofHours(24), tokenSessionService.createdTokenDetails.ttl());
    }

    @Test
    void logoutRevokesCurrentToken() {
        AuthPrincipal principal = new AuthPrincipal(
                1L,
                "alice",
                List.of(RoleCodes.USER),
                "jti-logout",
                Instant.now().plus(Duration.ofHours(24)).getEpochSecond()
        );
        UserContextHolder.set(principal);

        authService.logout();

        assertEquals(principal, tokenSessionService.revokedPrincipal);
    }

    private User activeUser() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setPasswordHash("hash");
        user.setStatus(1);
        user.setDeleted(0);
        return user;
    }

    private static class CapturingTokenSessionService extends TokenSessionService {

        private JwtTokenProvider.TokenDetails createdTokenDetails;
        private Long createdUserId;
        private String createdUsername;
        private List<String> createdRoles;
        private AuthPrincipal revokedPrincipal;

        CapturingTokenSessionService() {
            super(null, null);
        }

        @Override
        public void createSession(JwtTokenProvider.TokenDetails tokenDetails, Long userId, String username, List<String> roles) {
            this.createdTokenDetails = tokenDetails;
            this.createdUserId = userId;
            this.createdUsername = username;
            this.createdRoles = roles;
        }

        @Override
        public void revoke(AuthPrincipal principal) {
            this.revokedPrincipal = principal;
        }
    }
}
