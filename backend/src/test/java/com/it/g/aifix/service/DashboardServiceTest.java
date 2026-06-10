package com.it.g.aifix.service;

import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardServiceTest {

    @Test
    void highRiskDeviceStatCountsDistinctDevicesFromOpenHighPriorityOrders() {
        WorkOrderMapper workOrderMapper = mock(WorkOrderMapper.class);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        TaskAlertMapper alertMapper = mock(TaskAlertMapper.class);
        KnowledgeDocumentService documentService = mock(KnowledgeDocumentService.class);
        when(workOrderMapper.selectCount(any())).thenReturn(0L);
        when(documentMapper.selectCount(any())).thenReturn(0L);
        when(deviceMapper.selectList(any())).thenReturn(List.of());
        when(alertMapper.selectList(any())).thenReturn(List.of());
        when(documentService.listPendingForAudit(any())).thenReturn(List.of());
        when(workOrderMapper.selectList(any())).thenReturn(List.of(
                workOrder(1L),
                workOrder(1L),
                workOrder(2L),
                workOrder(null)
        ));
        DashboardService service = new DashboardService(
                workOrderMapper,
                documentMapper,
                deviceMapper,
                alertMapper,
                documentService
        );

        Map<String, Object> dashboard = service.dashboard();

        @SuppressWarnings("unchecked")
        List<Map<String, String>> stats = (List<Map<String, String>>) dashboard.get("stats");
        assertThat(stats.get(3)).containsEntry("label", "高风险设备").containsEntry("value", "2");
    }

    private WorkOrder workOrder(Long deviceId) {
        WorkOrder workOrder = new WorkOrder();
        workOrder.setDeviceId(deviceId);
        workOrder.setTitle("high priority");
        workOrder.setProblemDesc("risk");
        return workOrder;
    }
}
