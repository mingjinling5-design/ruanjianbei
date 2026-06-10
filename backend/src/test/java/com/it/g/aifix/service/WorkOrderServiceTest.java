package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.model.LanguageModelService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkOrderServiceTest {

    @AfterEach
    void tearDown() {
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
        setUser(7L, "frontend-user");

        Map<String, Object> response = service.create(Map.of(
                "deviceName", "DX-2025 电机控制柜",
                "problemDesc", "E03 温升异常",
                "priority", "高"
        ));

        ArgumentCaptor<WorkOrder> captor = ArgumentCaptor.forClass(WorkOrder.class);
        verify(workOrderMapper).insert(captor.capture());
        WorkOrder saved = captor.getValue();
        assertThat(saved.getWorkOrderNo()).startsWith("WO");
        assertThat(saved.getSubmitterId()).isEqualTo(7L);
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
        setAdmin();

        List<Map<String, Object>> rows = service.list("处理中", "DX-2025");

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0))
                .containsEntry("id", "7")
                .containsEntry("code", "WO202605220001")
                .containsEntry("submitTime", "2026-05-22 10:30:00");
    }

    @Test
    void listReturnsCurrentUserRowsForNonAdmin() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(11L);
        workOrder.setWorkOrderNo("WO-USER-001");
        workOrder.setTitle("user work order");
        workOrder.setDeviceName("device A");
        workOrder.setProblemDesc("noise");
        workOrder.setSubmitterId(7L);
        workOrder.setDeleted(0);
        when(workOrderMapper.selectList(any())).thenReturn(List.of(workOrder));

        WorkOrderService service = newService(workOrderMapper, deviceMapper);
        setUser(7L, "frontend-user");

        List<Map<String, Object>> rows = service.list(null, null);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0))
                .containsEntry("id", "11")
                .containsEntry("code", "WO-USER-001")
                .containsEntry("submitterId", 7L);
    }

    @Test
    void listSanitizesHistoricalQuestionMarkNoise() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(8L);
        workOrder.setWorkOrderNo("WO-DIRTY");
        workOrder.setTitle("????");
        workOrder.setDeviceName("VF-800 ???");
        workOrder.setDeviceModel("VF-800");
        workOrder.setProblemDesc("demo-smoke ?????????????");
        workOrder.setStatus("?");
        workOrder.setPriority("?");
        workOrder.setSource("人工创建");
        workOrder.setContact("????");
        workOrder.setRecord("????????");
        when(workOrderMapper.selectList(any())).thenReturn(List.of(workOrder));

        WorkOrderService service = newService(workOrderMapper, deviceMapper);
        setAdmin();

        List<Map<String, Object>> rows = service.list(null, null);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0))
                .containsEntry("title", "未命名工单")
                .containsEntry("deviceName", "VF-800")
                .containsEntry("problemDesc", "demo-smoke")
                .containsEntry("status", "待处理")
                .containsEntry("priority", "中")
                .containsEntry("contact", "未分配")
                .containsEntry("record", "");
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
        setUser(8L, "smart-user");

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
        assertThat(saved.getSubmitterId()).isEqualTo(8L);
        assertThat(saved.getSource()).isEqualTo("AI 生成");
        assertThat(response.get("aiSteps").toString()).contains("安全隔离");
    }

    @Test
    void detailRejectsCrossUserWorkOrderAccess() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(9L);
        workOrder.setSubmitterId(101L);
        workOrder.setDeleted(0);
        when(workOrderMapper.selectById(9L)).thenReturn(workOrder);

        WorkOrderService service = newService(workOrderMapper, deviceMapper);
        setUser(202L, "other-user");

        assertThatThrownBy(() -> service.detail("9"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo(403));
    }

    @Test
    void updateRejectsClosedWorkOrder() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(10L);
        workOrder.setSubmitterId(7L);
        workOrder.setStatus("已关闭");
        workOrder.setDeleted(0);
        when(workOrderMapper.selectById(10L)).thenReturn(workOrder);

        WorkOrderService service = newService(workOrderMapper, deviceMapper);
        setUser(7L, "frontend-user");

        assertThatThrownBy(() -> service.update("10", Map.of("contact", "maintenance team A")))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo(400));
    }

    @Test
    void closeRejectsAlreadyClosedWorkOrder() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(10L);
        workOrder.setSubmitterId(7L);
        workOrder.setStatus("已关闭");
        workOrder.setDeleted(0);
        when(workOrderMapper.selectById(10L)).thenReturn(workOrder);

        WorkOrderService service = newService(workOrderMapper, deviceMapper);
        setUser(7L, "frontend-user");

        assertThatThrownBy(() -> service.close("10", Map.of()))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo(400));
    }

    @Test
    void summaryCarriesUserContextIntoAsyncModelCall() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        AtomicReference<AuthPrincipal> seenPrincipal = new AtomicReference<>();
        LanguageModelService languageModelService = new TestLanguageModelService((conversationId, prompt) -> {
            seenPrincipal.set(UserContextHolder.get());
            return """
                    {"aiJudgement":"bearing overheating","finalResult":"isolated and inspected","riskReminder":"lockout first","maintenanceAdvice":"record temperature"}
                    """;
        });

        WorkOrderService service = new WorkOrderService(
                workOrderMapper,
                deviceMapper,
                new ObjectMapper(),
                languageModelService,
                mock(PromptTemplateService.class)
        );
        setUser(17L, "async-user");

        Map<String, Object> response = service.summary(Map.of(
                "deviceName", "VF-800",
                "faultPhenomenon", "fan bearing overheating"
        ));

        assertThat(seenPrincipal.get()).isNotNull();
        assertThat(seenPrincipal.get().userId()).isEqualTo(17L);
        assertThat(response).containsEntry("generationMode", "LLM");
    }

    private WorkOrderService newService(WorkOrderMapper workOrderMapper, DeviceMapper deviceMapper) {
        return new WorkOrderService(
                workOrderMapper,
                deviceMapper,
                new ObjectMapper(),
                mock(LanguageModelService.class),
                mock(PromptTemplateService.class)
        );
    }

    private void setUser(Long userId, String username) {
        UserContextHolder.set(new AuthPrincipal(userId, username, List.of("USER")));
    }

    private void setAdmin() {
        UserContextHolder.set(new AuthPrincipal(1L, "admin", List.of("ADMINISTRATOR")));
    }

    private record TestLanguageModelService(ChatHandler handler) implements LanguageModelService {

        @Override
        public String chat(String conversationId, String prompt) {
            return handler.chat(conversationId, prompt);
        }

        @Override
        public org.springframework.web.servlet.mvc.method.annotation.SseEmitter streamChat(String conversationId, String prompt) {
            return new org.springframework.web.servlet.mvc.method.annotation.SseEmitter();
        }
    }

    private interface ChatHandler {
        String chat(String conversationId, String prompt);
    }
}
