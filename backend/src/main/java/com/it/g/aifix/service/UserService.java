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
        List<User> userList = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .eq(User::getDeleted, 0)
                        .orderByAsc(User::getId));
        List<Map<String, String>> result = new ArrayList<>();
        for (User user : userList) {
            List<UserRole> userRoles = userRoleMapper.selectList(
                    new LambdaQueryWrapper<UserRole>()
                            .eq(UserRole::getUserId, user.getId()));
            StringBuilder roleNames = new StringBuilder();
            for (UserRole userRole : userRoles) {
                Role role = roleMapper.selectById(userRole.getRoleId());
                if (role != null) {
                    if (roleNames.length() > 0) {
                        roleNames.append(", ");
                    }
                    roleNames.append(role.getRoleName());
                }
            }
            Map<String, String> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(user.getId()));
            item.put("name", user.getRealName() != null ? user.getRealName() : user.getUsername());
            item.put("role", roleNames.length() > 0 ? roleNames.toString() : "未分配");
            item.put("status", Integer.valueOf(1).equals(user.getStatus()) ? "启用" : "停用");
            result.add(item);
        }
        return result;
    }
}
