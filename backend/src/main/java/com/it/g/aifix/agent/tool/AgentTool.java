package com.it.g.aifix.agent.tool;

import java.util.Map;

public interface AgentTool {

    String name();

    String description();

    boolean requiresConfirmation();

    AgentToolResult execute(AgentToolContext context, Map<String, Object> input);
}
