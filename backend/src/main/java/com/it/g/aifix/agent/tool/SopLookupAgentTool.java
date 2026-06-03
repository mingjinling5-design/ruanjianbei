package com.it.g.aifix.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.ApiErrorCode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.service.SopService;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class SopLookupAgentTool implements AgentTool {

    public static final String TOOL_NAME = "sop_lookup";

    private final SopService sopService;
    private final ObjectMapper objectMapper;

    public SopLookupAgentTool(SopService sopService, ObjectMapper objectMapper) {
        this.sopService = sopService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return TOOL_NAME;
    }

    @Override
    public String description() {
        return "按设备型号和检修等级查询已启用的SOP模板";
    }

    @Override
    public boolean requiresConfirmation() {
        return false;
    }

    @Override
    public AgentToolResult execute(AgentToolContext context, Map<String, Object> input) {
        try {
            String deviceModel = AgentToolInputs.requiredString(input, "deviceModel", "deviceModel 不能为空");
            String inspectionLevel = AgentToolInputs.requiredString(input, "inspectionLevel", "inspectionLevel 不能为空");
            SopTemplate template = sopService.getTemplate(deviceModel, inspectionLevel);
            return AgentToolResult.success(name(), toOutput(template));
        } catch (BusinessException exception) {
            return AgentToolResult.failure(name(), exception.getCode(), exception.getMessage());
        } catch (Exception exception) {
            return AgentToolResult.failure(name(), ApiErrorCode.INTERNAL_SERVER_ERROR, "SOP 查询工具执行失败");
        }
    }

    private SopTemplateOutput toOutput(SopTemplate template) {
        return new SopTemplateOutput(
                template.getId(),
                template.getTemplateCode(),
                template.getTitle(),
                template.getDeviceId(),
                template.getDeviceModel(),
                template.getInspectionLevel(),
                template.getVersion(),
                template.getStepCount(),
                parseContent(template.getContentJson()),
                template.getTemplateStatus()
        );
    }

    private Object parseContent(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(contentJson, Object.class);
        } catch (Exception exception) {
            return contentJson;
        }
    }

    public record SopTemplateOutput(
            Long templateId,
            String templateCode,
            String title,
            Long deviceId,
            String deviceModel,
            String inspectionLevel,
            String version,
            Integer stepCount,
            Object content,
            Integer templateStatus
    ) {
    }
}
