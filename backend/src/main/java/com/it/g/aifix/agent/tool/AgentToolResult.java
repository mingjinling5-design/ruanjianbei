package com.it.g.aifix.agent.tool;

import com.it.g.aifix.common.ApiErrorCode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record AgentToolResult(
        String toolName,
        boolean success,
        boolean confirmationRequired,
        Integer code,
        String message,
        Object data,
        Map<String, Object> metadata
) {
    public AgentToolResult {
        metadata = metadata == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
    }

    public static AgentToolResult success(String toolName, Object data) {
        return success(toolName, "成功", data);
    }

    public static AgentToolResult success(String toolName, String message, Object data) {
        return new AgentToolResult(
                toolName,
                true,
                false,
                ApiErrorCode.SUCCESS.getCode(),
                message,
                data,
                Map.of()
        );
    }

    public static AgentToolResult confirmationRequired(String toolName, String message, Object data) {
        return new AgentToolResult(
                toolName,
                true,
                true,
                ApiErrorCode.SUCCESS.getCode(),
                message,
                data,
                Map.of()
        );
    }

    public static AgentToolResult failure(String toolName, Integer code, String message) {
        return new AgentToolResult(toolName, false, false, code, sanitize(message), null, Map.of());
    }

    public static AgentToolResult failure(String toolName, ApiErrorCode errorCode, String message) {
        return failure(toolName, errorCode.getCode(), message == null || message.isBlank()
                ? errorCode.getDefaultMessage()
                : message);
    }

    private static String sanitize(String message) {
        if (message == null || message.isBlank()) {
            return ApiErrorCode.INTERNAL_SERVER_ERROR.getDefaultMessage();
        }
        return message.length() > 300 ? message.substring(0, 300) : message;
    }
}
