package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.entity.ChatMessage;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.TaskAlert;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.ChatMessageMapper;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(DashboardService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MM-dd");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final WorkOrderMapper workOrderMapper;
    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final DeviceMapper deviceMapper;
    private final TaskAlertMapper taskAlertMapper;
    private final ChatMessageMapper chatMessageMapper;

    public DashboardService(
            WorkOrderMapper workOrderMapper,
            KnowledgeDocumentMapper knowledgeDocumentMapper,
            DeviceMapper deviceMapper,
            TaskAlertMapper taskAlertMapper,
            ChatMessageMapper chatMessageMapper
    ) {
        this.workOrderMapper = workOrderMapper;
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.deviceMapper = deviceMapper;
        this.taskAlertMapper = taskAlertMapper;
        this.chatMessageMapper = chatMessageMapper;
    }

    public Map<String, Object> dashboard() {
        long pendingWorkOrders = workOrderMapper.selectCount(
                new LambdaQueryWrapper<WorkOrder>()
                        .ne(WorkOrder::getStatus, "已完成")
                        .eq(WorkOrder::getDeleted, 0));
        long totalDocuments = knowledgeDocumentMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeDocument>()
                        .eq(KnowledgeDocument::getDeleted, 0));
        long highRiskDevices = deviceMapper.selectCount(
                new LambdaQueryWrapper<Device>()
                        .eq(Device::getStatus, 1)
                        .eq(Device::getDeleted, 0));

        List<Map<String, String>> stats = List.of(
                Map.of("label", "待处理工单", "value", String.valueOf(pendingWorkOrders), "trend", ""),
                Map.of("label", "知识文档", "value", String.valueOf(totalDocuments), "trend", ""),
                Map.of("label", "平均响应", "value", calculateAvgResponseTime(), "trend", ""),
                Map.of("label", "高风险设备", "value", String.valueOf(highRiskDevices), "trend", ""));

        List<Map<String, Object>> todos = knowledgeDocumentMapper.selectList(
                new LambdaQueryWrapper<KnowledgeDocument>()
                        .eq(KnowledgeDocument::getDeleted, 0)
                        .eq(KnowledgeDocument::getReviewStatus, "PENDING")
                        .orderByAsc(KnowledgeDocument::getCreatedAt))
                .stream()
                .map(document -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", document.getId());
                    item.put("title", document.getTitle());
                    item.put("type", "文档");
                    item.put("submitter", "");
                    item.put("time", document.getCreatedAt() == null ? "" : document.getCreatedAt().format(DATE_TIME_FORMATTER));
                    item.put("status", "待审核");
                    return item;
                })
                .toList();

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

        List<Device> topDevices = deviceMapper.selectList(
                new LambdaQueryWrapper<Device>()
                        .eq(Device::getDeleted, 0)
                        .orderByAsc(Device::getId)
                        .last("LIMIT 3"));
        List<Map<String, Object>> assets = topDevices.stream()
                .map(device -> {
                    Map<String, Object> asset = new LinkedHashMap<>();
                    asset.put("name", device.getDeviceName());
                    asset.put("site", device.getCategory() != null ? device.getCategory() : "未分配");
                    asset.put("health", calculateDeviceHealth(device));
                    return asset;
                })
                .toList();

        List<Map<String, Object>> risks = new ArrayList<>();
        List<WorkOrder> riskOrders = workOrderMapper.selectList(
                new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getDeleted, 0)
                        .eq(WorkOrder::getPriority, "高")
                        .orderByDesc(WorkOrder::getCreatedAt)
                        .last("LIMIT 2"));
        for (WorkOrder workOrder : riskOrders) {
            risks.add(Map.of(
                    "level", "high",
                    "levelText", "高",
                    "title", workOrder.getTitle() != null ? workOrder.getTitle() : "未知风险",
                    "desc", workOrder.getProblemDesc() != null ? workOrder.getProblemDesc() : ""));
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
                        "levelText", "高",
                        "title", alert.getAlertType() != null ? alert.getAlertType() : "系统告警",
                        "desc", alert.getMessage() != null ? alert.getMessage() : ""));
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("todos", todos);
        result.put("days", days);
        result.put("bars", bars);
        result.put("assets", assets);
        result.put("risks", risks);
        return result;
    }

    private String calculateAvgResponseTime() {
        try {
            LocalDateTime since = LocalDateTime.now().minusDays(7);
            List<ChatMessage> messages = chatMessageMapper.selectList(
                    new LambdaQueryWrapper<ChatMessage>()
                            .eq(ChatMessage::getDeleted, 0)
                            .in(ChatMessage::getRole, "user", "assistant")
                            .ge(ChatMessage::getCreatedAt, since)
                            .orderByAsc(ChatMessage::getCreatedAt));
            if (messages.size() < 2) {
                return "—";
            }

            Map<String, List<ChatMessage>> byConversation = new java.util.HashMap<>();
            for (ChatMessage message : messages) {
                String conversationId = message.getConversationId() != null ? message.getConversationId() : "";
                byConversation.computeIfAbsent(conversationId, key -> new ArrayList<>()).add(message);
            }

            long totalMs = 0;
            int pairCount = 0;
            for (List<ChatMessage> conversationMessages : byConversation.values()) {
                ChatMessage lastUser = null;
                for (ChatMessage message : conversationMessages) {
                    if ("user".equalsIgnoreCase(message.getRole())) {
                        lastUser = message;
                    } else if ("assistant".equalsIgnoreCase(message.getRole()) && lastUser != null) {
                        long diffMs = Duration.between(lastUser.getCreatedAt(), message.getCreatedAt()).toMillis();
                        if (diffMs > 0 && diffMs < 300_000) {
                            totalMs += diffMs;
                            pairCount++;
                        }
                        lastUser = null;
                    }
                }
            }

            if (pairCount == 0) {
                return "—";
            }
            double avgSeconds = totalMs / (double) pairCount / 1000.0;
            if (avgSeconds < 1.0) {
                return String.format("%.0fms", avgSeconds * 1000);
            }
            if (avgSeconds < 60.0) {
                return String.format("%.1fs", avgSeconds);
            }
            long minutes = (long) (avgSeconds / 60);
            long seconds = (long) (avgSeconds % 60);
            return minutes + "m" + seconds + "s";
        } catch (Exception e) {
            log.warn("计算平均响应时间失败: {}", e.getMessage());
            return "—";
        }
    }

    private int calculateDeviceHealth(Device device) {
        int base;
        if (device.getStatus() == null || device.getStatus() == 0) {
            base = 100;
        } else if (device.getStatus() == 1) {
            base = 60;
        } else {
            base = 80;
        }
        try {
            Long alertCount = taskAlertMapper.selectCount(
                    new LambdaQueryWrapper<TaskAlert>()
                            .eq(TaskAlert::getDeleted, 0)
                            .eq(TaskAlert::getStatus, "OPEN"));
            if (alertCount != null && alertCount > 0) {
                base = Math.max(0, base - 15);
            }
        } catch (Exception e) {
            log.debug("查询设备告警失败: {}", e.getMessage());
        }
        return base;
    }
}
