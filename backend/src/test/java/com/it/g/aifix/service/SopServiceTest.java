package com.it.g.aifix.service;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
