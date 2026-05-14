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
import com.it.g.aifix.security.JwtTokenProvider;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
            UserMapper userMapper,
            RoleMapper roleMapper,
            UserRoleMapper userRoleMapper,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider
    ) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public LoginResponse register(RegisterRequest request) {
        User exists = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.username())
                .eq(User::getDeleted, 0));
        if (exists != null) {
            throw new BusinessException("用户名已存在");
        }

        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRealName(request.realName());
        user.setPhone(request.phone());
        user.setEmail(request.email());
        user.setStatus(1);
        user.setDeleted(0);
        userMapper.insert(user);

        Role userRole = findRoleByCodeOrCreate(RoleCodes.USER, "维修人员", "使用检索、问答、上传知识内容和执行作业流程");
        UserRole relation = new UserRole();
        relation.setUserId(user.getId());
        relation.setRoleId(userRole.getId());
        userRoleMapper.insert(relation);

        return buildLoginResponse(user, List.of(RoleCodes.USER));
    }

    public LoginResponse login(LoginRequest request) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.username())
                .eq(User::getDeleted, 0));
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(403, "用户已被禁用");
        }

        user.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(user);
        return buildLoginResponse(user, findRoleCodesByUserId(user.getId()));
    }

    public LoginResponse refreshToken() {
        Long userId = UserContextHolder.get().userId();
        User user = userMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new BusinessException(401, "用户不存在或已删除");
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(403, "用户已被禁用");
        }
        return buildLoginResponse(user, findRoleCodesByUserId(user.getId()));
    }

    private LoginResponse buildLoginResponse(User user, List<String> roles) {
        String token = jwtTokenProvider.createToken(user.getId(), user.getUsername(), roles);
        return new LoginResponse(token, user.getId(), user.getUsername(), toFrontendRole(roles), roles);
    }

    private String toFrontendRole(List<String> roles) {
        if (roles.contains(RoleCodes.ADMINISTRATOR)) {
            return "admin";
        }
        if (roles.contains(RoleCodes.REVIEWER)) {
            return "auditor";
        }
        return "worker";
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
