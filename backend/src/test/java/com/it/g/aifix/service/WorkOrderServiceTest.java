package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.service.model.LanguageModelService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkOrderServiceTest {

    @Test
    void createGeneratesWorkOrderNoAndPersistsRecord() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        LanguageModelService languageModelService = mock(LanguageModelService.class);
        when(workOrderMapper.insert(any(WorkOrder.class))).thenAnswer(invocation -> {
            WorkOrder workOrder = invocation.getArgument(0, WorkOrder.class);
            workOrder.setId(1L);
            return 1;
        });

        WorkOrderService service = new WorkOrderService(workOrderMapper, deviceMapper, new ObjectMapper(), PromptTemplateService.empty(), languageModelService);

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
        LanguageModelService languageModelService = mock(LanguageModelService.class);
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

        WorkOrderService service = new WorkOrderService(workOrderMapper, deviceMapper, new ObjectMapper(), PromptTemplateService.empty(), languageModelService);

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
        LanguageModelService languageModelService = mock(LanguageModelService.class);
        when(workOrderMapper.selectById(404L)).thenReturn(null);
        when(workOrderMapper.selectOne(any())).thenReturn(null);

        WorkOrderService service = new WorkOrderService(workOrderMapper, deviceMapper, new ObjectMapper(), PromptTemplateService.empty(), languageModelService);

        assertThatThrownBy(() -> service.detail("404"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("工单不存在");
    }

    @Test
    void smartSubmitStoresAiStepsJson() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        LanguageModelService languageModelService = mock(LanguageModelService.class);
        when(workOrderMapper.insert(any(WorkOrder.class))).thenAnswer(invocation -> {
            WorkOrder workOrder = invocation.getArgument(0, WorkOrder.class);
            workOrder.setId(2L);
            return 1;
        });

        WorkOrderService service = new WorkOrderService(workOrderMapper, deviceMapper, new ObjectMapper(), PromptTemplateService.empty(), languageModelService);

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
        assertThat(saved.getAiStepsJson()).isNotEmpty();
        assertThat(saved.getAiStepsJson().get(0).getTitle()).isEqualTo("安全隔离");
        assertThat(saved.getSource()).isEqualTo("AI 生成");
        assertThat(response.get("aiSteps")).isInstanceOf(List.class);
        assertThat(((List<?>) response.get("aiSteps"))).isNotEmpty();
    }
}
