package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenSessionService tokenSessionService;

    public AuthService(
            UserMapper userMapper,
            RoleMapper roleMapper,
            UserRoleMapper userRoleMapper,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            TokenSessionService tokenSessionService
    ) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.tokenSessionService = tokenSessionService;
    }

    @Transactional
    public LoginResponse register(RegisterRequest request) {
        User user = createUser(request);
        return buildLoginResponse(user, List.of(RoleCodes.USER));
    }

    @Transactional
    public LoginResponse ensureDevelopmentUser(RegisterRequest request) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.username()));
        if (user == null) {
            return register(request);
        }

        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRealName(request.realName());
        user.setPhone(request.phone());
        user.setEmail(request.email());
        if (request.groupName() != null && !request.groupName().isBlank()) {
            user.setGroupName(request.groupName());
        }
        user.setStatus(1);
        user.setDeleted(0);
        userMapper.updateById(user);

        Role userRole = findRoleByCodeOrCreate(RoleCodes.USER, "Maintenance User", "Default maintenance user role");
        Long relations = userRoleMapper.selectCount(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getUserId, user.getId())
                .eq(UserRole::getRoleId, userRole.getId()));
        if (relations == 0) {
            UserRole relation = new UserRole();
            relation.setUserId(user.getId());
            relation.setRoleId(userRole.getId());
            userRoleMapper.insert(relation);
        }
        return buildLoginResponse(user, findRoleCodesByUserId(user.getId()));
    }

    @Transactional
    public User createUser(RegisterRequest request) {
        String username = normalizeRequired(request.username(), "请输入登录账号");
        String realName = normalizeOptional(request.realName());
        String phone = normalizeOptional(request.phone());
        String email = normalizeOptional(request.email());
        String groupName = normalizeOptional(request.groupName());

        User exists = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .eq(User::getDeleted, 0));
        if (exists != null) {
            throw new BusinessException("该登录账号已被注册");
        }

        if (phone != null && userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getPhone, phone)
                .eq(User::getDeleted, 0)) != null) {
            throw new BusinessException("该手机号已被注册");
        }

        if (email != null && userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getEmail, email)
                .eq(User::getDeleted, 0)) != null) {
            throw new BusinessException("该邮箱已被注册");
        }

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRealName(realName);
        user.setPhone(phone);
        user.setEmail(email);
        user.setGroupName(groupName);
        user.setStatus(1);
        user.setDeleted(0);
        userMapper.insert(user);

        Role userRole = findRoleByCodeOrCreate(RoleCodes.USER, "Maintenance User", "Default maintenance user role");
        UserRole relation = new UserRole();
        relation.setUserId(user.getId());
        relation.setRoleId(userRole.getId());
        userRoleMapper.insert(relation);

        return user;
    }

    private String normalizeRequired(String value, String message) {
        String normalized = normalizeOptional(value);
        if (normalized == null) {
            throw new BusinessException(message);
        }
        return normalized;
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    public LoginResponse login(LoginRequest request) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.username())
                .eq(User::getDeleted, 0));
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(401, "Username or password is incorrect");
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(403, "User is disabled");
        }

        user.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(user);
        return buildLoginResponse(user, findRoleCodesByUserId(user.getId()));
    }

    public LoginResponse refreshToken() {
        AuthPrincipal oldPrincipal = UserContextHolder.get();
        Long userId = oldPrincipal.userId();
        User user = userMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new BusinessException(401, "User does not exist or has been deleted");
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(403, "User is disabled");
        }
        LoginResponse response = buildLoginResponse(user, findRoleCodesByUserId(user.getId()));
        tokenSessionService.revoke(oldPrincipal);
        return response;
    }

    public void logout() {
        tokenSessionService.revoke(UserContextHolder.get());
    }

    @Transactional
    public void changeCurrentPassword(Map<String, Object> body) {
        String currentPassword = String.valueOf(body.getOrDefault("currentPassword", ""));
        String newPassword = String.valueOf(body.getOrDefault("newPassword", ""));
        if (currentPassword.isBlank() || newPassword.isBlank()) throw new BusinessException("请填写当前密码和新密码");
        if (newPassword.length() < 6 || newPassword.length() > 72) throw new BusinessException("新密码长度需为 6 到 72 位");
        AuthPrincipal principal = UserContextHolder.get();
        User user = userMapper.selectById(principal.userId());
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) throw new BusinessException("用户不存在");
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) throw new BusinessException("当前密码不正确");
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) throw new BusinessException("新密码不能与当前密码相同");
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
        tokenSessionService.revoke(principal);
    }

    @Transactional
    public void resetUserPassword(Long userId, String newPassword) {
        if (userId == null) {
            throw new BusinessException("用户不存在");
        }
        String normalizedPassword = newPassword == null ? "" : newPassword;
        if (normalizedPassword.length() < 6 || normalizedPassword.length() > 72) {
            throw new BusinessException("新密码长度需为 6 到 72 位");
        }
        AuthPrincipal principal = UserContextHolder.get();
        if (userId.equals(principal.userId())) {
            throw new BusinessException("请在个人中心修改自己的密码");
        }
        User user = userMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new BusinessException("用户不存在");
        }
        user.setPasswordHash(passwordEncoder.encode(normalizedPassword));
        userMapper.updateById(user);
    }

    private LoginResponse buildLoginResponse(User user, List<String> roles) {
        JwtTokenProvider.TokenDetails tokenDetails = jwtTokenProvider.createTokenDetails(user.getId(), user.getUsername(), roles);
        tokenSessionService.createSession(tokenDetails, user.getId(), user.getUsername(), roles);
        return new LoginResponse(tokenDetails.token(), user.getId(), user.getUsername(), toFrontendRole(roles), roles);
    }

    private String toFrontendRole(List<String> roles) {
        if (roles.contains(RoleCodes.ADMINISTRATOR)) {
            return "admin";
        }
        if (roles.contains(RoleCodes.REVIEWER)) {
            return "admin";
        }
        return "user";
    }

    private List<String> findRoleCodesByUserId(Long userId) {
        List<UserRole> relations = userRoleMapper.selectList(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getUserId, userId));
        List<String> roleCodes = new ArrayList<>();
        for (UserRole relation : relations) {
            Role role = roleMapper.selectById(relation.getRoleId());
            if (role != null) {
                roleCodes.add(role.getRoleCode());
            }
        }
        return roleCodes;
    }

    private Role findRoleByCodeOrCreate(String roleCode, String roleName, String description) {
        Role role = roleMapper.selectOne(new LambdaQueryWrapper<Role>().eq(Role::getRoleCode, roleCode));
        if (role != null) {
            return role;
        }
        Role created = new Role();
        created.setRoleCode(roleCode);
        created.setRoleName(roleName);
        created.setDescription(description);
        roleMapper.insert(created);
        return created;
    }
}
