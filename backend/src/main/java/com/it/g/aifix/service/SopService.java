package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.SopRecordStatus;
import com.it.g.aifix.dto.SubmitSopRecordRequest;
import com.it.g.aifix.entity.SopRecord;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.mapper.SopRecordMapper;
import com.it.g.aifix.mapper.SopTemplateMapper;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.model.LanguageModelService;
import com.it.g.aifix.service.PromptTemplateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SopService {

    private static final DateTimeFormatter RECORD_NO_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final SopTemplateMapper sopTemplateMapper;
    private final SopRecordMapper sopRecordMapper;
    private final ObjectMapper objectMapper;
    private final LanguageModelService languageModelService;
    private final PromptTemplateService promptTemplateService;

    public SopService(
            SopTemplateMapper sopTemplateMapper,
            SopRecordMapper sopRecordMapper,
            ObjectMapper objectMapper,
            LanguageModelService languageModelService,
            PromptTemplateService promptTemplateService
    ) {
        this.sopTemplateMapper = sopTemplateMapper;
        this.sopRecordMapper = sopRecordMapper;
        this.objectMapper = objectMapper;
        this.languageModelService = languageModelService;
        this.promptTemplateService = promptTemplateService;
    }

    public SopTemplate getTemplate(String deviceModel, String inspectionLevel) {
        if (deviceModel == null || deviceModel.isBlank()) {
            throw new BusinessException("设备型号不能为空");
        }
        if (inspectionLevel == null || inspectionLevel.isBlank()) {
            throw new BusinessException("检修等级不能为空");
        }
        return sopTemplateMapper.selectList(new LambdaQueryWrapper<SopTemplate>()
                        .eq(SopTemplate::getDeleted, 0)
                        .eq(SopTemplate::getTemplateStatus, 1)
                        .eq(SopTemplate::getDeviceModel, deviceModel.strip())
                        .eq(SopTemplate::getInspectionLevel, inspectionLevel.strip())
                        .orderByDesc(SopTemplate::getId))
                .stream()
                .findFirst()
                .orElseThrow(() -> new BusinessException("未找到匹配的SOP模板"));
    }

    @Transactional
    public SopRecord submitRecord(SubmitSopRecordRequest request) {
        SopTemplate template = sopTemplateMapper.selectById(request.templateId());
        if (template == null || Integer.valueOf(1).equals(template.getDeleted())) {
            throw new BusinessException("SOP模板不存在");
        }
        if (!Integer.valueOf(1).equals(template.getTemplateStatus())) {
            throw new BusinessException("SOP模板已停用，不能提交执行记录");
        }

        SopRecord record = new SopRecord();
        record.setRecordNo(generateRecordNo());
        record.setTemplateId(template.getId());
        record.setOperatorId(UserContextHolder.get().userId());
        record.setDeviceId(request.deviceId() == null ? template.getDeviceId() : request.deviceId());
        record.setDeviceModel(template.getDeviceModel());
        record.setInspectionLevel(template.getInspectionLevel());
        record.setWorkOrderNo(blankToNull(request.workOrderNo()));
        record.setStartedAt(request.startedAt());
        record.setCompletedAt(request.completedAt() == null ? LocalDateTime.now() : request.completedAt());
        record.setRecordStatus(normalizeRecordStatus(request.recordStatus()));
        record.setResultJson(writeJson(request));
        record.setAbnormalDesc(blankToNull(request.abnormalDesc()));
        record.setDeleted(0);
        sopRecordMapper.insert(record);
        return record;
    }

    public List<Map<String, String>> repairSteps() {
        List<SopTemplate> templates = sopTemplateMapper.selectList(new LambdaQueryWrapper<SopTemplate>()
                .eq(SopTemplate::getDeleted, 0)
                .eq(SopTemplate::getTemplateStatus, 1)
                .orderByAsc(SopTemplate::getId));
        List<Map<String, String>> steps = new ArrayList<>();
        for (SopTemplate template : templates) {
            List<Map<String, Object>> contentSteps = parseContentJson(template.getContentJson());
            if (contentSteps.isEmpty()) {
                Map<String, String> step = new LinkedHashMap<>();
                step.put("title", template.getTitle() == null ? "" : template.getTitle());
                step.put("risk", template.getInspectionLevel() == null ? "中" : template.getInspectionLevel());
                step.put("content", "SOP模板: " + template.getTemplateCode());
                step.put("tip", "");
                steps.add(step);
            } else {
                for (Map<String, Object> contentStep : contentSteps) {
                    Map<String, String> step = new LinkedHashMap<>();
                    step.put("title", String.valueOf(contentStep.getOrDefault("title", template.getTitle())));
                    step.put("risk", String.valueOf(contentStep.getOrDefault("risk", template.getInspectionLevel() == null ? "中" : template.getInspectionLevel())));
                    step.put("content", String.valueOf(contentStep.getOrDefault("content", "")));
                    step.put("tip", String.valueOf(contentStep.getOrDefault("tip", "")));
                    steps.add(step);
                }
            }
        }
        return steps;
    }

    public List<Map<String, Object>> generateGuide(Map<String, Object> body) {
        Map<String, Object> request = body == null ? Map.of() : body;
        String basis = String.valueOf(request.getOrDefault("basis", "设备故障"));
        String deviceModel = String.valueOf(request.getOrDefault("deviceModel", ""));
        String prompt = promptTemplateService.renderOrDefault("guide_generation",
                Map.of("basis", basis, "device_model", deviceModel),
                "你是一名工业设备检修专家。请根据以下故障信息，生成标准化维修指南步骤，以JSON数组格式返回。\n"
                        + "每一步包含 title、risk、content、tip。\n"
                        + "只返回JSON数组，不要其他文字。\n"
                        + "故障描述：" + basis + "\n"
                        + "设备型号：" + deviceModel);
        try {
            String llmResult = languageModelService.chat(null, prompt);
            List<Map<String, Object>> parsed = parseGuideSteps(llmResult);
            if (!parsed.isEmpty()) {
                return parsed;
            }
        } catch (Exception ignored) {
        }
        return fallbackGuide(basis);
    }

    private String writeJson(SubmitSopRecordRequest request) {
        try {
            return objectMapper.writeValueAsString(request.result());
        } catch (JsonProcessingException exception) {
            throw new BusinessException("SOP执行结果不是合法JSON");
        }
    }

    private Integer normalizeRecordStatus(Integer recordStatus) {
        int status = recordStatus == null ? SopRecordStatus.COMPLETED : recordStatus;
        if (status != SopRecordStatus.DRAFT && status != SopRecordStatus.COMPLETED && status != SopRecordStatus.ABNORMAL) {
            throw new BusinessException("SOP执行记录状态不合法");
        }
        return status;
    }

    private String generateRecordNo() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "SOP" + LocalDateTime.now().format(RECORD_NO_TIME_FORMAT) + suffix;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private List<Map<String, Object>> parseContentJson(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(contentJson, objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<Map<String, Object>> parseGuideSteps(String llmResult) {
        if (llmResult == null || llmResult.isBlank()) {
            return List.of();
        }
        try {
            String json = extractJsonArray(llmResult);
            List<Map<String, Object>> rawSteps = objectMapper.readValue(json, objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
            List<Map<String, Object>> steps = new ArrayList<>();
            for (int i = 0; i < rawSteps.size(); i++) {
                Map<String, Object> raw = rawSteps.get(i);
                Map<String, Object> step = new LinkedHashMap<>();
                step.put("id", "guide-" + (i + 1));
                step.put("index", i + 1);
                step.put("title", String.valueOf(raw.getOrDefault("title", "步骤" + (i + 1))));
                step.put("risk", String.valueOf(raw.getOrDefault("risk", "中")));
                step.put("content", String.valueOf(raw.getOrDefault("content", "")));
                step.put("tip", String.valueOf(raw.getOrDefault("tip", "")));
                step.put("status", i == 0 ? "current" : "locked");
                steps.add(step);
            }
            return steps;
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<Map<String, Object>> fallbackGuide(String basis) {
        List<Map<String, Object>> fallback = new ArrayList<>();
        fallback.add(guideStep("guide-1", 1, "停机断电", "高", "先执行停机断电并挂牌上锁。依据：" + basis, "禁止带电操作", "current"));
        fallback.add(guideStep("guide-2", 2, "故障复核", "中", "复核报警记录与设备运行参数。", "保留原始日志", "locked"));
        fallback.add(guideStep("guide-3", 3, "关键部件检查", "中", "检查风扇、滤网、轴承和温度传感器。", "先外观后测量", "locked"));
        fallback.add(guideStep("guide-4", 4, "试运行归档", "低", "复位后试运行并记录结果。", "连续观察不少于10分钟", "locked"));
        return fallback;
    }

    private Map<String, Object> guideStep(String id, int index, String title, String risk, String content, String tip, String status) {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("id", id);
        step.put("index", index);
        step.put("title", title);
        step.put("risk", risk);
        step.put("content", content);
        step.put("tip", tip);
        step.put("status", status);
        return step;
    }

    private String extractJsonArray(String text) {
        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }
}
