package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.sql.Timestamp;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;

class MaintenanceOperationsServiceTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
    private final DeviceMapper deviceMapper = mock(DeviceMapper.class);
    private final UserMapper userMapper = mock(UserMapper.class);
    private final MaintenanceOperationsService service = new MaintenanceOperationsService(
            jdbcTemplate, workOrderMapper, deviceMapper, userMapper, new ObjectMapper()
    );

    @AfterEach
    void cleanup() {
        UserContextHolder.clear();
    }

    @Test
    void assignsWorkOrderToRealEnabledUser() {
        WorkOrder order = new WorkOrder();
        order.setId(1L);
        order.setWorkOrderNo("WO-1");
        order.setTitle("测试工单");
        order.setPriority("高");
        order.setStatus("待分派");
        order.setDeleted(0);
        User user = new User();
        user.setId(7L);
        user.setUsername("worker");
        user.setRealName("维修人员");
        user.setGroupName("机修班");
        user.setTeamId(3L);
        user.setStatus(1);
        user.setDeleted(0);
        when(workOrderMapper.selectById(1L)).thenReturn(order);
        when(userMapper.selectById(7L)).thenReturn(user);
        UserContextHolder.set(new AuthPrincipal(2L, "admin", List.of("ADMINISTRATOR")));

        Map<String, Object> result = service.assignWorkOrder("1", Map.of("assigneeUserId", 7, "comment", "立即处理"));

        assertThat(result.get("assignedUserId")).isEqualTo(7L);
        assertThat(result.get("status")).isEqualTo("待接单");
        verify(workOrderMapper).updateById(order);
        verify(jdbcTemplate).update(anyString(), any(Object[].class));
    }

    @Test
    void assignsWorkOrderToWholeEnabledTeam() {
        WorkOrder order = new WorkOrder();
        order.setId(1L);
        order.setWorkOrderNo("WO-1");
        order.setTitle("班组协同工单");
        order.setPriority("高");
        order.setStatus("待分派");
        order.setDeleted(0);
        when(workOrderMapper.selectById(1L)).thenReturn(order);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);
        UserContextHolder.set(new AuthPrincipal(2L, "admin", List.of("ADMINISTRATOR")));

        Map<String, Object> result = service.assignWorkOrder("1", Map.of(
                "assignmentType", "TEAM",
                "teamId", 3,
                "assignedTeam", "机修班",
                "comment", "班组协同处理"
        ));

        assertThat(result.get("assignedUserId")).isNull();
        assertThat(result).containsEntry("assignedTeam", "机修班").containsEntry("status", "待接单");
        verify(workOrderMapper).updateById(order);
        verify(jdbcTemplate).update(anyString(), any(Object[].class));
    }

    @Test
    void rejectsAssignmentForCompletedOrder() {
        WorkOrder order = new WorkOrder();
        order.setId(1L);
        order.setStatus("已完成");
        order.setDeleted(0);
        when(workOrderMapper.selectById(1L)).thenReturn(order);

        assertThatThrownBy(() -> service.assignWorkOrder("1", Map.of("assigneeUserId", 7)))
                .hasMessageContaining("不能再次分派");
    }

    @Test
    void rejectsAssignmentWhenMaintenanceUserHasNoTeam() {
        WorkOrder order = new WorkOrder();
        order.setId(1L);
        order.setStatus("待分派");
        order.setDeleted(0);
        User user = new User();
        user.setId(7L);
        user.setStatus(1);
        user.setDeleted(0);
        when(workOrderMapper.selectById(1L)).thenReturn(order);
        when(userMapper.selectById(7L)).thenReturn(user);

        assertThatThrownBy(() -> service.assignWorkOrder("1", Map.of("assigneeUserId", 7)))
                .hasMessageContaining("维修班组");
    }

    @Test
    void rejectsPauseBeforeOrderIsAccepted() {
        WorkOrder order = new WorkOrder();
        order.setId(1L);
        order.setStatus("待接单");
        order.setAssignedUserId(7L);
        order.setDeleted(0);
        when(workOrderMapper.selectById(1L)).thenReturn(order);
        UserContextHolder.set(new AuthPrincipal(2L, "admin", List.of("ADMINISTRATOR")));

        assertThatThrownBy(() -> service.pauseWorkOrder("1", Map.of("reason", "等待备件")))
                .hasMessageContaining("已接单");
    }

    @Test
    void acceptingAssignedOrderMarksDeviceUnderMaintenanceAndUsesCurrentTeam() {
        WorkOrder order = new WorkOrder();
        order.setId(11L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setAssignedTeam("旧班组");
        order.setStatus("待接单");
        order.setDeleted(0);
        User user = enabledMaintenanceUser();
        Device device = new Device();
        device.setId(5L);
        device.setStatus(1);
        device.setDeleted(0);
        when(workOrderMapper.selectById(11L)).thenReturn(order);
        when(userMapper.selectById(7L)).thenReturn(user);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        Map<String, Object> result = service.acceptWorkOrder("11");

        assertThat(result).containsEntry("status", "处理中").containsEntry("assignedTeam", "机修班组");
        assertThat(order.getAcceptedAt()).isNotNull();
        assertThat(device.getRunningStatus()).isEqualTo("检修中");
        verify(deviceMapper).updateById(device);
    }

    @Test
    void acceptingLegacyOrderRepairsAcceptedAtAndStatusMismatch() {
        WorkOrder order = new WorkOrder();
        order.setId(15L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setAssignedTeam("机修班组");
        order.setAcceptedAt(LocalDateTime.now().minusMinutes(10));
        order.setStatus("待接单");
        order.setDeleted(0);
        User user = enabledMaintenanceUser();
        Device device = new Device();
        device.setId(5L);
        device.setStatus(1);
        device.setDeleted(0);
        when(workOrderMapper.selectById(15L)).thenReturn(order);
        when(userMapper.selectById(7L)).thenReturn(user);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        Map<String, Object> result = service.acceptWorkOrder("15");

        assertThat(result).containsEntry("status", "处理中");
        assertThat(order.getStatus()).isEqualTo("处理中");
        verify(workOrderMapper).updateById(order);
        verify(deviceMapper).updateById(device);
    }

    @Test
    void acceptingLegacyProcessedOrderRepairsAcceptedAtAndStatusMismatch() {
        WorkOrder order = new WorkOrder();
        order.setId(17L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setAssignedTeam("机修班组");
        order.setAcceptedAt(LocalDateTime.now().minusMinutes(10));
        order.setStatus("待处理");
        order.setDeleted(0);
        User user = enabledMaintenanceUser();
        Device device = new Device();
        device.setId(5L);
        device.setStatus(1);
        device.setDeleted(0);
        when(workOrderMapper.selectById(17L)).thenReturn(order);
        when(userMapper.selectById(7L)).thenReturn(user);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        Map<String, Object> result = service.acceptWorkOrder("17");

        assertThat(result).containsEntry("status", "处理中");
        assertThat(order.getStatus()).isEqualTo("处理中");
        verify(workOrderMapper).updateById(order);
        verify(deviceMapper).updateById(device);
    }

    @Test
    void maintenanceEventMovesAcceptedOrderToPendingConfirmation() {
        WorkOrder order = new WorkOrder();
        order.setId(12L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setStatus("处理中");
        order.setAcceptedAt(LocalDateTime.now().minusMinutes(30));
        order.setSubmitTime(LocalDateTime.now().minusHours(1));
        order.setDeleted(0);
        Device device = new Device();
        device.setId(5L);
        device.setStatus(1);
        device.setDeleted(0);
        when(workOrderMapper.selectById(12L)).thenReturn(order);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        Map<String, Object> result = service.saveMaintenanceEvent("12", Map.of(
                "failureMode", "轴承温升",
                "repairAction", "更换轴承并复测",
                "finalResult", "温升恢复正常",
                "submitForConfirmation", true
        ));

        assertThat(order.getStatus()).isEqualTo("待确认");
        assertThat(order.getFinalResult()).isEqualTo("温升恢复正常");
        assertThat(result).extractingByKey("workOrder").asString().contains("待确认");
        verify(workOrderMapper).updateById(order);
    }

    @Test
    void maintenanceEventRejectsSubmissionWhileSafetyPermitIsActive() {
        WorkOrder order = new WorkOrder();
        order.setId(16L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setStatus("处理中");
        order.setAcceptedAt(LocalDateTime.now().minusMinutes(30));
        order.setDeleted(0);
        when(workOrderMapper.selectById(16L)).thenReturn(order);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        assertThatThrownBy(() -> service.saveMaintenanceEvent("16", Map.of(
                "failureMode", "轴承温升", "repairAction", "关闭前复测"
        ))).hasMessageContaining("关闭安全作业许可证");

        verify(workOrderMapper, never()).updateById(order);
    }

    @Test
    void rejectsMaintenanceEventBeforeOrderIsAccepted() {
        WorkOrder order = new WorkOrder();
        order.setId(13L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setStatus("待接单");
        order.setDeleted(0);
        when(workOrderMapper.selectById(13L)).thenReturn(order);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        assertThatThrownBy(() -> service.saveMaintenanceEvent("13", Map.of(
                "failureMode", "例行保养", "repairAction", "完成润滑"
        ))).hasMessageContaining("必须先接单");
    }

    @Test
    void maintenanceEventDefaultsDoNotAutoSubmitWithoutUserConfirmation() {
        WorkOrder order = new WorkOrder();
        order.setId(14L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setStatus("处理中");
        order.setSubmitTime(LocalDateTime.now());
        order.setAcceptedAt(LocalDateTime.now().plusSeconds(1));
        order.setDeleted(0);
        Device device = new Device();
        device.setId(5L);
        device.setStatus(1);
        device.setDeleted(0);
        when(workOrderMapper.selectById(14L)).thenReturn(order);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        service.saveMaintenanceEvent("14", Map.of(
                "failureMode", "周期保养", "repairAction", "完成保养与复测"
        ));

        // 维修历史未人工确认：不自动提交工单，状态保持处理中
        assertThat(order.getStatus()).isEqualTo("处理中");
    }

    @Test
    void maintenanceEventPersistsStructuredFieldsAndMetrics() {
        WorkOrder order = new WorkOrder();
        order.setId(15L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setStatus("处理中");
        order.setAcceptedAt(LocalDateTime.now().minusHours(2));
        order.setSubmitTime(LocalDateTime.now().minusHours(3));
        order.setDeleted(0);
        Device device = new Device();
        device.setId(5L);
        device.setStatus(1);
        device.setDeleted(0);
        when(workOrderMapper.selectById(15L)).thenReturn(order);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        service.saveMaintenanceEvent("15", Map.ofEntries(
                Map.entry("failureMode", "轴承温升"),
                Map.entry("failureComponent", "水泵总成"),
                Map.entry("rootCause", "轴承润滑不足"),
                Map.entry("rootCauseCode", "LUBRICATION"),
                Map.entry("repairAction", "更换轴承并复测"),
                Map.entry("repairActionCode", "REPLACE"),
                Map.entry("spareParts", "深沟球轴承 6205 ×1"),
                Map.entry("cost", 320.5),
                Map.entry("requiresFollowup", true),
                Map.entry("repeatFailure", true),
                Map.entry("downtimeStartedAt", "2026-08-15T10:00:00"),
                Map.entry("restoredAt", "2026-08-15T12:30:00"),
                Map.entry("repairStartedAt", "2026-08-15T10:30:00"),
                Map.entry("repairCompletedAt", "2026-08-15T11:20:00")
        ));

        org.mockito.ArgumentCaptor<Object[]> captor = org.mockito.ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).update(org.mockito.ArgumentMatchers.contains("INSERT INTO maintenance_events"), captor.capture());
        Object[] args = captor.getValue();
        // 结构化字段顺序：work_order_id, device_id, failure_mode, failure_component, root_cause, root_cause_code,
        // repair_action, repair_action_code, spare_parts, cost, requires_followup, 时间×4, downtime_minutes, repair_minutes, ...
        assertThat(args[2]).isEqualTo("轴承温升");
        assertThat(args[5]).isEqualTo("LUBRICATION");
        assertThat(args[7]).isEqualTo("REPLACE");
        assertThat(args[8]).isEqualTo("深沟球轴承 6205 ×1");
        assertThat(((Number) args[9]).doubleValue()).isEqualTo(320.5);
        assertThat(((Number) args[10]).intValue()).isEqualTo(1);
        // 系统计算：停机 150 分钟，维修 50 分钟
        assertThat(((Number) args[15]).longValue()).isEqualTo(150L);
        assertThat(((Number) args[16]).longValue()).isEqualTo(50L);
        // 未显式确认提交：状态保持处理中
        assertThat(order.getStatus()).isEqualTo("处理中");
    }

    @Test
    void enabledAutomaticPlanRequiresAssignee() {
        Device device = new Device();
        device.setId(5L);
        device.setDeleted(0);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        UserContextHolder.set(new AuthPrincipal(2L, "admin", List.of("ADMINISTRATOR")));

        assertThatThrownBy(() -> service.createPreventivePlan(Map.of(
                "deviceId", 5,
                "planName", "月度保养",
                "cycleDays", 30,
                "enabled", 1,
                "autoCreateOrder", 1
        ))).hasMessageContaining("必须选择个人或班组负责人");
    }

    @Test
    void automaticPlanCreatesOrderWithRealAssigneeTeam() {
        Timestamp scheduled = Timestamp.valueOf(LocalDateTime.now().minusMinutes(5));
        Timestamp next = Timestamp.valueOf(LocalDateTime.now().plusDays(30));
        Map<String, Object> plan = Map.ofEntries(
                Map.entry("id", 21L), Map.entry("device_id", 5L), Map.entry("plan_name", "月度保养"),
                Map.entry("instructions", "检查润滑与紧固"), Map.entry("assignee_user_id", 7L),
                Map.entry("priority", "中"), Map.entry("next_run_at", scheduled),
                Map.entry("cycle_days", 30), Map.entry("auto_create_order", 1)
        );
        Device device = new Device();
        device.setId(5L);
        device.setDeviceName("循环泵");
        device.setDeviceModel("P-100");
        device.setDeleted(0);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        when(userMapper.selectById(7L)).thenReturn(enabledMaintenanceUser());
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(plan));
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        when(jdbcTemplate.queryForObject(anyString(), eq(Timestamp.class), any(Object[].class))).thenReturn(next);
        when(workOrderMapper.insert(any(WorkOrder.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, WorkOrder.class).setId(31L);
            return 1;
        });
        UserContextHolder.set(new AuthPrincipal(2L, "admin", List.of("ADMINISTRATOR")));

        Map<String, Object> result = service.runDuePreventivePlans();

        ArgumentCaptor<WorkOrder> captor = ArgumentCaptor.forClass(WorkOrder.class);
        verify(workOrderMapper).insert(captor.capture());
        assertThat(captor.getValue().getAssignedTeam()).isEqualTo("机修班组");
        assertThat(captor.getValue().getAssignedUserId()).isEqualTo(7L);
        assertThat(captor.getValue().getStatus()).isEqualTo("待接单");
        assertThat(result).containsEntry("createdCount", 1);
        assertThat(device.getNextMaintenanceAt()).isEqualTo(next.toLocalDateTime().toLocalDate());
    }

    @Test
    void automaticTeamPlanCreatesOrderThatTeamMembersCanAccept() {
        Timestamp scheduled = Timestamp.valueOf(LocalDateTime.now().minusMinutes(5));
        Timestamp next = Timestamp.valueOf(LocalDateTime.now().plusDays(30));
        Map<String, Object> plan = Map.ofEntries(
                Map.entry("id", 22L), Map.entry("device_id", 5L), Map.entry("plan_name", "班组月度保养"),
                Map.entry("instructions", "检查风机与接线"), Map.entry("assignedTeam", "机修班组"),
                Map.entry("priority", "中"), Map.entry("next_run_at", scheduled),
                Map.entry("cycle_days", 30), Map.entry("auto_create_order", 1)
        );
        Device device = new Device();
        device.setId(5L);
        device.setDeviceName("循环泵");
        device.setDeviceModel("P-100");
        device.setDeleted(0);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(plan));
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        when(jdbcTemplate.queryForObject(anyString(), eq(Timestamp.class), any(Object[].class))).thenReturn(next);
        when(workOrderMapper.insert(any(WorkOrder.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, WorkOrder.class).setId(32L);
            return 1;
        });
        UserContextHolder.set(new AuthPrincipal(2L, "admin", List.of("ADMINISTRATOR")));

        service.runDuePreventivePlans();

        ArgumentCaptor<WorkOrder> captor = ArgumentCaptor.forClass(WorkOrder.class);
        verify(workOrderMapper).insert(captor.capture());
        assertThat(captor.getValue().getAssignedTeam()).isEqualTo("机修班组");
        assertThat(captor.getValue().getAssignedUserId()).isNull();
        assertThat(captor.getValue().getStatus()).isEqualTo("待接单");
    }

    @Test
    void highRiskPermitRequiresIsolationPointAndLockTag() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.ofEntries(
                Map.entry("id", 10L), Map.entry("operator_id", 7L), Map.entry("permit_status", "DRAFT"),
                Map.entry("risk_level", "HIGH"), Map.entry("energy_isolated", 0), Map.entry("lockout_tagout", 0),
                Map.entry("zero_energy_verified", 0), Map.entry("ppe_confirmed", 0),
                Map.entry("operator_signature", ""), Map.entry("evidence_json", "[]"), Map.entry("notes", "")
        )));
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        assertThatThrownBy(() -> service.submitSafetyPermit(10L, Map.of(
                "energyIsolated", true, "lockoutTagout", true, "zeroEnergyVerified", true,
                "ppeConfirmed", true, "operatorSignature", "维修员",
                "evidences", List.of(Map.of("type", "FIELD_EVIDENCE", "value", "现场照片"))
        ))).hasMessageContaining("能源隔离点");
    }

    @Test
    void maintenanceUserCannotViewAnotherUsersPermit() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.ofEntries(
                Map.entry("id", 10L), Map.entry("operator_id", 8L), Map.entry("assigned_user_id", 9L),
                Map.entry("permit_status", "DRAFT")
        )));
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        assertThatThrownBy(() -> service.safetyPermit(10L))
                .hasMessageContaining("只能查看本人创建或本人负责工单");
    }

    @Test
    void maintenanceUserCannotAdjustInventory() {
        when(jdbcTemplate.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.ofEntries(
                Map.entry("id", 3L), Map.entry("part_status", "ACTIVE"),
                Map.entry("stock_quantity", 10), Map.entry("safety_stock", 2)
        ));
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        assertThatThrownBy(() -> service.inventoryTransaction(3L, Map.of(
                "transactionType", "ADJUST", "quantity", 5
        ))).hasMessageContaining("只能执行工单领用或退库");
        verify(jdbcTemplate, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void maintenanceUserCanConsumePartOnlyForOwnAcceptedOrder() {
        when(jdbcTemplate.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.ofEntries(
                Map.entry("id", 3L), Map.entry("part_status", "ACTIVE"),
                Map.entry("stock_quantity", 10), Map.entry("safety_stock", 2)
        ));
        WorkOrder order = new WorkOrder();
        order.setId(20L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setAcceptedAt(LocalDateTime.now().minusMinutes(10));
        order.setStatus("处理中");
        order.setDeleted(0);
        when(workOrderMapper.selectById(20L)).thenReturn(order);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        Map<String, Object> result = service.inventoryTransaction(3L, Map.of(
                "transactionType", "OUT", "quantity", 2, "workOrderId", 20
        ));

        assertThat(result.get("stock_quantity")).isEqualTo(new java.math.BigDecimal("8"));
        verify(jdbcTemplate, org.mockito.Mockito.times(2)).update(anyString(), any(Object[].class));
    }

    @Test
    void maintenanceUserCannotConsumePartOutsideDeviceBom() {
        when(jdbcTemplate.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.ofEntries(
                Map.entry("id", 3L), Map.entry("part_status", "ACTIVE"),
                Map.entry("stock_quantity", 10), Map.entry("safety_stock", 2)
        ));
        WorkOrder order = new WorkOrder();
        order.setId(20L);
        order.setDeviceId(5L);
        order.setAssignedUserId(7L);
        order.setAcceptedAt(LocalDateTime.now().minusMinutes(10));
        order.setStatus("处理中");
        order.setDeleted(0);
        when(workOrderMapper.selectById(20L)).thenReturn(order);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        assertThatThrownBy(() -> service.inventoryTransaction(3L, Map.of(
                "transactionType", "OUT", "quantity", 1, "workOrderId", 20
        ))).hasMessageContaining("设备BOM");
    }

    @Test
    void returnQuantityCannotExceedOutstandingIssue() {
        when(jdbcTemplate.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.ofEntries(
                Map.entry("id", 3L), Map.entry("part_status", "ACTIVE"),
                Map.entry("stock_quantity", 10), Map.entry("safety_stock", 2)
        ));
        WorkOrder order = new WorkOrder();
        order.setId(20L);
        order.setAssignedUserId(7L);
        order.setAcceptedAt(LocalDateTime.now().minusMinutes(10));
        order.setStatus("处理中");
        order.setDeleted(0);
        when(workOrderMapper.selectById(20L)).thenReturn(order);
        when(jdbcTemplate.queryForObject(anyString(), eq(java.math.BigDecimal.class), any(Object[].class)))
                .thenReturn(new java.math.BigDecimal("1"));
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        assertThatThrownBy(() -> service.inventoryTransaction(3L, Map.of(
                "transactionType", "RETURN", "quantity", 2, "workOrderId", 20
        ))).hasMessageContaining("不能超过");
    }

    @Test
    void maintenanceUserWithoutDeviceFilterSeesOnlyAssignedPreventivePlans() {
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        service.preventivePlans(null, false);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> argsCaptor = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(sqlCaptor.capture(), argsCaptor.capture());
        assertThat(sqlCaptor.getValue()).contains("p.assignee_user_id=?");
        assertThat(argsCaptor.getValue()).containsExactly(7L);
    }

    private User enabledMaintenanceUser() {
        User user = new User();
        user.setId(7L);
        user.setUsername("worker");
        user.setRealName("维修人员");
        user.setGroupName("机修班组");
        user.setTeamId(3L);
        user.setStatus(1);
        user.setDeleted(0);
        return user;
    }
}
