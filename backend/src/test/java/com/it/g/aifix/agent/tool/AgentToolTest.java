package com.it.g.aifix.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.dto.response.DeviceListItemResponse;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.service.DeviceService;
import com.it.g.aifix.service.HybridRetrievalService;
import com.it.g.aifix.service.RagSourceLocationFactory;
import com.it.g.aifix.service.KeywordSearchService;
import com.it.g.aifix.service.SopService;
import com.it.g.aifix.service.ai.rerank.RerankService;
import com.it.g.aifix.service.model.EmbeddingModelService;
import com.it.g.aifix.service.vector.ImageVectorStoreService;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AgentToolTest {

    @Test
    void knowledgeSearchToolReturnsProjectedEvidence() {
        RagEvidence evidence = new RagEvidence(
                RagEvidenceType.TEXT,
                10L,
                100L,
                null,
                "DX-2025 manual",
                "Check the overload relay and reset after cooling.",
                null,
                8,
                0.92D,
                Map.of("retrievalScore", 0.92D)
        );
        HybridRetrievalService retrievalService = new StubHybridRetrievalService(
                new HybridRetrievalResponse("E03 overload", List.of(evidence), List.of(), List.of(evidence))
        );

        KnowledgeSearchAgentTool tool = new KnowledgeSearchAgentTool(retrievalService);

        AgentToolResult result = tool.execute(
                AgentToolContext.anonymous(),
                Map.of("query", "E03 overload", "deviceId", 1L, "textTopK", 2, "imageTopK", 1)
        );

        assertThat(tool.requiresConfirmation()).isFalse();
        assertThat(result.success()).isTrue();
        assertThat(result.data()).isInstanceOf(KnowledgeSearchAgentTool.KnowledgeSearchToolOutput.class);
        KnowledgeSearchAgentTool.KnowledgeSearchToolOutput output =
                (KnowledgeSearchAgentTool.KnowledgeSearchToolOutput) result.data();
        assertThat(output.hasEvidence()).isTrue();
        assertThat(output.evidences()).hasSize(1);
        assertThat(output.evidences().get(0).chunkId()).isEqualTo(100L);
        assertThat(output.evidences().get(0).metadata()).containsEntry("retrievalScore", 0.92D);
    }

    @Test
    void knowledgeSearchToolReturnsStructuredErrorForInvalidInput() {
        KnowledgeSearchAgentTool tool = new KnowledgeSearchAgentTool(new StubHybridRetrievalService(
                new HybridRetrievalResponse("", List.of(), List.of(), List.of())
        ));

        AgentToolResult result = tool.execute(AgentToolContext.anonymous(), Map.of());

        assertThat(result.success()).isFalse();
        assertThat(result.code()).isEqualTo(400);
        assertThat(result.message()).contains("query");
        assertThat(result.data()).isNull();
    }

    @Test
    void deviceLookupToolSupportsIdAndKeywordLookupWithoutExposingEntity() {
        Device device = new Device();
        device.setId(1L);
        device.setDeviceCode("DX-001");
        device.setDeviceName("DX cabinet");
        device.setDeviceModel("DX-2025");
        device.setCategory("control cabinet");
        device.setManufacturer("line-1");
        device.setDescription("Main control cabinet");
        device.setStatus(1);
        StubDeviceService deviceService = new StubDeviceService(device, List.of(
                new DeviceListItemResponse(1L, "DX-001", "DX cabinet", "DX-2025", "control cabinet", "line-1", "A", 1)
        ));
        DeviceLookupAgentTool tool = new DeviceLookupAgentTool(deviceService);

        AgentToolResult idResult = tool.execute(AgentToolContext.anonymous(), Map.of("deviceId", 1L));
        AgentToolResult keywordResult = tool.execute(AgentToolContext.anonymous(), Map.of("keyword", "DX"));

        assertThat(tool.requiresConfirmation()).isFalse();
        assertThat(idResult.success()).isTrue();
        assertThat(idResult.data()).isInstanceOf(DeviceLookupAgentTool.DeviceLookupToolOutput.class);
        DeviceLookupAgentTool.DeviceLookupToolOutput idOutput =
                (DeviceLookupAgentTool.DeviceLookupToolOutput) idResult.data();
        assertThat(idOutput.devices()).extracting(DeviceLookupAgentTool.DeviceInfo::deviceCode).containsExactly("DX-001");
        assertThat(idOutput.devices().get(0).description()).isEqualTo("Main control cabinet");
        DeviceLookupAgentTool.DeviceLookupToolOutput keywordOutput =
                (DeviceLookupAgentTool.DeviceLookupToolOutput) keywordResult.data();
        assertThat(keywordOutput.devices()).extracting(DeviceLookupAgentTool.DeviceInfo::deviceModel).containsExactly("DX-2025");
        assertThat(deviceService.getByIdCalledWith).isEqualTo(1L);
        assertThat(deviceService.listCalledWith).isEqualTo("DX");
    }

    @Test
    void deviceLookupToolRequiresSearchCondition() {
        DeviceLookupAgentTool tool = new DeviceLookupAgentTool(new StubDeviceService(null, List.of()));

        AgentToolResult result = tool.execute(AgentToolContext.anonymous(), Map.of());

        assertThat(result.success()).isFalse();
        assertThat(result.code()).isEqualTo(400);
        assertThat(result.message()).contains("deviceId");
    }

    @Test
    void sopLookupToolReturnsProjectedTemplateAndParsedContent() {
        SopTemplate template = new SopTemplate();
        template.setId(9L);
        template.setTemplateCode("SOP-DX-A");
        template.setTitle("DX level A inspection");
        template.setDeviceId(1L);
        template.setDeviceModel("DX-2025");
        template.setInspectionLevel("A");
        template.setVersion("v1");
        template.setStepCount(1);
        template.setContentJson("{\"steps\":[{\"name\":\"power off\"}]}");
        template.setTemplateStatus(1);
        SopService sopService = new StubSopService(template, null);
        SopLookupAgentTool tool = new SopLookupAgentTool(sopService, new ObjectMapper());

        AgentToolResult result = tool.execute(
                AgentToolContext.anonymous(),
                Map.of("deviceModel", "DX-2025", "inspectionLevel", "A")
        );

        assertThat(tool.requiresConfirmation()).isFalse();
        assertThat(result.success()).isTrue();
        assertThat(result.data()).isInstanceOf(Map.class);
        Map<?, ?> output = (Map<?, ?>) result.data();
        assertThat(output.get("templateId")).isEqualTo(9L);
        assertThat(output.get("missing")).isEqualTo(false);
        assertThat(output.get("content")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST).hasSize(1);
    }

    @Test
    void sopLookupToolMarksMissingBaselineForUnknownModel() {
        SopService sopService = new StubSopService(null, null);
        SopLookupAgentTool tool = new SopLookupAgentTool(sopService, new ObjectMapper());

        AgentToolResult result = tool.execute(
                AgentToolContext.anonymous(),
                Map.of("deviceModel", "UNKNOWN-MODEL", "inspectionLevel", "B")
        );

        assertThat(result.success()).isTrue();
        assertThat((Map<String, Object>) result.data()).containsEntry("missing", true);
    }

    @Test
    void sopLookupToolReturnsStructuredBusinessError() {
        SopService sopService = new StubSopService(null, new BusinessException("未找到匹配的SOP模板"));
        SopLookupAgentTool tool = new SopLookupAgentTool(sopService, new ObjectMapper());

        AgentToolResult result = tool.execute(
                AgentToolContext.anonymous(),
                Map.of("deviceModel", "DX-2025", "inspectionLevel", "B")
        );

        assertThat(result.success()).isFalse();
        assertThat(result.code()).isEqualTo(400);
        assertThat(result.message()).isEqualTo("未找到匹配的SOP模板");
    }

    @Test
    void registryFindsToolsAndReturnsUnknownToolError() {
        AgentTool deviceTool = new DeviceLookupAgentTool(new StubDeviceService(null, List.of()));
        AgentTool sopTool = new SopLookupAgentTool(new StubSopService(null, null), new ObjectMapper());
        AgentToolRegistry registry = new AgentToolRegistry(List.of(deviceTool, sopTool));

        assertThat(registry.getTool(DeviceLookupAgentTool.TOOL_NAME)).containsSame(deviceTool);
        assertThat(registry.listTools()).extracting(AgentToolDescriptor::name)
                .containsExactly(DeviceLookupAgentTool.TOOL_NAME, SopLookupAgentTool.TOOL_NAME);

        AgentToolResult result = registry.execute("ocr_lookup", AgentToolContext.anonymous(), Map.of());

        assertThat(result.success()).isFalse();
        assertThat(result.code()).isEqualTo(400);
        assertThat(result.message()).contains("未知工具");
    }

    @Test
    void registryDoesNotDirectlyExecuteSideEffectTools() {
        CountingSideEffectTool sideEffectTool = new CountingSideEffectTool();
        AgentToolRegistry registry = new AgentToolRegistry(List.of(sideEffectTool));

        AgentToolResult result = registry.execute(sideEffectTool.name(), AgentToolContext.anonymous(), Map.of("x", 1));

        assertThat(result.success()).isTrue();
        assertThat(result.confirmationRequired()).isTrue();
        assertThat(sideEffectTool.calls).isZero();
    }

    static class StubHybridRetrievalService extends HybridRetrievalService {

        private final HybridRetrievalResponse response;

        StubHybridRetrievalService(HybridRetrievalResponse response) {
            super(
                    (EmbeddingModelService) null,
                    (VectorStoreService) null,
                    (ImageVectorStoreService) null,
                    (RerankService) null,
                    (KeywordSearchService) null,
                    null,
                    null,
                    null,
                    new ObjectMapper(),
                    (RagSourceLocationFactory) null
            );
            this.response = response;
        }

        @Override
        public HybridRetrievalResponse retrieve(String queryText, Long deviceId, Integer textTopK, Integer imageTopK) {
            return response;
        }

        @Override
        public HybridRetrievalResponse retrieve(
                String queryText,
                VectorSearchFilter filter,
                Integer textTopK,
                Integer imageTopK
        ) {
            return response;
        }
    }

    static class StubDeviceService extends DeviceService {

        private final Device device;
        private final List<DeviceListItemResponse> devices;
        private Long getByIdCalledWith;
        private String listCalledWith;

        StubDeviceService(Device device, List<DeviceListItemResponse> devices) {
            super(null, null);
            this.device = device;
            this.devices = devices;
        }

        @Override
        public List<DeviceListItemResponse> list(String keyword) {
            this.listCalledWith = keyword;
            return devices;
        }

        @Override
        public Device getById(Long id) {
            this.getByIdCalledWith = id;
            return device;
        }
    }

    static class StubSopService extends SopService {

        private final SopTemplate template;
        private final BusinessException exception;

        StubSopService(SopTemplate template, BusinessException exception) {
            super(null, null, new ObjectMapper());
            this.template = template;
            this.exception = exception;
        }

        @Override
        public Map<String, Object> getTemplate(String deviceModel, String inspectionLevel, String deviceFamily, String taskType) {
            if (exception != null) {
                throw exception;
            }
            if (template == null) {
                // 与真实级联一致：模板缺失时返回通用安全基线（missing=true），而非抛异常
                Map<String, Object> baseline = new LinkedHashMap<>();
                baseline.put("templateId", null);
                baseline.put("status", "BASELINE");
                baseline.put("sourceLabel", "通用安全兜底");
                baseline.put("sourceLevel", 5);
                baseline.put("missing", true);
                baseline.put("steps", new ArrayList<>());
                return baseline;
            }
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("templateId", template.getId());
            response.put("templateCode", template.getTemplateCode());
            response.put("title", template.getTitle());
            response.put("deviceId", template.getDeviceId());
            response.put("deviceModel", template.getDeviceModel());
            response.put("inspectionLevel", template.getInspectionLevel());
            response.put("version", template.getVersion());
            response.put("stepCount", template.getStepCount());
            response.put("templateStatus", template.getTemplateStatus());
            response.put("status", "APPROVED");
            response.put("sourceLabel", "模板 v" + template.getVersion());
            response.put("sourceLevel", 1);
            response.put("missing", false);
            try {
                Object parsed = new ObjectMapper().readValue(template.getContentJson(), Object.class);
                Object steps = parsed instanceof Map<?, ?> map && map.get("steps") instanceof List<?> list
                        ? new ArrayList<>(list)
                        : parsed instanceof List<?> list
                        ? new ArrayList<>(list)
                        : new ArrayList<>();
                response.put("steps", steps);
            } catch (Exception ignored) {
                response.put("steps", new ArrayList<>());
            }
            return response;
        }
    }

    private static class CountingSideEffectTool implements AgentTool {

        private int calls;

        @Override
        public String name() {
            return "side_effect_test";
        }

        @Override
        public String description() {
            return "side effect test";
        }

        @Override
        public boolean requiresConfirmation() {
            return true;
        }

        @Override
        public AgentToolResult execute(AgentToolContext context, Map<String, Object> input) {
            calls++;
            return AgentToolResult.success(name(), Map.of("executed", true));
        }
    }
}
