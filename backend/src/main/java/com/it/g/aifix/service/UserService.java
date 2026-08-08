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
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class UserService {

    private static final long MAX_AVATAR_BYTES = 2L * 1024 * 1024;
    private static final List<String> ALLOWED_AVATAR_TYPES = List.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif"
    );

    private final UserMapper userMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleMapper roleMapper;
    private final FileStorageService fileStorageService;
    private final MaintenanceTeamService maintenanceTeamService;
    private final TokenSessionService tokenSessionService;

    public UserService(
            UserMapper userMapper,
            UserRoleMapper userRoleMapper,
            RoleMapper roleMapper,
            FileStorageService fileStorageService,
            MaintenanceTeamService maintenanceTeamService,
            TokenSessionService tokenSessionService
    ) {
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
        this.roleMapper = roleMapper;
        this.fileStorageService = fileStorageService;
        this.maintenanceTeamService = maintenanceTeamService;
        this.tokenSessionService = tokenSessionService;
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

    public Map<String, Object> getCurrentUser() {
        Long userId = UserContextHolder.get().userId();
        User user = userMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) throw new BusinessException("用户不存在");
        return toUserRow(user, rolesForUser(userId));
    }

    @Transactional
    public Map<String, Object> updateCurrentUser(Map<String, Object> body) {
        Long userId = UserContextHolder.get().userId();
        User user = userMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) throw new BusinessException("用户不存在");
        String realName = text(firstValue(body, "realName", "name"), user.getRealName());
        String phone = body.containsKey("phone") ? text(body.get("phone"), "") : text(user.getPhone(), "");
        String email = body.containsKey("email") ? text(body.get("email"), "") : text(user.getEmail(), "");
        if (realName.length() > 40) throw new BusinessException("姓名不能超过 40 个字符");
        if (!phone.isBlank() && !phone.matches("1[3-9]\\d{9}")) throw new BusinessException("手机号格式不正确");
        if (!email.isBlank() && !email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) throw new BusinessException("邮箱格式不正确");
        if (!phone.isBlank()) {
            User exists = userMapper.selectOne(new LambdaQueryWrapper<User>()
                    .eq(User::getPhone, phone)
                    .eq(User::getDeleted, 0)
                    .ne(User::getId, userId)
                    .last("LIMIT 1"));
            if (exists != null) throw new BusinessException("该手机号已被使用");
        }
        if (!email.isBlank()) {
            User exists = userMapper.selectOne(new LambdaQueryWrapper<User>()
                    .eq(User::getEmail, email)
                    .eq(User::getDeleted, 0)
                    .ne(User::getId, userId)
                    .last("LIMIT 1"));
            if (exists != null) throw new BusinessException("该邮箱已被使用");
        }
        user.setRealName(realName);
        user.setPhone(phone);
        user.setEmail(email);
        userMapper.updateById(user);
        return toUserRow(user, rolesForUser(userId));
    }

    @Transactional
    public Map<String, Object> updateCurrentUserAvatar(MultipartFile file) {
        validateAvatar(file);
        Long userId = UserContextHolder.get().userId();
        User user = userMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new BusinessException("用户不存在");
        }
        user.setAvatarUrl(fileStorageService.store(file));
        userMapper.updateById(user);
        return toUserRow(user, rolesForUser(userId));
    }

    public FileStorageService.StoredFile getCurrentUserAvatar() {
        Long userId = UserContextHolder.get().userId();
        User user = userMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new BusinessException("用户不存在");
        }
        return fileStorageService.load(user.getAvatarUrl());
    }

    @Transactional
    public Map<String, Object> updateUser(Long id, Map<String, Object> body) {
        User user = userMapper.selectById(id);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new BusinessException("用户不存在");
        }
        if (body.containsKey("status")
                && !enabledStatus(body.get("status"))
                && Objects.equals(UserContextHolder.get().userId(), user.getId())) {
            throw new BusinessException("不能停用当前登录账号");
        }

        Long previousTeamId = user.getTeamId();
        String previousGroupName = text(user.getGroupName(), "");
        Integer previousStatus = user.getStatus();
        String previousRoleCode = rolesForUser(user.getId()).stream()
                .map(Role::getRoleCode)
                .findFirst()
                .orElse(RoleCodes.USER);
        String username = text(firstValue(body, "username", "account"), null);
        if (username != null && !username.isBlank() && !username.equals(user.getUsername())) {
            if (username.length() > 64) {
                throw new BusinessException("登录账号不能超过 64 个字符");
            }
            User exists = userMapper.selectOne(new LambdaQueryWrapper<User>()
                    .eq(User::getUsername, username)
                    .eq(User::getDeleted, 0));
            if (exists != null && !exists.getId().equals(user.getId())) {
                throw new BusinessException("登录账号已存在");
            }
            user.setUsername(username.strip());
        }
        String requestedRealName = text(firstValue(body, "realName", "name"), "");
        String requestedPhone = body.containsKey("phone") ? text(body.get("phone"), "") : text(user.getPhone(), "");
        String requestedEmail = body.containsKey("email") ? text(body.get("email"), "") : text(user.getEmail(), "");
        if (!requestedRealName.isBlank() && requestedRealName.length() > 40) {
            throw new BusinessException("姓名不能超过 40 个字符");
        }
        validateContactUniqueness(user.getId(), requestedPhone, requestedEmail);
        setIfPresent(body, "realName", user::setRealName);
        setIfPresent(body, "name", user::setRealName);
        setIfPresent(body, "phone", user::setPhone);
        setIfPresent(body, "email", user::setEmail);
        String roleCode = text(firstValue(body, "roleCode", "role"), null);
        String effectiveRoleCode = roleCode == null || roleCode.isBlank()
                ? rolesForUser(user.getId()).stream().map(Role::getRoleCode).findFirst().orElse(RoleCodes.USER)
                : normalizeRoleCode(roleCode);
        applyTeamAssignment(user, body, effectiveRoleCode);
        if (body.containsKey("status")) {
            user.setStatus(enabledStatus(body.get("status")) ? 1 : 0);
        }
        boolean remainsAvailableForMaintenance = RoleCodes.USER.equals(normalizeRoleCode(effectiveRoleCode))
                && Integer.valueOf(1).equals(user.getStatus())
                && user.getTeamId() != null;
        maintenanceTeamService.validateMemberAvailabilityChange(user.getId(), remainsAvailableForMaintenance);
        userMapper.updateById(user);
        if (!Objects.equals(previousTeamId, user.getTeamId())
                || !Objects.equals(previousGroupName, text(user.getGroupName(), ""))) {
            maintenanceTeamService.syncMemberTeamName(user.getId(), user.getGroupName());
        }

        if (roleCode != null && !roleCode.isBlank()) {
            replaceRoles(user.getId(), normalizeRoleCode(roleCode));
        }
        String currentRoleCode = normalizeRoleCode(effectiveRoleCode);
        if (!Objects.equals(previousStatus, user.getStatus()) || !Objects.equals(previousRoleCode, currentRoleCode)) {
            tokenSessionService.invalidateUserSessions(user.getId());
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
        item.put("teamId", user.getTeamId());
        item.put("role", roleNames.isEmpty() ? "未分配" : String.join(", ", roleNames));
        item.put("roleCode", roleCodes.isEmpty() ? "" : roleCodes.get(0));
        item.put("roleCodes", roleCodes);
        item.put("scope", scopeForCodes(roleCodes));
        item.put("phone", text(user.getPhone(), ""));
        item.put("email", text(user.getEmail(), ""));
        item.put("avatarUrl", text(user.getAvatarUrl(), ""));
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
            default -> "维修人员";
        };
    }

    private String defaultGroup(List<String> roleCodes) {
        if (roleCodes.stream().anyMatch(RoleCodes.ADMINISTRATOR::equals)) return "平台管理组";
        if (roleCodes.stream().anyMatch(RoleCodes.USER::equals)) return "维修班组";
        return "未分组";
    }

    private String scopeForCodes(List<String> roleCodes) {
        if (roleCodes.stream().anyMatch(RoleCodes.ADMINISTRATOR::equals)) {
            return "管理总览、审核中心、工单监管、知识库、设备、用户权限、系统日志";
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
        if (upper.contains("REVIEW") || upper.contains("AUDIT") || text.contains("审核")) {
            throw BusinessException.badRequest("系统仅支持管理员和维修人员两种角色");
        }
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

    private void applyTeamAssignment(User user, Map<String, Object> body, String roleCode) {
        boolean maintenanceUser = RoleCodes.USER.equals(normalizeRoleCode(roleCode));
        if (!maintenanceUser) {
            user.setTeamId(null);
            setIfPresent(body, "groupName", user::setGroupName);
            setIfPresent(body, "group", user::setGroupName);
            return;
        }

        if (body.containsKey("teamId")) {
            Long teamId = nullableLong(body.get("teamId"));
            if (teamId == null) {
                user.setTeamId(null);
                user.setGroupName(text(firstValue(body, "groupName", "group"), "未分组"));
                return;
            }
            Map<String, Object> team = maintenanceTeamService.requireActiveTeam(teamId);
            user.setTeamId(teamId);
            user.setGroupName(String.valueOf(team.get("teamName")));
            return;
        }

        if (body.containsKey("groupName") || body.containsKey("group")) {
            String groupName = text(firstValue(body, "groupName", "group"), "未分组");
            if ("未分组".equals(groupName)) {
                user.setTeamId(null);
                user.setGroupName(groupName);
                return;
            }
            Long teamId = maintenanceTeamService.findTeamIdByName(groupName);
            if (teamId == null) {
                throw BusinessException.badRequest("维修班组不存在，请先在班组设置中创建");
            }
            user.setTeamId(teamId);
            user.setGroupName(groupName);
        }
    }

    private Long nullableLong(Object value) {
        if (value == null) return null;
        String text = String.valueOf(value).trim();
        if (text.isBlank() || "null".equalsIgnoreCase(text) || "0".equals(text)) return null;
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ex) {
            throw BusinessException.badRequest("班组ID格式不正确");
        }
    }

    private String text(Object value, String fallback) {
        if (value == null) return fallback == null ? "" : fallback;
        String text = String.valueOf(value).trim();
        return text.isBlank() ? (fallback == null ? "" : fallback) : text;
    }

    private void validateAvatar(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择头像图片");
        }
        if (file.getSize() > MAX_AVATAR_BYTES) {
            throw new BusinessException("头像图片不能超过 2 MB");
        }
        String contentType = text(file.getContentType(), "").toLowerCase();
        if (!ALLOWED_AVATAR_TYPES.contains(contentType)) {
            throw new BusinessException("头像仅支持 JPG、PNG、WebP 或 GIF 图片");
        }
    }

    private void validateContactUniqueness(Long userId, String phone, String email) {
        if (!phone.isBlank() && !phone.matches("1[3-9]\\d{9}")) {
            throw new BusinessException("手机号格式不正确");
        }
        if (!email.isBlank() && !email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new BusinessException("邮箱格式不正确");
        }
        if (!phone.isBlank()) {
            User exists = userMapper.selectOne(new LambdaQueryWrapper<User>()
                    .eq(User::getPhone, phone)
                    .eq(User::getDeleted, 0)
                    .ne(User::getId, userId)
                    .last("LIMIT 1"));
            if (exists != null) {
                throw new BusinessException("该手机号已被使用");
            }
        }
        if (!email.isBlank()) {
            User exists = userMapper.selectOne(new LambdaQueryWrapper<User>()
                    .eq(User::getEmail, email)
                    .eq(User::getDeleted, 0)
                    .ne(User::getId, userId)
                    .last("LIMIT 1"));
            if (exists != null) {
                throw new BusinessException("该邮箱已被使用");
            }
        }
    }
}
