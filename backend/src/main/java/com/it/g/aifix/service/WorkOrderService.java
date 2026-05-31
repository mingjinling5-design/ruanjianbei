package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class WorkOrderService {

    private static final DateTimeFormatter WORK_ORDER_NO_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final WorkOrderMapper workOrderMapper;
    private final DeviceMapper deviceMapper;
    private final ObjectMapper objectMapper;

    public WorkOrderService(WorkOrderMapper workOrderMapper, DeviceMapper deviceMapper, ObjectMapper objectMapper) {
        this.workOrderMapper = workOrderMapper;
        this.deviceMapper = deviceMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        WorkOrder workOrder = new WorkOrder();
        fillCommonFields(workOrder, request, false);
        workOrder.setWorkOrderNo(generateWorkOrderNo());
        workOrder.setTitle(text(request, "title", workOrder.getDeviceName() + " 故障工单"));
        workOrder.setStatus(text(request, "status", "处理中"));
        workOrder.setSource(text(request, "source", "人工创建"));
        workOrder.setRecord(text(request, "record", "新建工单，等待处理。"));
        workOrder.setDeleted(0);
        workOrder.setStatus(normalizeStatus(workOrder.getStatus(), "待处理"));
        workOrderMapper.insert(workOrder);
        return toDetailMap(workOrder);
    }

    public List<Map<String, Object>> list(String status, String keyword) {
        LambdaQueryWrapper<WorkOrder> wrapper = new LambdaQueryWrapper<WorkOrder>()
                .eq(WorkOrder::getDeleted, 0)
                .orderByDesc(WorkOrder::getSubmitTime)
                .orderByDesc(WorkOrder::getId);
        if (status != null && !status.isBlank() && !"全部".equals(status) && !"all".equalsIgnoreCase(status)) {
            wrapper.eq(WorkOrder::getStatus, status.strip());
        }
        if (keyword != null && !keyword.isBlank()) {
            String normalizedKeyword = keyword.strip();
            wrapper.and(condition -> condition
                    .like(WorkOrder::getWorkOrderNo, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getTitle, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getDeviceName, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getDeviceModel, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getProblemDesc, normalizedKeyword));
        }
        return workOrderMapper.selectList(wrapper).stream()
                .map(this::toListMap)
                .toList();
    }

    public List<Map<String, Object>> listByUser(String userDisplayName, String status, String keyword) {
        LambdaQueryWrapper<WorkOrder> wrapper = new LambdaQueryWrapper<WorkOrder>()
                .eq(WorkOrder::getDeleted, 0)
                .eq(WorkOrder::getContact, userDisplayName)
                .orderByDesc(WorkOrder::getSubmitTime)
                .orderByDesc(WorkOrder::getId);
        if (status != null && !status.isBlank() && !"全部".equals(status) && !"all".equalsIgnoreCase(status)) {
            wrapper.eq(WorkOrder::getStatus, status.strip());
        }
        if (keyword != null && !keyword.isBlank()) {
            String normalizedKeyword = keyword.strip();
            wrapper.and(condition -> condition
                    .like(WorkOrder::getWorkOrderNo, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getTitle, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getDeviceName, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getDeviceModel, normalizedKeyword)
                    .or()
                    .like(WorkOrder::getProblemDesc, normalizedKeyword));
        }
        return workOrderMapper.selectList(wrapper).stream()
                .map(this::toListMap)
                .toList();
    }

    public Map<String, Object> detail(String idOrNo) {
        WorkOrder workOrder = findByIdOrNo(idOrNo);
        return toDetailMap(workOrder);
    }

    @Transactional
    public Map<String, Object> update(String idOrNo, Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        WorkOrder workOrder = findByIdOrNo(idOrNo);
        if (request.containsKey("title")) workOrder.setTitle(text(request, "title", workOrder.getTitle()));
        if (request.containsKey("status")) workOrder.setStatus(normalizeStatus(text(request, "status", workOrder.getStatus()), workOrder.getStatus()));
        if (request.containsKey("priority")) workOrder.setPriority(text(request, "priority", workOrder.getPriority()));
        if (request.containsKey("problemDesc")) workOrder.setProblemDesc(text(request, "problemDesc", workOrder.getProblemDesc()));
        if (request.containsKey("description")) workOrder.setProblemDesc(text(request, "description", workOrder.getProblemDesc()));
        if (request.containsKey("contact")) workOrder.setContact(text(request, "contact", workOrder.getContact()));
        if (request.containsKey("team")) workOrder.setContact(text(request, "team", workOrder.getContact()));
        if (request.containsKey("record")) workOrder.setRecord(text(request, "record", workOrder.getRecord()));
        if (request.containsKey("finalResult")) workOrder.setFinalResult(text(request, "finalResult", workOrder.getFinalResult()));
        if (request.containsKey("riskReminder")) workOrder.setRiskReminder(text(request, "riskReminder", workOrder.getRiskReminder()));
        if (request.containsKey("maintenanceAdvice")) workOrder.setMaintenanceAdvice(text(request, "maintenanceAdvice", workOrder.getMaintenanceAdvice()));
        workOrderMapper.updateById(workOrder);
        return toDetailMap(workOrder);
    }

    @Transactional
    public Map<String, Object> close(String idOrNo, Map<String, Object> body) {
        Map<String, Object> request = new LinkedHashMap<>(normalizeBody(body));
        request.put("status", "已关闭");
        WorkOrder workOrder = findByIdOrNo(idOrNo);
        request.put("status", "已关闭");
        workOrder.setFinishTime(LocalDateTime.now());
        workOrderMapper.updateById(workOrder);
        return update(idOrNo, request);
    }

    @Transactional
    public Map<String, Object> smartSubmit(Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        WorkOrder workOrder = new WorkOrder();
        fillCommonFields(workOrder, request, true);
        workOrder.setWorkOrderNo(generateWorkOrderNo());
        workOrder.setTitle(text(request, "title", text(request, "deviceModel", workOrder.getDeviceName()) + " 智能处理工单"));
        workOrder.setStatus(text(request, "status", "待确认"));
        workOrder.setPriority(text(request, "priority", "中"));
        workOrder.setSource(text(request, "source", "AI 生成"));
        workOrder.setRecord(text(request, "record", text(request, "finalResult", "已生成智能工单")));
        workOrder.setDiagnosisSource(text(request, "diagnosisSource", "大模型知识库查询"));
        workOrder.setDeleted(0);
        workOrder.setStatus(normalizeStatus(workOrder.getStatus(), "待确认"));
        workOrderMapper.insert(workOrder);
        return toDetailMap(workOrder);
    }

    private void fillCommonFields(WorkOrder workOrder, Map<String, Object> request, boolean smartSubmit) {
        Device device = resolveDevice(request);
        workOrder.setDeviceId(device == null ? parseLong(request.get("deviceId")) : device.getId());
        workOrder.setDeviceName(text(request, "deviceName", device == null ? "未知设备" : device.getDeviceName()));
        workOrder.setDeviceModel(text(request, "deviceModel", device == null ? null : device.getDeviceModel()));
        workOrder.setProblemDesc(text(request, smartSubmit ? "faultPhenomenon" : "problemDesc", "待补充问题描述"));
        workOrder.setPriority(text(request, "priority", "中"));
        workOrder.setContact(text(request, "contact", text(request, "handler", "当前用户")));
        workOrder.setContactPhone(text(request, "contactPhone", ""));
        workOrder.setContactEmail(text(request, "contactEmail", ""));
        workOrder.setFaultPath(text(request, "faultPath", workOrder.getDeviceModel()));
        workOrder.setFaultPhenomenon(text(request, "faultPhenomenon", workOrder.getProblemDesc()));
        workOrder.setAiFaultCause(text(request, "aiFaultCause", text(request, "aiJudgement", "AI 初步判断需结合设备手册与现场继续分析。")));
        workOrder.setManualFaultCause(text(request, "manualFaultCause", text(request, "finalResult", "待人工填写。")));
        workOrder.setDiagnosisSource(text(request, "diagnosisSource", "人工诊断"));
        workOrder.setReplaceMaterials(text(request, "replaceMaterials", text(request, "maintenanceAdvice", "待确认更换零件或耗材。")));
        workOrder.setResultImagesJson(writeJson(valueOrDefault(request, "resultImages", List.of())));
        workOrder.setKnowledgeSourcesJson(writeJson(valueOrDefault(request, "knowledgeSources", List.of())));
        workOrder.setAiStepsJson(writeJson(valueOrDefault(request, "aiSteps", valueOrDefault(request, "completedSteps", List.of()))));
        workOrder.setFinalResult(text(request, "finalResult", null));
        workOrder.setRiskReminder(text(request, "riskReminder", null));
        workOrder.setMaintenanceAdvice(text(request, "maintenanceAdvice", null));
        workOrder.setMetadataJson(writeJson(valueOrDefault(request, "metadata", Map.of())));
        workOrder.setSubmitTime(parseDateTime(request.get("submitTime"), LocalDateTime.now()));
        workOrder.setFinishTime(parseDateTime(request.get("finishTime"), null));
    }

    private Device resolveDevice(Map<String, Object> request) {
        Long deviceId = parseLong(request.get("deviceId"));
        if (deviceId == null) {
            return null;
        }
        Device device = deviceMapper.selectById(deviceId);
        if (device == null || Integer.valueOf(1).equals(device.getDeleted())) {
            throw new BusinessException("设备不存在，无法创建工单");
        }
        return device;
    }

    private WorkOrder findByIdOrNo(String idOrNo) {
        if (idOrNo == null || idOrNo.isBlank()) {
            throw new BusinessException("工单ID不能为空");
        }
        WorkOrder workOrder = null;
        Long id = parseLong(idOrNo);
        if (id != null) {
            workOrder = workOrderMapper.selectById(id);
        }
        if (workOrder == null) {
            workOrder = workOrderMapper.selectOne(new LambdaQueryWrapper<WorkOrder>()
                    .eq(WorkOrder::getDeleted, 0)
                    .eq(WorkOrder::getWorkOrderNo, idOrNo.strip())
                    .last("LIMIT 1"));
        }
        if (workOrder == null || Integer.valueOf(1).equals(workOrder.getDeleted())) {
            throw new BusinessException("工单不存在");
        }
        return workOrder;
    }

    private Map<String, Object> toListMap(WorkOrder workOrder) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(workOrder.getId()));
        result.put("code", workOrder.getWorkOrderNo());
        result.put("title", workOrder.getTitle());
        result.put("deviceName", workOrder.getDeviceName());
        result.put("deviceModel", emptyIfNull(workOrder.getDeviceModel()));
        result.put("problemDesc", workOrder.getProblemDesc());
        result.put("submitTime", formatDateTime(workOrder.getSubmitTime()));
        result.put("status", workOrder.getStatus());
        result.put("priority", workOrder.getPriority());
        result.put("source", workOrder.getSource());
        result.put("contact", emptyIfNull(workOrder.getContact()));
        result.put("record", emptyIfNull(workOrder.getRecord()));
        result.put("finishTime", formatDateTime(workOrder.getFinishTime()));
        return result;
    }

    private Map<String, Object> toDetailMap(WorkOrder workOrder) {
        Map<String, Object> result = new LinkedHashMap<>(toListMap(workOrder));
        result.put("contact", emptyIfNull(workOrder.getContact()));
        result.put("contactPhone", emptyIfNull(workOrder.getContactPhone()));
        result.put("contactEmail", emptyIfNull(workOrder.getContactEmail()));
        result.put("record", emptyIfNull(workOrder.getRecord()));
        result.put("finishTime", formatDateTime(workOrder.getFinishTime()));
        result.put("faultPath", emptyIfNull(workOrder.getFaultPath()));
        result.put("faultPhenomenon", emptyIfNull(workOrder.getFaultPhenomenon()));
        result.put("aiFaultCause", emptyIfNull(workOrder.getAiFaultCause()));
        result.put("manualFaultCause", emptyIfNull(workOrder.getManualFaultCause()));
        result.put("diagnosisSource", emptyIfNull(workOrder.getDiagnosisSource()));
        result.put("replaceMaterials", emptyIfNull(workOrder.getReplaceMaterials()));
        result.put("resultImages", readJson(workOrder.getResultImagesJson(), List.of()));
        result.put("knowledgeSources", readJson(workOrder.getKnowledgeSourcesJson(), List.of()));
        result.put("aiSteps", readJson(workOrder.getAiStepsJson(), List.of()));
        result.put("finalResult", emptyIfNull(workOrder.getFinalResult()));
        result.put("riskReminder", emptyIfNull(workOrder.getRiskReminder()));
        result.put("maintenanceAdvice", emptyIfNull(workOrder.getMaintenanceAdvice()));
        result.put("metadata", readJson(workOrder.getMetadataJson(), Map.of()));
        result.put("timeline", List.of(Map.of(
                "time", workOrder.getSubmitTime() == null ? "刚刚" : workOrder.getSubmitTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                "title", "创建工单",
                "desc", workOrder.getSource() + "，当前状态：" + workOrder.getStatus()
        )));
        return result;
    }

    private String generateWorkOrderNo() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "WO" + LocalDateTime.now().format(WORK_ORDER_NO_TIME_FORMAT) + suffix;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException("工单JSON字段格式错误");
        }
    }

    private Object readJson(String json, Object fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (JsonProcessingException exception) {
            return fallback;
        }
    }

    private Map<String, Object> normalizeBody(Map<String, Object> body) {
        return body == null ? Map.of() : body;
    }

    private String normalizeStatus(String status, String fallback) {
        return List.of("待处理", "处理中", "待确认", "已关闭").contains(status) ? status : fallback;
    }

    private Object valueOrDefault(Map<String, Object> body, String key, Object defaultValue) {
        Object value = body.get(key);
        return value == null ? defaultValue : value;
    }

    private String text(Map<String, Object> body, String key, String defaultValue) {
        Object value = body.get(key);
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? defaultValue : text.strip();
    }

    private Long parseLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            String text = String.valueOf(value);
            return text.isBlank() ? null : Long.valueOf(text);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private LocalDateTime parseDateTime(Object value, LocalDateTime defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value);
        if (text.isBlank()) {
            return defaultValue;
        }
        try {
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(text, DATE_TIME_FORMATTER);
            } catch (DateTimeParseException exception) {
                return defaultValue;
            }
        }
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? "" : value.format(DATE_TIME_FORMATTER);
    }

    private String emptyIfNull(String value) {
        return value == null ? "" : value;
    }
}
