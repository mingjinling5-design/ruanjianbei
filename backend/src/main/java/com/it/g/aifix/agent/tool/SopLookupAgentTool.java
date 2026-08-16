package com.it.g.aifix.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.ApiErrorCode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.service.SopService;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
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
        return "按设备型号、检修等级（级联设备族/任务类型/通用安全基线）查询已发布的SOP模板";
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
            String deviceFamily = input.get("deviceFamily") == null ? null : String.valueOf(input.get("deviceFamily")).strip();
            String taskType = input.get("taskType") == null ? null : String.valueOf(input.get("taskType")).strip();
            Map<String, Object> template = sopService.getTemplate(deviceModel, inspectionLevel, deviceFamily, taskType);
            boolean missing = Boolean.TRUE.equals(template.get("missing"));
            return AgentToolResult.success(name(),
                    missing ? "未找到正式模板，已启用通用安全基线（缺失）" : "已载入 SOP 模板",
                    toOutput(template));
        } catch (BusinessException exception) {
            return AgentToolResult.failure(name(), exception.getCode(), exception.getMessage());
        } catch (Exception exception) {
            return AgentToolResult.failure(name(), ApiErrorCode.INTERNAL_SERVER_ERROR, "SOP 查询工具执行失败");
        }
    }

    /**
     * 输出统一为 Map（而非 record），供编排器 isSopResultMissing 与前端 fillSopFromAgent 直接读取：
     * missing=true 表示"模板缺失→通用安全基线"，编排器据此触发 AI 在基线之上生成建议草案。
     */
    private Map<String, Object> toOutput(Map<String, Object> template) {
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("templateId", template.get("templateId"));
        output.put("templateCode", template.get("templateCode"));
        output.put("title", template.get("title"));
        output.put("deviceId", template.get("deviceId"));
        output.put("deviceModel", template.get("deviceModel"));
        output.put("inspectionLevel", template.get("inspectionLevel"));
        output.put("version", template.get("version"));
        output.put("stepCount", template.get("stepCount"));
        output.put("content", template.get("steps"));
        output.put("templateStatus", template.get("templateStatus"));
        output.put("status", template.get("status"));
        output.put("sourceLabel", template.get("sourceLabel"));
        output.put("sourceLevel", template.get("sourceLevel"));
        output.put("missing", Boolean.TRUE.equals(template.get("missing")));
        return output;
    }
}
