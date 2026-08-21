package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.SopRecordStatus;
import com.it.g.aifix.dto.SubmitSopRecordRequest;
import com.it.g.aifix.entity.SopRecord;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.mapper.SopRecordMapper;
import com.it.g.aifix.mapper.SopTemplateMapper;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.dao.DuplicateKeyException;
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
    /** 模板状态：0=DRAFT 1=APPROVED(已发布) 2=REVIEWING 3=RETIRED（历史数据仅使用 1=已发布）。 */
    private static final int TEMPLATE_STATUS_APPROVED = 1;
    private static final String BASELINE_TEMPLATE_CODE = "SAFETY_BASELINE";
    private static final String BASELINE_DEVICE_MODEL = "通用设备";
    private static final String BASELINE_INSPECTION_LEVEL = "A";

    private final SopTemplateMapper sopTemplateMapper;
    private final SopRecordMapper sopRecordMapper;
    private final ObjectMapper objectMapper;

    public SopService(SopTemplateMapper sopTemplateMapper, SopRecordMapper sopRecordMapper, ObjectMapper objectMapper) {
        this.sopTemplateMapper = sopTemplateMapper;
        this.sopRecordMapper = sopRecordMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * SOP 模板级联查询（最小可用兜底，扩展位已保留）：
     * 1. 设备型号 + 检修等级 的已发布模板
     * 2. 设备型号通用（任意检修等级）
     * 3. 设备族通用模板（deviceFamily，可选参数）
     * 4. 任务类型模板（taskType，可选参数）
     * 5. 通用安全基线（SAFETY_BASELINE 模板，缺失时返回内置基线）
     * 返回统一结构化契约：templateId/deviceFamily/deviceModel/inspectionLevel/taskType/version/status/
     * prerequisites/steps/riskPolicy/lotoPolicy/tools/measurementFields/acceptanceCriteria/sources/sourceLabel。
     */
    @Transactional
    public Map<String, Object> getTemplate(String deviceModel, String inspectionLevel, String deviceFamily, String taskType) {
        if (deviceModel == null || deviceModel.isBlank()) {
            throw new BusinessException("设备型号不能为空");
        }
        if (inspectionLevel == null || inspectionLevel.isBlank()) {
            throw new BusinessException("检修等级不能为空");
        }
        String model = deviceModel.strip();
        String level = inspectionLevel.strip();

        // 1. 设备型号 + 检修等级
        SopTemplate exact = selectFirst(wrapper -> wrapper
                .eq(SopTemplate::getTemplateStatus, TEMPLATE_STATUS_APPROVED)
                .eq(SopTemplate::getDeviceModel, model)
                .eq(SopTemplate::getInspectionLevel, level));
        if (exact != null) {
            return buildTemplateResponse(exact, 1, "template");
        }
        // 2. 设备型号通用
        SopTemplate modelAnyLevel = selectFirst(wrapper -> wrapper
                .eq(SopTemplate::getTemplateStatus, TEMPLATE_STATUS_APPROVED)
                .eq(SopTemplate::getDeviceModel, model));
        if (modelAnyLevel != null) {
            return buildTemplateResponse(modelAnyLevel, 2, "template");
        }
        // 3. 设备族通用模板
        if (deviceFamily != null && !deviceFamily.isBlank()) {
            SopTemplate family = selectFirst(wrapper -> wrapper
                    .eq(SopTemplate::getTemplateStatus, TEMPLATE_STATUS_APPROVED)
                    .eq(SopTemplate::getDeviceFamily, deviceFamily.strip()));
            if (family != null) {
                return buildTemplateResponse(family, 3, "device_family");
            }
        }
        // 4. 任务类型模板
        if (taskType != null && !taskType.isBlank()) {
            SopTemplate byTask = selectFirst(wrapper -> wrapper
                    .eq(SopTemplate::getTemplateStatus, TEMPLATE_STATUS_APPROVED)
                    .eq(SopTemplate::getTaskType, taskType.strip()));
            if (byTask != null) {
                return buildTemplateResponse(byTask, 4, "task_type");
            }
        }
        // 5. 通用安全基线：优先库内 SAFETY_BASELINE 模板，缺失时使用内置基线
        SopTemplate baseline = selectFirst(wrapper -> wrapper
                .eq(SopTemplate::getTemplateStatus, TEMPLATE_STATUS_APPROVED)
                .eq(SopTemplate::getTemplateCode, BASELINE_TEMPLATE_CODE));
        if (baseline != null) {
            return buildTemplateResponse(baseline, 5, "baseline");
        }
        return buildBaselineResponse(ensureBaselineTemplate());
    }

    private interface TemplateWrapperConsumer {
        void accept(LambdaQueryWrapper<SopTemplate> wrapper);
    }

    private SopTemplate selectFirst(TemplateWrapperConsumer consumer) {
        LambdaQueryWrapper<SopTemplate> wrapper = new LambdaQueryWrapper<SopTemplate>()
                .eq(SopTemplate::getDeleted, 0);
        consumer.accept(wrapper);
        wrapper.orderByDesc(SopTemplate::getId);
        return sopTemplateMapper.selectList(wrapper).stream().findFirst().orElse(null);
    }

    private List<Map<String, Object>> baselineSteps() {
        return List.of(
                step("baseline-1", "停机与安全隔离确认", "确认设备已停机并处于安全状态；涉及旋转/带压部位时先泄压降温。",
                        "中", true, List.of("设备已停机", "现场已隔离"), List.of(), List.of()),
                step("baseline-2", "检查作业与测量记录", "按故障描述检查关键部位，记录实测参数；异常时拍照留证。",
                        "中", true, List.of("已佩戴 PPE"), List.of(Map.of("name", "关键参数", "unit", "—", "required", true)), List.of()),
                step("baseline-3", "复测与归档", "恢复现场并复测确认；结果写入处置记录后归档。",
                        "中", true, List.of(), List.of(), List.of("复测结果符合预期"))
        );
    }

    /**
     * 将内置基线也落成真实模板记录。sop_records.template_id 是非空列，
     * 仅返回 templateId=null 会让前端永远无法提交执行记录。
     */
    private SopTemplate ensureBaselineTemplate() {
        SopTemplate existing = selectAnyBaseline();
        if (existing != null) {
            if (!Integer.valueOf(TEMPLATE_STATUS_APPROVED).equals(existing.getTemplateStatus())
                    || !Integer.valueOf(0).equals(existing.getDeleted())) {
                existing.setTemplateStatus(TEMPLATE_STATUS_APPROVED);
                existing.setDeleted(0);
                sopTemplateMapper.updateById(existing);
            }
            return existing;
        }

        SopTemplate created = new SopTemplate();
        created.setTemplateCode(BASELINE_TEMPLATE_CODE);
        created.setTitle("通用安全基线");
        created.setDeviceModel(BASELINE_DEVICE_MODEL);
        created.setInspectionLevel(BASELINE_INSPECTION_LEVEL);
        created.setVersion("1.0");
        created.setStepCount(baselineSteps().size());
        created.setContentJson(writeBaselineJson());
        created.setTemplateStatus(TEMPLATE_STATUS_APPROVED);
        created.setDeleted(0);
        try {
            sopTemplateMapper.insert(created);
            return created;
        } catch (DuplicateKeyException exception) {
            // 兼容多个请求并发首次加载基线的情况：插入竞争失败后重新读取已创建记录。
            SopTemplate concurrent = selectAnyBaseline();
            if (concurrent != null) return concurrent;
            throw exception;
        }
    }

    private SopTemplate selectAnyBaseline() {
        LambdaQueryWrapper<SopTemplate> wrapper = new LambdaQueryWrapper<SopTemplate>()
                .eq(SopTemplate::getTemplateCode, BASELINE_TEMPLATE_CODE)
                .orderByDesc(SopTemplate::getId);
        return sopTemplateMapper.selectList(wrapper).stream().findFirst().orElse(null);
    }

    private String writeBaselineJson() {
        try {
            return objectMapper.writeValueAsString(baselineSteps());
        } catch (JsonProcessingException exception) {
            throw new BusinessException("通用安全基线模板生成失败");
        }
    }

    private Map<String, Object> buildBaselineResponse(SopTemplate baseline) {
        Map<String, Object> response = buildTemplateResponse(baseline, 5, "baseline");
        response.put("status", "BASELINE");
        response.put("sourceLabel", "通用安全兜底");
        response.put("missing", true);
        response.put("aiDraftAllowed", true);
        response.put("prerequisites", List.of("已佩戴 PPE", "现场环境安全"));
        response.put("riskPolicy", "默认按中风险执行；涉及停机断电/挂牌上锁等作业时按高风险执行并启用 LOTO。");
        response.put("lotoPolicy", "SOP 步骤含高风险作业时，必须完成 LOTO 许可复核与关闭后才能提交验收。");
        return response;
    }

    private Map<String, Object> buildTemplateResponse(SopTemplate template, int sourceLevel, String sourceKind) {
        Object content = readContent(template.getContentJson());
        List<Object> steps = content instanceof List<?> list
                ? new ArrayList<>(list)
                : content instanceof Map<?, ?> map && map.get("steps") instanceof List<?> stepsList
                ? new ArrayList<>(stepsList)
                : new ArrayList<>();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("templateId", template.getId());
        response.put("templateCode", nullToText(template.getTemplateCode()));
        response.put("title", nullToText(template.getTitle()));
        response.put("deviceId", template.getDeviceId());
        response.put("deviceFamily", nullToText(template.getDeviceFamily()));
        response.put("deviceModel", nullToText(template.getDeviceModel()));
        response.put("inspectionLevel", nullToText(template.getInspectionLevel()));
        response.put("taskType", nullToText(template.getTaskType()));
        response.put("version", nullToText(template.getVersion()));
        response.put("status", templateStatusString(template.getTemplateStatus()));
        response.put("templateStatus", template.getTemplateStatus());
        response.put("contentJson", template.getContentJson());
        response.put("stepCount", template.getStepCount());
        response.put("sourceLabel", sourceLabel(template, sourceLevel, sourceKind));
        response.put("sourceLevel", sourceLevel);
        response.put("missing", false);
        response.put("aiDraftAllowed", true);
        Map<String, Object> meta = content instanceof Map<?, ?> map ? mapValue(map) : new LinkedHashMap<>();
        response.put("prerequisites", meta.get("prerequisites") instanceof List<?> list ? list : List.of());
        response.put("riskPolicy", meta.get("riskPolicy") == null ? "" : String.valueOf(meta.get("riskPolicy")));
        response.put("lotoPolicy", meta.get("lotoPolicy") == null ? "" : String.valueOf(meta.get("lotoPolicy")));
        response.put("tools", meta.get("tools") instanceof List<?> list ? list : List.of());
        response.put("measurementFields", meta.get("measurementFields") instanceof List<?> list ? list : List.of());
        response.put("acceptanceCriteria", meta.get("acceptanceCriteria") instanceof List<?> list ? list : List.of());
        response.put("sources", meta.get("sources") instanceof List<?> list ? list : List.of());
        response.put("steps", steps);
        return response;
    }

    private String sourceLabel(SopTemplate template, int sourceLevel, String sourceKind) {
        return switch (sourceKind) {
            case "device_family" -> "设备族通用模板";
            case "task_type" -> "任务类型模板";
            case "baseline" -> "通用安全兜底";
            default -> nullToText(template.getVersion()).isBlank()
                    ? "模板"
                    : "模板 v" + template.getVersion();
        };
    }

    private String templateStatusString(Integer status) {
        if (status == null) return "DRAFT";
        return switch (status) {
            case 0 -> "DRAFT";
            case 1 -> "APPROVED";
            case 2 -> "REVIEWING";
            case 3 -> "RETIRED";
            default -> "DRAFT";
        };
    }

    private Map<String, Object> step(String id, String title, String content, String risk, boolean required,
                                     List<String> safetyChecks, List<Map<String, Object>> measurementFields,
                                     List<String> acceptanceCriteria) {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("id", id);
        step.put("title", title);
        step.put("content", content);
        step.put("risk", risk);
        step.put("required", required);
        step.put("safetyChecks", safetyChecks);
        step.put("measurementFields", measurementFields);
        step.put("acceptanceCriteria", acceptanceCriteria);
        return step;
    }

    private Object readContent(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(contentJson, Object.class);
        } catch (JsonProcessingException exception) {
            return new ArrayList<>();
        }
    }

    private Map<String, Object> mapValue(Map<?, ?> rawMap) {
        Map<String, Object> result = new LinkedHashMap<>();
        rawMap.forEach((key, value) -> {
            if (key != null) {
                result.put(String.valueOf(key), value);
            }
        });
        return result;
    }

    private String nullToText(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    @Transactional
    public SopRecord submitRecord(SubmitSopRecordRequest request) {
        SopTemplate template = request.templateId() == null
                ? ensureBaselineTemplate()
                : sopTemplateMapper.selectById(request.templateId());
        if (template == null || Integer.valueOf(1).equals(template.getDeleted())) {
            throw new BusinessException("SOP模板不存在");
        }
        if (!Integer.valueOf(1).equals(template.getTemplateStatus())) {
            throw new BusinessException("SOP模板已停用，不能提交执行记录");
        }

        validateExecutionResult(template, request);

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

    private String writeJson(SubmitSopRecordRequest request) {
        try {
            return objectMapper.writeValueAsString(request.result());
        } catch (JsonProcessingException exception) {
            throw new BusinessException("SOP执行结果不是合法JSON");
        }
    }

    private void validateExecutionResult(SopTemplate template, SubmitSopRecordRequest request) {
        int status = request.recordStatus() == null ? SopRecordStatus.COMPLETED : request.recordStatus();
        if (status == SopRecordStatus.ABNORMAL && (request.abnormalDesc() == null || request.abnormalDesc().isBlank())) {
            throw new BusinessException("异常SOP记录必须填写异常说明");
        }
        if (status != SopRecordStatus.COMPLETED) return;

        JsonNode result = request.result();
        JsonNode executedSteps = result == null ? null : result.get("steps");
        if (executedSteps == null || !executedSteps.isArray()) {
            throw new BusinessException("SOP完成记录必须包含steps数组");
        }

        try {
            JsonNode templateSteps = objectMapper.readTree(template.getContentJson());
            if (!templateSteps.isArray()) return;
            for (JsonNode templateStep : templateSteps) {
                if (!templateStep.path("required").asBoolean(true)) continue;
                String requiredId = templateStep.path("id").asText("");
                String requiredTitle = templateStep.path("title").asText("");
                JsonNode executed = findExecutedStep(executedSteps, requiredId, requiredTitle);
                if (executed == null || !executed.path("completed").asBoolean(false)) {
                    throw new BusinessException("必填SOP步骤未完成: " + requiredTitle);
                }
                JsonNode safetyChecks = templateStep.get("safetyChecks");
                if (safetyChecks != null && safetyChecks.isArray() && safetyChecks.size() > 0
                        && !executed.path("safetyConfirmed").asBoolean(false)) {
                    throw new BusinessException("安全确认未完成: " + requiredTitle);
                }
            }
        } catch (JsonProcessingException exception) {
            throw new BusinessException("SOP模板步骤JSON格式错误");
        }
    }

    /**
     * 模板 required 步骤匹配执行步骤：先按 id 精确匹配；
     * AI/Chat 生成的步骤 id 是 step-N/llm-step-N（与模板 id 无关），再按标题包含关系双向匹配，
     * 保证"AI 生成 SOP → 应用 → 提交完成记录"链路不被 id 不匹配卡死。
     */
    private JsonNode findExecutedStep(JsonNode executedSteps, String requiredId, String requiredTitle) {
        if (executedSteps == null || !executedSteps.isArray()) {
            return null;
        }
        for (JsonNode candidate : executedSteps) {
            if (requiredId.equals(candidate.path("id").asText(""))) {
                return candidate;
            }
        }
        String normalizedRequired = normalizeStepTitle(requiredTitle);
        if (normalizedRequired.isEmpty()) {
            return null;
        }
        for (JsonNode candidate : executedSteps) {
            String candidateTitle = normalizeStepTitle(candidate.path("title").asText(""));
            if (candidateTitle.isEmpty()) {
                continue;
            }
            if (candidateTitle.contains(normalizedRequired) || normalizedRequired.contains(candidateTitle)) {
                return candidate;
            }
        }
        return null;
    }

    private String normalizeStepTitle(String title) {
        if (title == null) {
            return "";
        }
        return title.replaceAll("\\s+", "").toLowerCase();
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
}
