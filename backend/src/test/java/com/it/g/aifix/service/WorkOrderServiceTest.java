package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.service.model.LanguageModelService;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkOrderServiceTest {

    @AfterEach
    void cleanup() {
        UserContextHolder.clear();
    }

    @Test
    void createGeneratesWorkOrderNoAndPersistsRecord() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        when(workOrderMapper.insert(any(WorkOrder.class))).thenAnswer(invocation -> {
            WorkOrder workOrder = invocation.getArgument(0, WorkOrder.class);
            workOrder.setId(1L);
            return 1;
        });

        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        Map<String, Object> response = service.create(Map.of(
                "deviceName", "DX-2025 电机控制柜",
                "problemDesc", "E03 温升异常",
                "priority", "高"
        ));

        ArgumentCaptor<WorkOrder> captor = ArgumentCaptor.forClass(WorkOrder.class);
        verify(workOrderMapper).insert(captor.capture());
        WorkOrder saved = captor.getValue();
        assertThat(saved.getWorkOrderNo()).startsWith("WO");
        assertThat(saved.getProblemDesc()).isEqualTo("E03 温升异常");
        assertThat(saved.getDeleted()).isZero();
        assertThat(response.get("code")).isEqualTo(saved.getWorkOrderNo());
        assertThat(response.get("id")).isEqualTo("1");
    }

    @Test
    void listReturnsFrontendCompatibleFields() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(7L);
        workOrder.setWorkOrderNo("WO202605220001");
        workOrder.setTitle("控制柜故障工单");
        workOrder.setDeviceName("DX-2025 电机控制柜");
        workOrder.setDeviceModel("DX-2025");
        workOrder.setProblemDesc("E03 温升异常");
        workOrder.setSubmitTime(LocalDateTime.of(2026, 5, 22, 10, 30));
        workOrder.setStatus("处理中");
        workOrder.setPriority("高");
        workOrder.setSource("人工创建");
        when(workOrderMapper.selectList(any())).thenReturn(List.of(workOrder));

        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        List<Map<String, Object>> rows = service.list("处理中", "DX-2025");

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0))
                .containsEntry("id", "7")
                .containsEntry("code", "WO202605220001")
                .containsEntry("submitTime", "2026-05-22 10:30:00");
    }

    @Test
    void detailThrowsBusinessExceptionWhenWorkOrderNotFound() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        when(workOrderMapper.selectById(404L)).thenReturn(null);
        when(workOrderMapper.selectOne(any())).thenReturn(null);

        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        assertThatThrownBy(() -> service.detail("404"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("工单不存在");
    }

    @Test
    void smartSubmitStoresAiStepsJson() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        when(workOrderMapper.insert(any(WorkOrder.class))).thenAnswer(invocation -> {
            WorkOrder workOrder = invocation.getArgument(0, WorkOrder.class);
            workOrder.setId(2L);
            return 1;
        });

        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        Map<String, Object> response = service.smartSubmit(Map.of(
                "deviceName", "VF-800 变频器",
                "faultPhenomenon", "过载报警",
                "aiJudgement", "疑似负载异常",
                "completedSteps", List.of(Map.of("title", "安全隔离")),
                "finalResult", "已完成断电检查"
        ));

        ArgumentCaptor<WorkOrder> captor = ArgumentCaptor.forClass(WorkOrder.class);
        verify(workOrderMapper).insert(captor.capture());
        WorkOrder saved = captor.getValue();
        assertThat(saved.getAiStepsJson()).contains("安全隔离");
        assertThat(saved.getSource()).isEqualTo("AI 生成");
        assertThat(response.get("aiSteps").toString()).contains("安全隔离");
    }

    @Test
    void summaryPropagatesAuthenticationContextToAsyncModelCall() {
        LanguageModelService modelService = mock(LanguageModelService.class);
        when(modelService.chat(any(), any())).thenAnswer(invocation -> {
            assertThat(UserContextHolder.get().userId()).isEqualTo(7L);
            return "{\"aiJudgement\":\"spark plug gap is out of range\","
                    + "\"finalResult\":\"replace and torque the spark plug\","
                    + "\"riskReminder\":\"allow the engine to cool\","
                    + "\"maintenanceAdvice\":\"record the measured gap\"}";
        });
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));
        WorkOrderService service = new WorkOrderService(
                mock(WorkOrderMapper.class),
                mock(DeviceMapper.class),
                mock(UserMapper.class),
                new ObjectMapper(),
                modelService,
                mock(PromptTemplateService.class),
                mock(JdbcTemplate.class)
        );

        Map<String, Object> summary = service.summary(Map.of(
                "deviceName", "motorcycle engine",
                "deviceModel", "MOTO-ENGINE-001",
                "faultPhenomenon", "spark plug gap is out of range"
        ));

        assertThat(summary).containsEntry("generationMode", "LLM");
        assertThat(summary.get("aiJudgement")).isEqualTo("spark plug gap is out of range");
    }

    @Test
    void myWorkOrdersCombinesAssignedAndLegacyContactOrders() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder assigned = new WorkOrder();
        assigned.setId(20L);
        assigned.setWorkOrderNo("WO-ASSIGNED");
        assigned.setAssignedUserId(7L);
        assigned.setSubmitTime(LocalDateTime.now());
        assigned.setDeleted(0);
        WorkOrder legacy = new WorkOrder();
        legacy.setId(19L);
        legacy.setWorkOrderNo("WO-LEGACY");
        legacy.setContact("worker");
        legacy.setSubmitTime(LocalDateTime.now().minusMinutes(1));
        legacy.setDeleted(0);
        when(workOrderMapper.selectList(any())).thenReturn(List.of(assigned), List.of(legacy));
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));
        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        List<Map<String, Object>> rows = service.myWorkOrders(null, null);

        assertThat(rows).extracting(row -> row.get("code")).containsExactly("WO-ASSIGNED", "WO-LEGACY");
    }

    @Test
    void maintenanceUserCannotViewOrModifyAnotherUsersOrder() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(9L);
        workOrder.setAssignedUserId(8L);
        workOrder.setContact("worker");
        workOrder.setStatus("处理中");
        workOrder.setDeleted(0);
        when(workOrderMapper.selectById(9L)).thenReturn(workOrder);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));
        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        assertThatThrownBy(() -> service.detail("9"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("只能查看分派给自己的工单");
        assertThatThrownBy(() -> service.update("9", Map.of("record", "越权修改")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("只能处理分派给自己的工单");
    }

    @Test
    void teamMemberCanViewUnassignedTeamOrder() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(14L);
        workOrder.setWorkOrderNo("PM-TEAM-14");
        workOrder.setTitle("班组保养工单");
        workOrder.setAssignedTeam("机修班组");
        workOrder.setStatus("待接单");
        workOrder.setDeleted(0);
        User user = new User();
        user.setId(7L);
        user.setGroupName("机修班组");
        user.setTeamId(3L);
        user.setStatus(1);
        user.setDeleted(0);
        when(workOrderMapper.selectById(14L)).thenReturn(workOrder);
        when(userMapper.selectById(7L)).thenReturn(user);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));
        WorkOrderService service = new WorkOrderService(
                workOrderMapper, deviceMapper, userMapper, new ObjectMapper(),
                mock(LanguageModelService.class), mock(PromptTemplateService.class), mock(JdbcTemplate.class)
        );

        Map<String, Object> result = service.detail("14");

        assertThat(result).containsEntry("code", "PM-TEAM-14").containsEntry("assignedTeam", "机修班组");
    }

    @Test
    void maintenanceUserCannotCloseAssignedOrder() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(10L);
        workOrder.setAssignedUserId(7L);
        workOrder.setStatus("待确认");
        workOrder.setDeleted(0);
        when(workOrderMapper.selectById(10L)).thenReturn(workOrder);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));
        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        assertThatThrownBy(() -> service.close("10", Map.of()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("只有管理员");
    }

    @Test
    void legacyReviewerRoleCannotCloseOrder() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        UserContextHolder.set(new AuthPrincipal(9L, "legacy-auditor", List.of("REVIEWER")));
        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        assertThatThrownBy(() -> service.close("10", Map.of()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("只有管理员");
    }

    @Test
    void administratorClosingPreventiveOrderUpdatesDeviceWithoutReenablingIt() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(11L);
        workOrder.setDeviceId(5L);
        workOrder.setSource("预防性维护");
        workOrder.setStatus("待确认");
        workOrder.setFinalResult("保养完成，复测正常");
        workOrder.setDeleted(0);
        Device device = new Device();
        device.setId(5L);
        device.setStatus(0);
        device.setRunningStatus("检修中");
        device.setDeleted(0);
        when(workOrderMapper.selectById(11L)).thenReturn(workOrder);
        when(workOrderMapper.selectCount(any())).thenReturn(0L);
        when(deviceMapper.selectById(5L)).thenReturn(device);
        UserContextHolder.set(new AuthPrincipal(2L, "admin", List.of("ADMINISTRATOR")));
        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        Map<String, Object> result = service.update("11", Map.of("status", "已关闭"));

        assertThat(result).containsEntry("status", "已关闭");
        assertThat(workOrder.getFinishTime()).isNotNull();
        assertThat(device.getStatus()).isZero();
        assertThat(device.getRunningStatus()).isEqualTo("停用");
        assertThat(device.getLastInspectionAt()).isEqualTo(LocalDate.now());
        verify(deviceMapper).updateById(device);
    }

    @Test
    void activeSafetyPermitPreventsAdministratorFromClosingOrder() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(12L);
        workOrder.setStatus("待确认");
        workOrder.setDeleted(0);
        when(workOrderMapper.selectById(12L)).thenReturn(workOrder);
        when(jdbcTemplate.queryForObject(any(String.class), any(Class.class), any(Object[].class))).thenReturn(1);
        UserContextHolder.set(new AuthPrincipal(2L, "admin", List.of("ADMINISTRATOR")));
        WorkOrderService service = newService(workOrderMapper, deviceMapper, jdbcTemplate);

        assertThatThrownBy(() -> service.update("12", Map.of("status", "已关闭")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("安全作业许可证");
    }

    @Test
    void maintenanceUserCannotCreateOrderForAnotherAssignee() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));
        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        assertThatThrownBy(() -> service.create(Map.of(
                "title", "越权工单", "assignedUserId", 8
        ))).isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能把新建工单分派给其他人员");
    }

    @Test
    void genericUpdateCannotBypassAssignmentWorkflow() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(13L);
        workOrder.setStatus("待分派");
        workOrder.setDeleted(0);
        when(workOrderMapper.selectById(13L)).thenReturn(workOrder);
        UserContextHolder.set(new AuthPrincipal(2L, "admin", List.of("ADMINISTRATOR")));
        WorkOrderService service = newService(workOrderMapper, deviceMapper);

        assertThatThrownBy(() -> service.update("13", Map.of("assignedUserId", 7)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("专用分派接口");
    }

    private WorkOrderService newService(WorkOrderMapper workOrderMapper, DeviceMapper deviceMapper) {
        return newService(workOrderMapper, deviceMapper, mock(JdbcTemplate.class));
    }

    private WorkOrderService newService(WorkOrderMapper workOrderMapper, DeviceMapper deviceMapper,
                                        JdbcTemplate jdbcTemplate) {
        return new WorkOrderService(
                workOrderMapper,
                deviceMapper,
                mock(UserMapper.class),
                new ObjectMapper(),
                mock(LanguageModelService.class),
                mock(PromptTemplateService.class),
                jdbcTemplate
        );
    }
}
