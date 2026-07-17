package com.it.g.aifix.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.Role;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.entity.UserRole;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.RoleMapper;
import com.it.g.aifix.mapper.SopTemplateMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.UserRoleMapper;
import com.it.g.aifix.service.MaintenanceTeamService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@ConditionalOnProperty(prefix = "aifix.demo-data", name = "enabled", havingValue = "true")
public class DemoDataInitializer implements CommandLineRunner {

    private final RoleMapper roleMapper;
    private final UserMapper userMapper;
    private final UserRoleMapper userRoleMapper;
    private final DeviceMapper deviceMapper;
    private final SopTemplateMapper sopTemplateMapper;
    private final PasswordEncoder passwordEncoder;
    private final MaintenanceTeamService maintenanceTeamService;

    public DemoDataInitializer(
            RoleMapper roleMapper,
            UserMapper userMapper,
            UserRoleMapper userRoleMapper,
            DeviceMapper deviceMapper,
            SopTemplateMapper sopTemplateMapper,
            PasswordEncoder passwordEncoder,
            MaintenanceTeamService maintenanceTeamService
    ) {
        this.roleMapper = roleMapper;
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
        this.deviceMapper = deviceMapper;
        this.sopTemplateMapper = sopTemplateMapper;
        this.passwordEncoder = passwordEncoder;
        this.maintenanceTeamService = maintenanceTeamService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Role adminRole = ensureRole(RoleCodes.ADMINISTRATOR, "管理员", "拥有系统管理权限");
        Role reviewerRole = ensureRole(RoleCodes.REVIEWER, "审核员", "负责知识审核与反馈审核");
        Role workerRole = ensureRole(RoleCodes.USER, "维修人员", "使用检索、问答与作业流程");

        ensureUser("admin", "管理员", adminRole);
        ensureUser("auditor", "审核员", reviewerRole);
        ensureUser("worker", "维修人员", workerRole);

        Device dx = ensureDevice("DX-2025", "DX-2025 电机控制柜", "电气控制柜", "东线一号");
        Device rb = ensureDevice("RB-410", "RB-410 机器人关节", "工业机器人", "总装车间");
        Device vf = ensureDevice("VF-800", "VF-800 变频器", "电气传动", "能源站");
        ensureSopTemplates(dx);
        ensureSopTemplates(rb);
        ensureSopTemplates(vf);
    }

