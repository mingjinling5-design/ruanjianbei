package com.it.g.aifix.agent.tool;

import com.it.g.aifix.common.ApiErrorCode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class AgentToolRegistry {

    private final Map<String, AgentTool> tools;

    public AgentToolRegistry(List<AgentTool> tools) {
        Map<String, AgentTool> registered = new LinkedHashMap<>();
        for (AgentTool tool : tools == null ? List.<AgentTool>of() : tools) {
            AgentTool previous = registered.putIfAbsent(tool.name(), tool);
            if (previous != null) {
                throw new IllegalStateException("Duplicate agent tool name: " + tool.name());
            }
        }
        this.tools = Map.copyOf(registered);
    }

    public Optional<AgentTool> getTool(String toolName) {
        if (toolName == null || toolName.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(tools.get(toolName.strip()));
    }

    public List<AgentToolDescriptor> listTools() {
        List<AgentToolDescriptor> descriptors = new ArrayList<>();
        for (AgentTool tool : tools.values()) {
            descriptors.add(AgentToolDescriptor.from(tool));
        }
        return descriptors.stream()
                .sorted(Comparator.comparing(AgentToolDescriptor::name))
                .toList();
    }

    public AgentToolResult execute(String toolName, AgentToolContext context, Map<String, Object> input) {
        return getTool(toolName)
                .map(tool -> {
                    if (tool.requiresConfirmation()) {
                        return AgentToolResult.confirmationRequired(
                                tool.name(),
                                "该工具存在业务副作用，必须先创建确认记录，用户确认后才能执行",
                                Map.of("toolName", tool.name(), "status", "WAITING_CONFIRMATION")
                        );
                    }
                    return tool.execute(context, input);
                })
                .orElseGet(() -> AgentToolResult.failure(
                        toolName,
                        ApiErrorCode.BAD_REQUEST,
                        "未知工具：" + (toolName == null ? "" : toolName)
                ));
    }
}
