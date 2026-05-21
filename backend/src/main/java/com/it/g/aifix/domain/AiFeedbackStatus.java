package com.it.g.aifix.domain;

/**
 * AI 反馈审核状态。
 */
public final class AiFeedbackStatus {

    public static final int PENDING = 0;
    public static final int APPROVED = 1;
    public static final int REJECTED = 2;

    private AiFeedbackStatus() {
    }

    public static String labelOf(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case PENDING -> "待审核";
            case APPROVED -> "已通过";
            case REJECTED -> "已驳回";
            default -> "未知";
        };
    }
}
