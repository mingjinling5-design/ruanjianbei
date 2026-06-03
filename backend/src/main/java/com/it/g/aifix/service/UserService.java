package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.entity.Role;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.entity.UserRole;
import com.it.g.aifix.mapper.RoleMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.UserRoleMapper;
import org.springframework.stereotype.Service;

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

    public List<Map<String, String>> listUsers() {
        // 1. query all active users
        List<User> userList = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .eq(User::getDeleted, 0)
                        .orderByAsc(User::getId));
        if (userList.isEmpty()) {
            return List.of();
        }

        // 2. batch query all user-role mappings
        List<Long> userIds = userList.stream().map(User::getId).toList();
        List<UserRole> allUserRoles = userRoleMapper.selectList(
                new LambdaQueryWrapper<UserRole>()
                        .in(UserRole::getUserId, userIds));

        // 3. batch query all referenced roles
        List<Long> roleIds = allUserRoles.stream()
                .map(UserRole::getRoleId)
                .distinct()
                .toList();
        Map<Long, Role> roleMap = roleIds.isEmpty()
                ? Map.of()
                : roleMapper.selectBatchIds(roleIds).stream()
                        .collect(Collectors.toMap(Role::getId, r -> r));

        // 4. group user-roles by userId
        Map<Long, List<UserRole>> rolesByUser = allUserRoles.stream()
                .collect(Collectors.groupingBy(UserRole::getUserId));

        // 5. build result without any mapper calls in the loop
        List<Map<String, String>> result = new ArrayList<>();
        for (User user : userList) {
            List<UserRole> urs = rolesByUser.getOrDefault(user.getId(), List.of());
            String roleNames = urs.stream()
                    .map(ur -> roleMap.get(ur.getRoleId()))
                    .filter(Objects::nonNull)
                    .map(Role::getRoleName)
                    .collect(Collectors.joining(", "));
            Map<String, String> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(user.getId()));
            item.put("name", user.getRealName() != null ? user.getRealName() : user.getUsername());
            item.put("role", roleNames.isEmpty() ? "\u672a\u5206\u914d" : roleNames);
            item.put("status", Integer.valueOf(1).equals(user.getStatus()) ? "\u542f\u7528" : "\u505c\u7528");
            result.add(item);
        }
        return result;
    }
}