package com.it.g.aifix.service;

import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.mapper.RoleMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.UserRoleMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserMapper userMapper;
    @Mock private UserRoleMapper userRoleMapper;
    @Mock private RoleMapper roleMapper;
    @Mock private FileStorageService fileStorageService;
    @Mock private MaintenanceTeamService maintenanceTeamService;
    @Mock private TokenSessionService tokenSessionService;

    @InjectMocks
    private UserService service;

    @AfterEach
    void cleanup() {
        UserContextHolder.clear();
    }

    @Test
    void currentAdministratorCannotDisableOwnAccount() {
        User user = new User();
        user.setId(7L);
        user.setUsername("admin");
        user.setStatus(1);
        user.setDeleted(0);
        when(userMapper.selectById(7L)).thenReturn(user);
        UserContextHolder.set(new AuthPrincipal(7L, "admin", List.of("ADMINISTRATOR")));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.updateUser(7L, Map.of("status", "停用")));

        assertEquals("不能停用当前登录账号", exception.getMessage());
        assertEquals(1, user.getStatus());
        verifyNoInteractions(userRoleMapper, roleMapper, maintenanceTeamService, tokenSessionService);
    }
}
