package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.SubmitSopRecordRequest;
import com.it.g.aifix.entity.SopRecord;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.mapper.SopRecordMapper;
import com.it.g.aifix.mapper.SopTemplateMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SopServiceTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void completedRecordRequiresAllStepsAndSafetyConfirmation() throws Exception {
        SopTemplateMapper templateMapper = mock(SopTemplateMapper.class);
        SopRecordMapper recordMapper = mock(SopRecordMapper.class);
        SopTemplate template = template();
        when(templateMapper.selectById(1L)).thenReturn(template);
        UserContextHolder.set(new AuthPrincipal(9L, "worker", List.of("USER")));
        SopService service = new SopService(templateMapper, recordMapper, objectMapper);

        SubmitSopRecordRequest request = new SubmitSopRecordRequest(
                1L, null, "WO-001", null, null, 1,
                objectMapper.readTree("{\"steps\":[{\"id\":\"isolation\",\"completed\":true,\"safetyConfirmed\":true},{\"id\":\"test\",\"completed\":true,\"safetyConfirmed\":true}]}"),
                null
        );

        SopRecord record = service.submitRecord(request);

        assertThat(record.getOperatorId()).isEqualTo(9L);
        assertThat(record.getDeviceModel()).isEqualTo("DX-2025");
        verify(recordMapper).insert(any(SopRecord.class));
    }

    @Test
    void completedRecordRejectsMissingSafetyConfirmation() throws Exception {
        SopTemplateMapper templateMapper = mock(SopTemplateMapper.class);
        SopRecordMapper recordMapper = mock(SopRecordMapper.class);
        when(templateMapper.selectById(1L)).thenReturn(template());
        UserContextHolder.set(new AuthPrincipal(9L, "worker", List.of("USER")));
        SopService service = new SopService(templateMapper, recordMapper, objectMapper);

        SubmitSopRecordRequest request = new SubmitSopRecordRequest(
                1L, null, "WO-001", null, null, 1,
                objectMapper.readTree("{\"steps\":[{\"id\":\"isolation\",\"completed\":true,\"safetyConfirmed\":false},{\"id\":\"test\",\"completed\":true}]}"),
                null
        );

        assertThatThrownBy(() -> service.submitRecord(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("安全确认未完成");
    }

    @Test
    void templateCascadeFallsBackToBuiltinSafetyBaseline() {
        SopTemplateMapper templateMapper = mock(SopTemplateMapper.class);
        SopRecordMapper recordMapper = mock(SopRecordMapper.class);
        when(templateMapper.selectList(any())).thenReturn(List.of());
        doAnswer(invocation -> {
            ((SopTemplate) invocation.getArgument(0)).setId(99L);
            return 1;
        }).when(templateMapper).insert(any(SopTemplate.class));
        SopService service = new SopService(templateMapper, recordMapper, objectMapper);

        Map<String, Object> response = service.getTemplate("UNKNOWN-MODEL", "A", "", "");

        assertThat(response.get("templateId")).isEqualTo(99L);
        assertThat(response.get("missing")).isEqualTo(true);
        assertThat(response.get("sourceLabel")).isEqualTo("通用安全兜底");
        assertThat(response.get("status")).isEqualTo("BASELINE");
        assertThat(response.get("aiDraftAllowed")).isEqualTo(true);
        assertThat(response.get("steps")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST).hasSize(3);
    }

    @Test
    void missingTemplateIdUsesPersistedSafetyBaseline() throws Exception {
        SopTemplateMapper templateMapper = mock(SopTemplateMapper.class);
        SopRecordMapper recordMapper = mock(SopRecordMapper.class);
        when(templateMapper.selectList(any())).thenReturn(List.of());
        doAnswer(invocation -> {
            ((SopTemplate) invocation.getArgument(0)).setId(99L);
            return 1;
        }).when(templateMapper).insert(any(SopTemplate.class));
        UserContextHolder.set(new AuthPrincipal(9L, "worker", List.of("USER")));
        SopService service = new SopService(templateMapper, recordMapper, objectMapper);

        SubmitSopRecordRequest request = new SubmitSopRecordRequest(
                null, null, "WO-BASELINE", null, null, 1,
                objectMapper.readTree("{\"steps\":["
                        + "{\"id\":\"baseline-1\",\"completed\":true,\"safetyConfirmed\":true},"
                        + "{\"id\":\"baseline-2\",\"completed\":true,\"safetyConfirmed\":true},"
                        + "{\"id\":\"baseline-3\",\"completed\":true,\"safetyConfirmed\":true}"
                        + "]}"),
                null
        );

        SopRecord record = service.submitRecord(request);

        assertThat(record.getTemplateId()).isEqualTo(99L);
        assertThat(record.getDeviceModel()).isEqualTo("通用设备");
        verify(recordMapper).insert(any(SopRecord.class));
    }

    @Test
    void templateCascadePrefersExactModelAndLevelMatch() {
        SopTemplateMapper templateMapper = mock(SopTemplateMapper.class);
        SopRecordMapper recordMapper = mock(SopRecordMapper.class);
        SopTemplate exact = template();
        exact.setVersion("1.3");
        SopTemplate family = template();
        family.setDeviceFamily("DX系列");
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        when(templateMapper.selectList(any())).thenAnswer(invocation -> {
            // 第 1 次查询（型号+等级）命中 exact；后续（设备族等）不再命中
            return calls.getAndIncrement() == 0 ? List.of(exact) : List.of(family);
        });
        SopService service = new SopService(templateMapper, recordMapper, objectMapper);

        Map<String, Object> response = service.getTemplate("DX-2025", "A", "DX系列", "PM");

        assertThat(response.get("templateId")).isEqualTo(1L);
        assertThat(response.get("missing")).isEqualTo(false);
        assertThat(response.get("sourceLabel")).isEqualTo("模板 v1.3");
        assertThat(response.get("sourceLevel")).isEqualTo(1);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void templateCascadeUsesDeviceFamilyTemplateWhenExactMissing() {
        SopTemplateMapper templateMapper = mock(SopTemplateMapper.class);
        SopRecordMapper recordMapper = mock(SopRecordMapper.class);
        SopTemplate family = template();
        family.setDeviceFamily("DX系列");
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        when(templateMapper.selectList(any())).thenAnswer(invocation -> {
            // 前两级（型号+等级 / 型号通用）未命中，第 3 次查询（设备族）命中
            return calls.getAndIncrement() < 2 ? List.of() : List.of(family);
        });
        SopService service = new SopService(templateMapper, recordMapper, objectMapper);

        Map<String, Object> response = service.getTemplate("DX-2025", "A", "DX系列", "");

        assertThat(response.get("missing")).isEqualTo(false);
        assertThat(response.get("sourceLabel")).isEqualTo("设备族通用模板");
        assertThat(response.get("sourceLevel")).isEqualTo(3);
    }

    private SopTemplate template() {
        SopTemplate template = new SopTemplate();
        template.setId(1L);
        template.setDeviceModel("DX-2025");
        template.setInspectionLevel("A");
        template.setTemplateStatus(1);
        template.setDeleted(0);
        template.setContentJson("[{\"id\":\"isolation\",\"title\":\"停机断电\",\"required\":true,\"safetyChecks\":[\"断电\"]},{\"id\":\"test\",\"title\":\"复测\",\"required\":true}]");
        return template;
    }
}
