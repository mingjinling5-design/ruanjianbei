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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class SopService {

    private static final DateTimeFormatter RECORD_NO_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final SopTemplateMapper sopTemplateMapper;
    private final SopRecordMapper sopRecordMapper;
    private final ObjectMapper objectMapper;

    public SopService(SopTemplateMapper sopTemplateMapper, SopRecordMapper sopRecordMapper, ObjectMapper objectMapper) {
        this.sopTemplateMapper = sopTemplateMapper;
        this.sopRecordMapper = sopRecordMapper;
        this.objectMapper = objectMapper;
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
                JsonNode executed = null;
                for (JsonNode candidate : executedSteps) {
                    if (requiredId.equals(candidate.path("id").asText(""))) {
                        executed = candidate;
                        break;
                    }
                }
                if (executed == null || !executed.path("completed").asBoolean(false)) {
                    throw new BusinessException("必填SOP步骤未完成: " + templateStep.path("title").asText(requiredId));
                }
                JsonNode safetyChecks = templateStep.get("safetyChecks");
                if (safetyChecks != null && safetyChecks.isArray() && safetyChecks.size() > 0
                        && !executed.path("safetyConfirmed").asBoolean(false)) {
                    throw new BusinessException("安全确认未完成: " + templateStep.path("title").asText(requiredId));
                }
            }
        } catch (JsonProcessingException exception) {
            throw new BusinessException("SOP模板步骤JSON格式错误");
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
}
