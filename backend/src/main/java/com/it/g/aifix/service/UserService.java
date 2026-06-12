package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.entity.Role;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.entity.UserRole;
import com.it.g.aifix.mapper.RoleMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.UserRoleMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserMapper userMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleMapper roleMapper;

    public UserService(UserMapper userMapper, UserRoleMapper userRoleMapper, RoleMapper roleMapper) {
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
        this.roleMapper = roleMapper;
    }

    public List<Map<String, Object>> listUsers() {
        List<User> userList = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .eq(User::getDeleted, 0)
                        .orderByAsc(User::getId));
        if (userList.isEmpty()) {
            return List.of();
        }

        List<Long> userIds = userList.stream().map(User::getId).toList();
        List<UserRole> allUserRoles = userRoleMapper.selectList(
                new LambdaQueryWrapper<UserRole>()
                        .in(UserRole::getUserId, userIds));
        Map<Long, Role> roleMap = loadRoleMap(allUserRoles);
        Map<Long, List<UserRole>> rolesByUser = allUserRoles.stream()
                .collect(Collectors.groupingBy(UserRole::getUserId));

        List<Map<String, Object>> result = new ArrayList<>();
        for (User user : userList) {
            List<Role> roles = rolesByUser.getOrDefault(user.getId(), List.of()).stream()
                    .map(ur -> roleMap.get(ur.getRoleId()))
                    .filter(Objects::nonNull)
                    .toList();
            result.add(toUserRow(user, roles));
        }
        return result;
    }

    @Transactional
    public Map<String, Object> updateUser(Long id, Map<String, Object> body) {
        User user = userMapper.selectById(id);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new BusinessException("用户不存在");
        }

        String username = text(firstValue(body, "username", "account"), null);
        if (username != null && !username.isBlank() && !username.equals(user.getUsername())) {
            User exists = userMapper.selectOne(new LambdaQueryWrapper<User>()
                    .eq(User::getUsername, username)
                    .eq(User::getDeleted, 0));
            if (exists != null && !exists.getId().equals(user.getId())) {
                throw new BusinessException("登录账号已存在");
            }
            user.setUsername(username.strip());
        }
        setIfPresent(body, "realName", user::setRealName);
        setIfPresent(body, "name", user::setRealName);
        setIfPresent(body, "phone", user::setPhone);
        setIfPresent(body, "email", user::setEmail);
        setIfPresent(body, "groupName", user::setGroupName);
        setIfPresent(body, "group", user::setGroupName);
        if (body.containsKey("status")) {
            user.setStatus(enabledStatus(body.get("status")) ? 1 : 0);
        }
        userMapper.updateById(user);

        String roleCode = text(firstValue(body, "roleCode", "role"), null);
        if (roleCode != null && !roleCode.isBlank()) {
            replaceRoles(user.getId(), normalizeRoleCode(roleCode));
        }
        return toUserRow(user, rolesForUser(user.getId()));
    }

    private Map<Long, Role> loadRoleMap(List<UserRole> userRoles) {
        List<Long> roleIds = userRoles.stream()
                .map(UserRole::getRoleId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return roleIds.isEmpty()
                ? Map.of()
                : roleMapper.selectBatchIds(roleIds).stream()
                        .collect(Collectors.toMap(Role::getId, role -> role));
    }

    private List<Role> rolesForUser(Long userId) {
        List<UserRole> relations = userRoleMapper.selectList(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getUserId, userId));
        if (relations.isEmpty()) {
            return List.of();
        }
        Map<Long, Role> roleMap = loadRoleMap(relations);
        return relations.stream()
                .map(relation -> roleMap.get(relation.getRoleId()))
                .filter(Objects::nonNull)
                .toList();
    }

    private void replaceRoles(Long userId, String roleCode) {
        Role role = findRoleByCodeOrCreate(roleCode);
        userRoleMapper.delete(new LambdaQueryWrapper<UserRole>().eq(UserRole::getUserId, userId));
        UserRole relation = new UserRole();
        relation.setUserId(userId);
        relation.setRoleId(role.getId());
        userRoleMapper.insert(relation);
    }

    private Role findRoleByCodeOrCreate(String roleCode) {
        Role role = roleMapper.selectOne(new LambdaQueryWrapper<Role>().eq(Role::getRoleCode, roleCode));
        if (role != null) {
            return role;
        }
        Role created = new Role();
        created.setRoleCode(roleCode);
        created.setRoleName(roleNameForCode(roleCode));
        created.setDescription(scopeForCodes(List.of(roleCode)));
        roleMapper.insert(created);
        return created;
    }

    private Map<String, Object> toUserRow(User user, List<Role> roles) {
        List<String> roleCodes = roles.stream()
                .map(Role::getRoleCode)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<String> roleNames = roles.stream()
                .map(this::roleName)
                .filter(name -> !name.isBlank())
                .distinct()
                .toList();
        String groupName = text(user.getGroupName(), "");
        if (groupName.isBlank()) {
            groupName = defaultGroup(roleCodes);
        }

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", String.valueOf(user.getId()));
        item.put("username", text(user.getUsername(), ""));
        item.put("name", text(user.getRealName(), user.getUsername()));
        item.put("realName", text(user.getRealName(), ""));
        item.put("groupName", groupName);
        item.put("group", groupName);
        item.put("role", roleNames.isEmpty() ? "未分配" : String.join(", ", roleNames));
        item.put("roleCode", roleCodes.isEmpty() ? "" : roleCodes.get(0));
        item.put("roleCodes", roleCodes);
        item.put("scope", scopeForCodes(roleCodes));
        item.put("phone", text(user.getPhone(), ""));
        item.put("email", text(user.getEmail(), ""));
        item.put("status", Integer.valueOf(1).equals(user.getStatus()) ? "启用" : "停用");
        item.put("lastLoginAt", user.getLastLoginAt() == null ? "" : user.getLastLoginAt().toString());
        return item;
    }

    private String roleName(Role role) {
        if (role == null) return "";
        String code = normalizeRoleCode(role.getRoleCode());
        return roleNameForCode(code);
    }

    private String roleNameForCode(String roleCode) {
        return switch (normalizeRoleCode(roleCode)) {
            case RoleCodes.ADMINISTRATOR -> "管理员";
            case RoleCodes.REVIEWER -> "审核员";
            default -> "维修人员";
        };
    }

    private String defaultGroup(List<String> roleCodes) {
        if (roleCodes.stream().anyMatch(RoleCodes.ADMINISTRATOR::equals)) return "平台管理组";
        if (roleCodes.stream().anyMatch(RoleCodes.REVIEWER::equals)) return "知识审核组";
        if (roleCodes.stream().anyMatch(RoleCodes.USER::equals)) return "维修班组";
        return "未分组";
    }

    private String scopeForCodes(List<String> roleCodes) {
        if (roleCodes.stream().anyMatch(RoleCodes.ADMINISTRATOR::equals)) {
            return "管理总览、审核中心、工单监管、知识库、设备、用户权限、系统日志";
        }
        if (roleCodes.stream().anyMatch(RoleCodes.REVIEWER::equals)) {
            return "审核中心、知识库审核、设备查看、工单查看";
        }
        if (roleCodes.stream().anyMatch(RoleCodes.USER::equals)) {
            return "员工端工作台、工单处理、知识检索、设备查看";
        }
        return "未分配权限";
    }

    private String normalizeRoleCode(String value) {
        String text = text(value, RoleCodes.USER).trim();
        String upper = text.toUpperCase();
        if (upper.contains("ADMIN") || text.contains("管理员")) return RoleCodes.ADMINISTRATOR;
        if (upper.contains("REVIEW") || upper.contains("AUDIT") || text.contains("审核")) return RoleCodes.REVIEWER;
        return RoleCodes.USER;
    }

    private boolean enabledStatus(Object value) {
        String text = String.valueOf(value == null ? "" : value).trim();
        return "启用".equals(text) || "ACTIVE".equalsIgnoreCase(text) || "ENABLE".equalsIgnoreCase(text) || "1".equals(text) || "true".equalsIgnoreCase(text);
    }

    private Object firstValue(Map<String, Object> body, String... keys) {
        for (String key : keys) {
            if (body.containsKey(key)) return body.get(key);
        }
        return null;
    }

    private void setIfPresent(Map<String, Object> body, String key, java.util.function.Consumer<String> setter) {
        if (!body.containsKey(key)) return;
        setter.accept(text(body.get(key), ""));
    }

    private String text(Object value, String fallback) {
        if (value == null) return fallback == null ? "" : fallback;
        String text = String.valueOf(value).trim();
        return text.isBlank() ? (fallback == null ? "" : fallback) : text;
    }
}
