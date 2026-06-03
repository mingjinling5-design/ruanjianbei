package com.it.g.aifix.agent.tool;

public record AgentToolDescriptor(
        String name,
        String description,
        boolean requiresConfirmation
) {
    public static AgentToolDescriptor from(AgentTool tool) {
        return new AgentToolDescriptor(tool.name(), tool.description(), tool.requiresConfirmation());
    }
}
