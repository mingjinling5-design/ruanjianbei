package com.it.g.aifix.agent.tool;

import com.it.g.aifix.common.BusinessException;

import java.util.Map;

final class AgentToolInputs {

    private AgentToolInputs() {
    }

    static String requiredString(Map<String, Object> input, String key, String message) {
        String value = string(input, key);
        if (value == null) {
            throw BusinessException.badRequest(message);
        }
        return value;
    }

    static String string(Map<String, Object> input, String key) {
        Object value = value(input, key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).strip();
        return text.isBlank() ? null : text;
    }

    static Long longValue(Map<String, Object> input, String key) {
        Object value = value(input, key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = string(input, key);
        if (text == null) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException exception) {
            throw BusinessException.badRequest(key + " 必须是数字");
        }
    }

    static Integer intValue(Map<String, Object> input, String key, Integer fallback, int min, int max) {
        Object value = value(input, key);
        if (value == null) {
            return fallback;
        }
        int result;
        if (value instanceof Number number) {
            result = number.intValue();
        } else {
            try {
                result = Integer.parseInt(String.valueOf(value).strip());
            } catch (NumberFormatException exception) {
                throw BusinessException.badRequest(key + " 必须是数字");
            }
        }
        if (result < min) {
            return min;
        }
        return Math.min(result, max);
    }

    private static Object value(Map<String, Object> input, String key) {
        if (input == null || key == null) {
            return null;
        }
        return input.get(key);
    }
}
