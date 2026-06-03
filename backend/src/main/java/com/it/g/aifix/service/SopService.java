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
