package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.SopRecordStatus;
import com.it.g.aifix.dto.SubmitSopRecordRequest;
import com.it.g.aifix.entity.SopRecord;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.mapper.SopRecordMapper;
import com.it.g.aifix.mapper.SopTemplateMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.model.LanguageModelService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SopServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private SopTemplateMapper sopTemplateMapper;
    private SopRecordMapper sopRecordMapper;
    private LanguageModelService languageModelService;
    private PromptTemplateService promptTemplateService;
    private SopService service;

    @BeforeEach
    void setUp() {
        sopTemplateMapper = mock(SopTemplateMapper.class);
        sopRecordMapper = mock(SopRecordMapper.class);
        languageModelService = mock(LanguageModelService.class);
        promptTemplateService = PromptTemplateService.empty();
        service = new SopService(sopTemplateMapper, sopRecordMapper, objectMapper, languageModelService, promptTemplateService);
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    // --- getTemplate ---

    @Test
    void should_return_template_when_found() {
        SopTemplate template = activeTemplate(1L, "SOP-DX-A", "DX-2025", "A");
        when(sopTemplateMapper.selectList(any())).thenReturn(List.of(template));

        SopTemplate result = service.getTemplate("DX-2025", "A");

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getTemplateCode()).isEqualTo("SOP-DX-A");
    }

    @Test
    void should_throw_when_device_model_blank() {
        assertThatThrownBy(() -> service.getTemplate("", "A"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("设备型号不能为空");
    }

    @Test
    void should_throw_when_inspection_level_null() {
        assertThatThrownBy(() -> service.getTemplate("DX-2025", null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("检修等级不能为空");
    }

    @Test
    void should_throw_when_no_matching_template() {
        when(sopTemplateMapper.selectList(any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.getTemplate("UNKNOWN", "A"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("未找到匹配的SOP模板");
    }

    // --- submitRecord ---

    @Test
    void should_submit_record_and_persist() {
        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("user")));
        SopTemplate template = activeTemplate(10L, "SOP-DX-A", "DX-2025", "A");
        when(sopTemplateMapper.selectById(10L)).thenReturn(template);
        when(sopRecordMapper.insert(any(SopRecord.class))).thenAnswer(invocation -> {
            SopRecord record = invocation.getArgument(0, SopRecord.class);
            record.setId(1L);
            return 1;
        });

        JsonNode resultNode = objectMapper.valueToTree(Map.of("step1", "done"));
        SubmitSopRecordRequest request = new SubmitSopRecordRequest(
                10L, null, null, LocalDateTime.now(), null,
                SopRecordStatus.COMPLETED, resultNode, null
        );

        SopRecord record = service.submitRecord(request);

        assertThat(record.getRecordNo()).startsWith("SOP");
        assertThat(record.getTemplateId()).isEqualTo(10L);
        assertThat(record.getOperatorId()).isEqualTo(7L);
        assertThat(record.getRecordStatus()).isEqualTo(SopRecordStatus.COMPLETED);
        assertThat(record.getResultJson()).contains("step1");
    }

    @Test
    void should_throw_when_template_not_found_on_submit() {
        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("user")));
        when(sopTemplateMapper.selectById(999L)).thenReturn(null);

        JsonNode resultNode = objectMapper.valueToTree(Map.of());
        SubmitSopRecordRequest request = new SubmitSopRecordRequest(
                999L, null, null, null, null, null, resultNode, null
        );

        assertThatThrownBy(() -> service.submitRecord(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("SOP模板不存在");
    }

    @Test
    void should_throw_when_template_deleted_on_submit() {
        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("user")));
        SopTemplate deletedTemplate = activeTemplate(10L, "SOP-DX-A", "DX-2025", "A");
        deletedTemplate.setDeleted(1);
        when(sopTemplateMapper.selectById(10L)).thenReturn(deletedTemplate);

        JsonNode resultNode = objectMapper.valueToTree(Map.of());
        SubmitSopRecordRequest request = new SubmitSopRecordRequest(
                10L, null, null, null, null, null, resultNode, null
        );

        assertThatThrownBy(() -> service.submitRecord(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("SOP模板不存在");
    }

    @Test
    void should_throw_when_template_disabled_on_submit() {
        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("user")));
        SopTemplate disabledTemplate = activeTemplate(10L, "SOP-DX-A", "DX-2025", "A");
        disabledTemplate.setTemplateStatus(0);
        when(sopTemplateMapper.selectById(10L)).thenReturn(disabledTemplate);

        JsonNode resultNode = objectMapper.valueToTree(Map.of());
        SubmitSopRecordRequest request = new SubmitSopRecordRequest(
                10L, null, null, null, null, null, resultNode, null
        );

        assertThatThrownBy(() -> service.submitRecord(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已停用");
    }

    @Test
    void should_throw_when_record_status_invalid() {
        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("user")));
        SopTemplate template = activeTemplate(10L, "SOP-DX-A", "DX-2025", "A");
        when(sopTemplateMapper.selectById(10L)).thenReturn(template);

        JsonNode resultNode = objectMapper.valueToTree(Map.of());
        SubmitSopRecordRequest request = new SubmitSopRecordRequest(
                10L, null, null, null, null, 99, resultNode, null
        );

        assertThatThrownBy(() -> service.submitRecord(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("状态不合法");
    }

    // --- repairSteps ---

    @Test
    void should_return_steps_from_content_json() {
        SopTemplate template = activeTemplate(1L, "SOP-A", "DX-2025", "A");
        template.setTitle("检查散热");
        template.setContentJson("[{\"title\":\"断电\",\"risk\":\"高\",\"content\":\"先断电\",\"tip\":\"注意安全\"}]");
        when(sopTemplateMapper.selectList(any())).thenReturn(List.of(template));

        List<Map<String, String>> steps = service.repairSteps();

        assertThat(steps).hasSize(1);
        assertThat(steps.get(0)).containsEntry("title", "断电").containsEntry("risk", "高");
    }

    @Test
    void should_fallback_when_content_json_empty() {
        SopTemplate template = activeTemplate(1L, "SOP-A", "DX-2025", "A");
        template.setTitle("基础检查");
        template.setContentJson(null);
        when(sopTemplateMapper.selectList(any())).thenReturn(List.of(template));

        List<Map<String, String>> steps = service.repairSteps();

        assertThat(steps).hasSize(1);
        assertThat(steps.get(0)).containsEntry("title", "基础检查");
        assertThat(steps.get(0).get("content")).contains("SOP-A");
    }

    @Test
    void should_fallback_when_content_json_invalid() {
        SopTemplate template = activeTemplate(1L, "SOP-A", "DX-2025", "A");
        template.setTitle("无效JSON");
        template.setContentJson("not-json");
        when(sopTemplateMapper.selectList(any())).thenReturn(List.of(template));

        List<Map<String, String>> steps = service.repairSteps();

        assertThat(steps).hasSize(1);
        assertThat(steps.get(0)).containsEntry("title", "无效JSON");
    }

    @Test
    void should_return_empty_when_no_templates() {
        when(sopTemplateMapper.selectList(any())).thenReturn(List.of());

        List<Map<String, String>> steps = service.repairSteps();

        assertThat(steps).isEmpty();
    }

    // --- generateGuide ---

    @Test
    void should_return_llm_guide_when_valid_json() {
        when(languageModelService.chat(any(), any())).thenReturn("[{\"title\":\"停机\",\"risk\":\"高\",\"content\":\"断电操作\",\"tip\":\"挂牌上锁\"}]");

        List<Map<String, Object>> guide = service.generateGuide(Map.of("basis", "过热报警", "deviceModel", "DX-2025"));

        assertThat(guide).hasSize(1);
        assertThat(guide.get(0).get("title")).isEqualTo("停机");
        assertThat(guide.get(0).get("id")).isEqualTo("guide-1");
        assertThat(guide.get(0).get("status")).isEqualTo("current");
    }

    @Test
    void should_fallback_when_llm_throws() {
        when(languageModelService.chat(any(), any())).thenThrow(new RuntimeException("LLM timeout"));

        List<Map<String, Object>> guide = service.generateGuide(Map.of("basis", "过热报警"));

        assertThat(guide).hasSize(4);
        assertThat(guide.get(0).get("title")).isEqualTo("停机断电");
    }

    @Test
    void should_fallback_when_llm_returns_invalid_json() {
        when(languageModelService.chat(any(), any())).thenReturn("这不是JSON");

        List<Map<String, Object>> guide = service.generateGuide(Map.of("basis", "异常"));

        assertThat(guide).hasSize(4);
        assertThat(guide.get(0).get("id")).isEqualTo("guide-1");
    }

    private SopTemplate activeTemplate(Long id, String code, String deviceModel, String level) {
        SopTemplate template = new SopTemplate();
        template.setId(id);
        template.setTemplateCode(code);
        template.setDeviceModel(deviceModel);
        template.setInspectionLevel(level);
        template.setTemplateStatus(1);
        template.setDeleted(0);
        return template;
    }
}
