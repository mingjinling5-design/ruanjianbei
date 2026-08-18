package com.it.g.aifix.agent.tool;

import com.it.g.aifix.common.ApiErrorCode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.service.WorkOrderService;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class WorkOrderSubmitAgentTool implements AgentTool {

    public static final String TOOL_NAME = "work_order_submit";

    private final WorkOrderService workOrderService;

    public WorkOrderSubmitAgentTool(WorkOrderService workOrderService) {
        this.workOrderService = workOrderService;
    }

    @Override
    public String name() {
        return TOOL_NAME;
    }

    @Override
    public String description() {
        return "智能新建并提交正式维修工单，存在落库副作用，必须人工确认后执行";
    }

    @Override
    public boolean requiresConfirmation() {
        return true;
    }

    @Override
    public AgentToolResult execute(AgentToolContext context, Map<String, Object> input) {
        try {
            if (context == null || context.userId() == null) {
                throw BusinessException.unauthorized("用户未登录");
            }
            Map<String, Object> request = new LinkedHashMap<>(input == null ? Map.of() : input);
            request.putIfAbsent("source", "AI Agent 确认提交");
            request.putIfAbsent("contact", context.role() == null ? "当前用户" : context.role());
            request.putIfAbsent("metadata", Map.of(
                    "runId", context.runId() == null ? "" : context.runId(),
                    "confirmedUserId", context.userId()
            ));
            Map<String, Object> workOrder = workOrderService.smartSubmit(request);
            return AgentToolResult.success(name(), "工单已确认并提交", workOrder);
        } catch (BusinessException exception) {
            return AgentToolResult.failure(name(), exception.getCode(), exception.getMessage());
        } catch (Exception exception) {
            return AgentToolResult.failure(name(), ApiErrorCode.INTERNAL_SERVER_ERROR, "工单提交工具执行失败");
        }
    }
}
