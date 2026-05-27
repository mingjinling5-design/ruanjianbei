package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.GuideStep;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.service.model.LanguageModelService;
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
    private final PromptTemplateService promptTemplateService;
    private final LanguageModelService languageModelService;

    public WorkOrderService(
            WorkOrderMapper workOrderMapper,
            DeviceMapper deviceMapper,
            ObjectMapper objectMapper,
            PromptTemplateService promptTemplateService,
            LanguageModelService languageModelService
    ) {
        this.workOrderMapper = workOrderMapper;
        this.deviceMapper = deviceMapper;
        this.objectMapper = objectMapper;
        this.promptTemplateService = promptTemplateService;
        this.languageModelService = languageModelService;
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
        workOrderMapper.insert(workOrder);
        return toDetailMap(workOrder);
    }

    public Map<String, Object> summary(Map<String, Object> body) {
        Map<String, Object> request = normalizeBody(body);
        String deviceName = text(request, "deviceName", "未知设备");
        String deviceModel = text(request, "deviceModel", "未知型号");
        String faultPhenomenon = text(request, "faultPhenomenon", "待补充");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deviceName", deviceName);
        result.put("deviceModel", deviceModel);
        result.put("faultPhenomenon", faultPhenomenon);
        result.put("knowledgeSources", request.getOrDefault("knowledgeSources", List.of()));
        result.put("completedSteps", request.getOrDefault("completedSteps", List.of()));

        String prompt = promptTemplateService.renderOrDefault("workorder_summary",
                Map.of("device_name", deviceName, "device_model", deviceModel, "fault_phenomenon", faultPhenomenon),
                "你是一名工业设备检修专家。请根据以下工单信息，生成维修总结，以JSON格式返回。\n"
                        + "包含字段：aiJudgement、finalResult、riskReminder、maintenanceAdvice。\n"
                        + "只返回JSON对象，不要其他文字。\n"
                        + "设备名称：" + deviceName + "\n"
                        + "设备型号：" + deviceModel + "\n"
                        + "故障现象：" + faultPhenomenon);
        try {
            String llmResult = languageModelService.chat(null, prompt);
            Map<String, String> parsed = parseSummaryFromLlm(llmResult);
            result.put("aiJudgement", parsed.getOrDefault("aiJudgement", "AI判断待生成"));
            result.put("finalResult", parsed.getOrDefault("finalResult", "已按标准流程完成排查，等待现场复核确认。"));
            result.put("riskReminder", parsed.getOrDefault("riskReminder", "高温与带电环境存在风险，必须确认停机断电和挂牌上锁。"));
            result.put("maintenanceAdvice", parsed.getOrDefault("maintenanceAdvice", "建议后续巡检重点关注风扇、滤网、轴承润滑与温度传感器。"));
        } catch (Exception exception) {
            result.put("aiJudgement", "AI 生成失败，请人工填写");
            result.put("finalResult", "已按标准流程完成排查，等待现场复核确认。");
            result.put("riskReminder", "高温与带电环境存在风险，必须确认停机断电和挂牌上锁。");
            result.put("maintenanceAdvice", "建议后续巡检重点关注风扇、滤网、轴承润滑与温度传感器。");
        }

        result.put("handler", text(request, "handler", "当前用户"));
        result.put("contactPhone", text(request, "contactPhone", ""));
        result.put("submitTime", LocalDateTime.now().format(DATE_TIME_FORMATTER));
        result.put("status", "待确认");
        return result;
    }

    @Transactional
    public Map<String, Object> smartSubmit(Map<String, Object> body, boolean ignored) {
        return smartSubmit(body);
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
        workOrder.setAiFaultCause(text(request, "aiFaultCause", text(request, "aiJudgement", promptTemplateService.renderOrDefault("workorder_default_ai_judgement", null, "AI 初步判断需结合设备手册与现场继续分析。"))));
        workOrder.setManualFaultCause(text(request, "manualFaultCause", text(request, "finalResult", "待人工填写。")));
        workOrder.setDiagnosisSource(text(request, "diagnosisSource", "人工诊断"));
        workOrder.setReplaceMaterials(text(request, "replaceMaterials", text(request, "maintenanceAdvice", "待确认更换零件或耗材。")));
        workOrder.setResultImagesJson(toListString(request.get("resultImages")));
        workOrder.setKnowledgeSourcesJson(toListString(request.get("knowledgeSources")));
        workOrder.setAiStepsJson(toGuideStepList(request.get("aiSteps"), request.get("completedSteps")));
        workOrder.setFinalResult(text(request, "finalResult", null));
        workOrder.setRiskReminder(text(request, "riskReminder", null));
        workOrder.setMaintenanceAdvice(text(request, "maintenanceAdvice", null));
        workOrder.setMetadataJson(toMapStringObject(request.get("metadata")));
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
        result.put("resultImages", workOrder.getResultImagesJson() == null ? List.of() : workOrder.getResultImagesJson());
        result.put("knowledgeSources", workOrder.getKnowledgeSourcesJson() == null ? List.of() : workOrder.getKnowledgeSourcesJson());
        result.put("aiSteps", workOrder.getAiStepsJson() == null ? List.of() : workOrder.getAiStepsJson());
        result.put("finalResult", emptyIfNull(workOrder.getFinalResult()));
        result.put("riskReminder", emptyIfNull(workOrder.getRiskReminder()));
        result.put("maintenanceAdvice", emptyIfNull(workOrder.getMaintenanceAdvice()));
        result.put("metadata", workOrder.getMetadataJson() == null ? Map.of() : workOrder.getMetadataJson());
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

    @SuppressWarnings("unchecked")
    private List<String> toListString(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    @SuppressWarnings("unchecked")
    private List<GuideStep> toGuideStepList(Object primary, Object fallback) {
        Object value = primary instanceof List<?> p && !p.isEmpty() ? primary : fallback;
        if (value instanceof List<?> list) {
            try {
                return list.stream()
                        .map(item -> objectMapper.convertValue(item, GuideStep.class))
                        .toList();
            } catch (Exception e) {
                throw new BusinessException("aiSteps JSON 字段结构异常: " + e.getMessage());
            }
        }
        return List.of();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMapStringObject(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((k, v) -> result.put(String.valueOf(k), v));
            return result;
        }
        return Map.of();
    }

    private Map<String, Object> normalizeBody(Map<String, Object> body) {
        return body == null ? Map.of() : body;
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

    private Map<String, String> parseSummaryFromLlm(String llmResult) {
        Map<String, String> result = new LinkedHashMap<>();
        if (llmResult == null || llmResult.isBlank()) {
            return result;
        }
        try {
            String json = extractJsonObject(llmResult);
            Map<?, ?> parsed = objectMapper.readValue(json, Map.class);
            for (Map.Entry<?, ?> entry : parsed.entrySet()) {
                result.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    private String extractJsonObject(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }
}
