package com.it.g.aifix.domain;

import com.it.g.aifix.common.BusinessException;

import java.util.Set;

/**
 * AI feedback severity.
 */
public final class AiFeedbackSeverity {

    public static final String LOW = "LOW";
    public static final String MEDIUM = "MEDIUM";
    public static final String HIGH = "HIGH";
    public static final String CRITICAL = "CRITICAL";

    private static final Set<String> ALLOWED = Set.of(LOW, MEDIUM, HIGH, CRITICAL);

    private AiFeedbackSeverity() {
    }

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return MEDIUM;
        }
        String normalized = value.strip().toUpperCase();
        if (!ALLOWED.contains(normalized)) {
            throw BusinessException.badRequest("severity 不支持：" + value);
        }
        return normalized;
    }
}