    private Role ensureRole(String roleCode, String roleName, String description) {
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

    private void ensureUser(String username, String realName, Role role) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (user == null) {
            user = new User();
            user.setUsername(username);
            user.setRealName(realName);
            user.setGroupName(defaultUserGroup(role));
            user.setTeamId(defaultTeamId(role));
            user.setPasswordHash(passwordEncoder.encode("123456"));
            user.setStatus(1);
            user.setDeleted(0);
            userMapper.insert(user);
        } else {
            boolean changed = false;
            if (!realName.equals(user.getRealName())) {
                user.setRealName(realName);
                changed = true;
            }
            if (user.getGroupName() == null || user.getGroupName().isBlank()) {
                user.setGroupName(defaultUserGroup(role));
                changed = true;
            }
            if (RoleCodes.USER.equals(role.getRoleCode()) && user.getTeamId() == null) {
                user.setTeamId(defaultTeamId(role));
                user.setGroupName(defaultUserGroup(role));
                changed = true;
            }
            if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
                user.setPasswordHash(passwordEncoder.encode("123456"));
                changed = true;
            }
            if (!Integer.valueOf(1).equals(user.getStatus())) {
                user.setStatus(1);
                changed = true;
            }
            if (!Integer.valueOf(0).equals(user.getDeleted())) {
                user.setDeleted(0);
                changed = true;
            }
            if (changed) {
                userMapper.updateById(user);
            }
        }
        Long userId = user.getId();
        Long roleId = role.getId();
        UserRole relation = userRoleMapper.selectOne(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getUserId, userId)
                .eq(UserRole::getRoleId, roleId));
        if (relation == null) {
            UserRole created = new UserRole();
            created.setUserId(userId);
            created.setRoleId(roleId);
            userRoleMapper.insert(created);
        }
    }

    private String defaultUserGroup(Role role) {
        if (RoleCodes.ADMINISTRATOR.equals(role.getRoleCode())) return "平台管理组";
        if (RoleCodes.REVIEWER.equals(role.getRoleCode())) return "知识审核组";
        return "综合检修班组";
    }

    private Long defaultTeamId(Role role) {
        if (!RoleCodes.USER.equals(role.getRoleCode())) return null;
        return maintenanceTeamService.findTeamIdByName(defaultUserGroup(role));
    }

    private Device ensureDevice(String model, String name, String category, String site) {
        List<Device> devices = deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                .eq(Device::getDeviceCode, model));
        if (!devices.isEmpty()) {
            Device device = devices.get(0);
            boolean changed = false;
            if (!name.equals(device.getDeviceName())) {
                device.setDeviceName(name);
                changed = true;
            }
            if (!model.equals(device.getDeviceModel())) {
                device.setDeviceModel(model);
                changed = true;
            }
            if (!category.equals(device.getCategory())) {
                device.setCategory(category);
                changed = true;
            }
            if (!site.equals(device.getManufacturer())) {
                device.setManufacturer(site);
                changed = true;
            }
            if (!Integer.valueOf(1).equals(device.getStatus())) {
                device.setStatus(1);
                changed = true;
            }
            if (!Integer.valueOf(0).equals(device.getDeleted())) {
                device.setDeleted(0);
                changed = true;
            }
            if (changed) {
                deviceMapper.updateById(device);
            }
            return device;
        }
        Device device = new Device();
        device.setDeviceCode(model);
        device.setDeviceName(name);
        device.setDeviceModel(model);
        device.setCategory(category);
        device.setManufacturer(site);
        device.setDescription("MVP 演示设备");
        device.setStatus(1);
        device.setDeleted(0);
        deviceMapper.insert(device);
        return device;
    }

    private void ensureSopTemplates(Device device) {
        if (device == null || device.getId() == null || device.getDeviceModel() == null) return;
        ensureSopTemplate(device, "A");
        ensureSopTemplate(device, "B");
    }

    private void ensureSopTemplate(Device device, String inspectionLevel) {
        String model = device.getDeviceModel();
        SopTemplate existing = sopTemplateMapper.selectOne(new LambdaQueryWrapper<SopTemplate>()
                .eq(SopTemplate::getDeviceModel, model)
                .eq(SopTemplate::getInspectionLevel, inspectionLevel)
                .eq(SopTemplate::getVersion, "1.0"));
        if (existing != null) return;

        SopTemplate template = new SopTemplate();
        template.setTemplateCode("SOP-" + model + "-" + inspectionLevel);
        template.setTitle(model + " " + inspectionLevel + "级检修标准作业指导书");
        template.setDeviceId(device.getId());
        template.setDeviceModel(model);
        template.setInspectionLevel(inspectionLevel);
        template.setVersion("1.0");
        template.setStepCount(4);
        template.setContentJson("[{"
                + "\"id\":\"safety-isolation\",\"title\":\"停机、断电与挂牌隔离\",\"risk\":\"高\","
                + "\"content\":\"确认" + model + "已停机，切断主电源并执行挂牌上锁。\","
                + "\"required\":true,\"safetyChecks\":[\"设备已停机\",\"主电源已断开\",\"挂牌上锁已完成\"]"
                + "},{"
                + "\"id\":\"fault-confirm\",\"title\":\"故障现象与报警码复核\",\"risk\":\"中\","
                + "\"content\":\"记录报警码、运行参数和现场异常现象，保留原始日志。\",\"required\":true,"
                + "\"measurementFields\":[{\"name\":\"报警码/关键参数\",\"unit\":\"\",\"required\":true}]"
                + "},{"
                + "\"id\":\"component-check\",\"title\":\"关键部件检查与处理\",\"risk\":\"中\","
                + "\"content\":\"按设备类型检查机械、电气、润滑和冷却部件，并记录处理结果。\",\"required\":true"
                + "},{"
                + "\"id\":\"test-archive\",\"title\":\"复测、试运行与归档\",\"risk\":\"低\","
                + "\"content\":\"恢复设备后试运行，记录复测结论并归档现场证据。\",\"required\":true,"
                + "\"measurementFields\":[{\"name\":\"复测结论\",\"unit\":\"\",\"required\":true}]"
                + "}]");
        template.setTemplateStatus(1);
        template.setDeleted(0);
        sopTemplateMapper.insert(template);
    }
}
