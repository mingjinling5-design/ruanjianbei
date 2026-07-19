package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.JwtProperties;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.LoginRequest;
import com.it.g.aifix.dto.LoginResponse;
import com.it.g.aifix.dto.RegisterRequest;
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
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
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

    @Test
    void registerCreatesEnabledUserWithUserRoleAndTokenSession() {
        Role role = new Role();
        role.setId(20L);
        role.setRoleCode(RoleCodes.USER);
        role.setRoleName("维修人员");

        when(userMapper.selectOne(any())).thenReturn(null, null, null);
        doAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(30L);
            return 1;
        }).when(userMapper).insert(any(User.class));
        when(passwordEncoder.encode("secret123")).thenReturn("encoded-secret");
        when(roleMapper.selectOne(any())).thenReturn(role);

        RegisterRequest request = new RegisterRequest(
                "  alice_01  ",
                "secret123",
                " Alice ",
                "13800001111",
                "alice@example.com",
                "  设备一组  ",
                "ADMINISTRATOR"
        );

        LoginResponse response = authService.register(request);

        assertNotNull(response.token());
        assertEquals("alice_01", response.username());
        assertEquals("user", response.role());
        assertEquals(List.of(RoleCodes.USER), response.roles());
        verify(userMapper).insert(argThat((User user) ->
                "alice_01".equals(user.getUsername())
                        && "encoded-secret".equals(user.getPasswordHash())
                        && "Alice".equals(user.getRealName())
                        && "13800001111".equals(user.getPhone())
                        && "alice@example.com".equals(user.getEmail())
                        && "设备一组".equals(user.getGroupName())
                        && Integer.valueOf(1).equals(user.getStatus())
                        && Integer.valueOf(0).equals(user.getDeleted())
        ));
        verify(userRoleMapper).insert(argThat((UserRole relation) -> Long.valueOf(20L).equals(relation.getRoleId())));
        assertEquals("alice_01", tokenSessionService.createdUsername);
        assertEquals(List.of(RoleCodes.USER), tokenSessionService.createdRoles);
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(userMapper.selectOne(any())).thenReturn(activeUser());

        BusinessException error = assertThrows(BusinessException.class, () -> authService.register(registerRequest()));

        assertEquals("该登录账号已被注册", error.getMessage());
    }

    @Test
    void registerRejectsDuplicatePhone() {
        AtomicInteger calls = new AtomicInteger();
        when(userMapper.selectOne(any())).thenAnswer(invocation -> calls.incrementAndGet() == 2 ? activeUser() : null);

        BusinessException error = assertThrows(BusinessException.class, () -> authService.register(registerRequest()));

        assertEquals("该手机号已被注册", error.getMessage());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        AtomicInteger calls = new AtomicInteger();
        when(userMapper.selectOne(any())).thenAnswer(invocation -> calls.incrementAndGet() == 3 ? activeUser() : null);

        BusinessException error = assertThrows(BusinessException.class, () -> authService.register(registerRequest()));

        assertEquals("该邮箱已被注册", error.getMessage());
    }

    @Test
    void administratorCanResetAnotherUsersPassword() {
        User target = activeUser();
        target.setId(2L);
        UserContextHolder.set(new AuthPrincipal(1L, "admin", List.of(RoleCodes.ADMINISTRATOR)));
        when(userMapper.selectById(2L)).thenReturn(target);
        when(passwordEncoder.encode("TempPass88")).thenReturn("encoded-temp-password");

        authService.resetUserPassword(2L, "TempPass88");

        assertEquals("encoded-temp-password", target.getPasswordHash());
        verify(userMapper).updateById(target);
        assertEquals(2L, tokenSessionService.invalidatedUserId);
    }

    @Test
    void administratorResetRejectsOwnAccount() {
        UserContextHolder.set(new AuthPrincipal(1L, "admin", List.of(RoleCodes.ADMINISTRATOR)));

        BusinessException error = assertThrows(
                BusinessException.class,
                () -> authService.resetUserPassword(1L, "TempPass88")
        );

        assertEquals("请在个人中心修改自己的密码", error.getMessage());
        verify(userMapper, never()).updateById(any(User.class));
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

    private RegisterRequest registerRequest() {
        return new RegisterRequest("alice", "secret123", "Alice", "13800001111", "alice@example.com", "设备一组", null);
    }

    private static class CapturingTokenSessionService extends TokenSessionService {

        private JwtTokenProvider.TokenDetails createdTokenDetails;
        private Long createdUserId;
        private String createdUsername;
        private List<String> createdRoles;
        private AuthPrincipal revokedPrincipal;
        private Long invalidatedUserId;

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

        @Override
        public void invalidateUserSessions(Long userId) {
            this.invalidatedUserId = userId;
        }
    }
}
