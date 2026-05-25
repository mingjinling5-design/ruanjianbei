package com.it.g.aifix.domain;

import com.it.g.aifix.common.BusinessException;

import java.util.Set;

/**
 * AI feedback classification.
 */
public final class AiFeedbackType {

    public static final String FACT_ERROR = "FACT_ERROR";
    public static final String SOURCE_ERROR = "SOURCE_ERROR";
    public static final String STEP_MISSING = "STEP_MISSING";
    public static final String SAFETY_RISK = "SAFETY_RISK";
    public static final String FORMAT_ISSUE = "FORMAT_ISSUE";
    public static final String RETRIEVAL_MISS = "RETRIEVAL_MISS";
    public static final String OTHER = "OTHER";

    private static final Set<String> ALLOWED = Set.of(
            FACT_ERROR,
            SOURCE_ERROR,
            STEP_MISSING,
            SAFETY_RISK,
            FORMAT_ISSUE,
            RETRIEVAL_MISS,
            OTHER
    );

    private AiFeedbackType() {
    }

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return OTHER;
        }
        String normalized = value.strip().toUpperCase();
        if (!ALLOWED.contains(normalized)) {
            throw BusinessException.badRequest("feedbackType 不支持：" + value);
        }
        return normalized;
    }
}
