package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.TaskAlert;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.dto.response.AuditListItemResponse;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MM-dd");

    private final WorkOrderMapper workOrderMapper;
    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final DeviceMapper deviceMapper;
    private final TaskAlertMapper taskAlertMapper;
    private final KnowledgeDocumentService knowledgeDocumentService;
    private final DeviceConditionService deviceConditionService;

    public DashboardService(
            WorkOrderMapper workOrderMapper,
            KnowledgeDocumentMapper knowledgeDocumentMapper,
            DeviceMapper deviceMapper,
            TaskAlertMapper taskAlertMapper,
            KnowledgeDocumentService knowledgeDocumentService,
            DeviceConditionService deviceConditionService
    ) {
        this.workOrderMapper = workOrderMapper;
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.deviceMapper = deviceMapper;
        this.taskAlertMapper = taskAlertMapper;
        this.knowledgeDocumentService = knowledgeDocumentService;
        this.deviceConditionService = deviceConditionService;
    }

    public Map<String, Object> dashboard() {
        // stats
        long pendingWorkOrders = workOrderMapper.selectCount(
                new LambdaQueryWrapper<WorkOrder>()
                        .ne(WorkOrder::getStatus, "\u5df2\u5b8c\u6210")
                        .eq(WorkOrder::getDeleted, 0));
        long totalDocuments = knowledgeDocumentMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeDocument>()
                        .eq(KnowledgeDocument::getDeleted, 0));
        Map<String, Object> healthOverview = deviceConditionService.overview();
        Object riskValue = healthOverview.get("risk");
        long highRiskDevices = riskValue instanceof Number ? ((Number) riskValue).longValue() : 0;
        String avgResponse = computeAverageResponseTime();

        List<Map<String, String>> stats = List.of(
                Map.of("label", "\u5f85\u5904\u7406\u5de5\u5355", "value", String.valueOf(pendingWorkOrders), "trend", ""),
                Map.of("label", "\u77e5\u8bc6\u6587\u6863", "value", String.valueOf(totalDocuments), "trend", ""),
                Map.of("label", "\u5e73\u5747\u54cd\u5e94", "value", avgResponse, "trend", ""),
                Map.of("label", "\u9ad8\u98ce\u9669\u8bbe\u5907", "value", String.valueOf(highRiskDevices), "trend", ""));

        // todos
        Object todos = knowledgeDocumentService.listPendingForAudit("all");

        // charts data
        Map<String, Object> daysAndBars = buildDaysAndBars();
        List<Map<String, Object>> assets = buildAssets(healthOverview);
        List<Map<String, Object>> risks = buildRisks();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("todos", todos);
        result.put("days", daysAndBars.get("days"));
        result.put("bars", daysAndBars.get("bars"));
        result.put("assets", assets);
        result.put("risks", risks);
        return result;
    }

    public Map<String, Object> charts() {
        Map<String, Object> daysAndBars = buildDaysAndBars();
        List<Map<String, Object>> assets = buildAssets(deviceConditionService.overview());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("days", daysAndBars.get("days"));
        result.put("bars", daysAndBars.get("bars"));
        result.put("assets", assets);
        return result;
    }

    // private helpers

    private String computeAverageResponseTime() {
        List<WorkOrder> completedOrders = workOrderMapper.selectList(
                new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getStatus, "\u5df2\u5b8c\u6210")
                        .eq(WorkOrder::getDeleted, 0)
                        .isNotNull(WorkOrder::getFinishTime));
        if (completedOrders.isEmpty()) {
            return "--";
        }
        long totalSeconds = 0;
        int counted = 0;
        for (WorkOrder wo : completedOrders) {
            if (wo.getCreatedAt() != null && wo.getFinishTime() != null) {
                totalSeconds += Duration.between(wo.getCreatedAt(), wo.getFinishTime()).getSeconds();
                counted++;
            }
        }
        if (counted == 0) {
            return "--";
        }
        long avgSeconds = totalSeconds / counted;
        if (avgSeconds < 60) {
            return avgSeconds + "s";
        } else if (avgSeconds < 3600) {
            return (avgSeconds / 60) + "m";
        } else {
            return String.format("%.1fh", avgSeconds / 3600.0);
        }
    }

    private Map<String, Object> buildDaysAndBars() {
        LocalDate today = LocalDate.now();
        List<String> days = new ArrayList<>();
        List<Integer> bars = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            days.add(date.format(DATE_FORMATTER));
            LocalDateTime dayStart = LocalDateTime.of(date, LocalTime.MIN);
            LocalDateTime dayEnd = LocalDateTime.of(date, LocalTime.MAX);
            Long count = workOrderMapper.selectCount(
                    new LambdaQueryWrapper<WorkOrder>()
                            .ge(WorkOrder::getCreatedAt, dayStart)
                            .le(WorkOrder::getCreatedAt, dayEnd)
                            .eq(WorkOrder::getDeleted, 0));
            bars.add(count.intValue());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("days", days);
        result.put("bars", bars);
        return result;
    }

    private List<Map<String, Object>> buildAssets(Map<String, Object> healthOverview) {
        List<Device> topDevices = deviceMapper.selectList(
                new LambdaQueryWrapper<Device>()
                        .eq(Device::getDeleted, 0)
                        .orderByAsc(Device::getId)
                        .last("LIMIT 3"));
        Map<Long, Map<String, Object>> healthByDevice = new LinkedHashMap<>();
        Object healthRows = healthOverview == null ? null : healthOverview.get("devices");
        if (healthRows instanceof List<?> rows) {
            for (Object row : rows) {
                if (!(row instanceof Map<?, ?> value)) continue;
                Object deviceId = value.get("deviceId");
                if (deviceId instanceof Number number) {
                    Map<String, Object> health = new LinkedHashMap<>();
                    value.forEach((key, item) -> health.put(String.valueOf(key), item));
                    healthByDevice.put(number.longValue(), health);
                }
            }
        }
        return topDevices.stream()
                .map(d -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    Map<String, Object> health = healthByDevice.get(d.getId());
                    m.put("name", d.getDeviceName());
                    m.put("site", d.getCategory() != null ? d.getCategory() : "\u672a\u5206\u914d");
                    m.put("health", health == null ? null : health.get("score"));
                    m.put("healthStatus", health == null ? "NO_DATA" : health.get("status"));
                    m.put("dataMode", health == null ? "NO_MEASUREMENT" : health.get("dataMode"));
                    return m;
                })
                .toList();
    }

    private List<Map<String, Object>> buildRisks() {
        List<Map<String, Object>> risks = new ArrayList<>();
        List<WorkOrder> riskOrders = workOrderMapper.selectList(
                new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getDeleted, 0)
                        .eq(WorkOrder::getPriority, "\u9ad8")
                        .orderByDesc(WorkOrder::getCreatedAt)
                        .last("LIMIT 2"));
        for (WorkOrder wo : riskOrders) {
            risks.add(Map.of(
                    "level", "high",
                    "levelText", "\u9ad8",
                    "title", wo.getTitle() != null ? wo.getTitle() : "\u672a\u77e5\u98ce\u9669",
                    "desc", wo.getProblemDesc() != null ? wo.getProblemDesc() : ""));
        }
        if (risks.isEmpty()) {
            List<TaskAlert> alerts = taskAlertMapper.selectList(
                    new LambdaQueryWrapper<TaskAlert>()
                            .eq(TaskAlert::getDeleted, 0)
                            .eq(TaskAlert::getStatus, "OPEN")
                            .orderByDesc(TaskAlert::getCreatedAt)
                            .last("LIMIT 2"));
            for (TaskAlert alert : alerts) {
                risks.add(Map.of(
                        "level", "high",
                        "levelText", "\u9ad8",
                        "title", alert.getAlertType() != null ? alert.getAlertType() : "\u7cfb\u7edf\u544a\u8b66",
                        "desc", alert.getMessage() != null ? alert.getMessage() : ""));
            }
        }
        return risks;
    }
}
