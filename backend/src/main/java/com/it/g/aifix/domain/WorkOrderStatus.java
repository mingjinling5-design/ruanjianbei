package com.it.g.aifix.domain;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Single source of truth for the work-order state machine.
 *
 * The accepted timestamp is part of the state contract: once a work order has
 * been accepted, an old pre-migration status such as 待接单 must not be exposed
 * to one client while another client renders it as 处理中.
 */
public final class WorkOrderStatus {

    public static final String UNASSIGNED = "待分派";
    public static final String ASSIGNED = "待接单";
    public static final String PENDING = "待处理";
    public static final String PROCESSING = "处理中";
    public static final String PAUSED = "已暂停";
    public static final String WAITING_PARTS = "等待备件";
    public static final String CONFIRMING = "待确认";
    public static final String COMPLETED = "已完成";
    public static final String CLOSED = "已关闭";

    private static final Map<String, Integer> PROGRESS = Map.of(
            UNASSIGNED, 5,
            ASSIGNED, 10,
            PENDING, 20,
            PROCESSING, 55,
            PAUSED, 55,
            WAITING_PARTS, 55,
            CONFIRMING, 90,
            COMPLETED, 100,
            CLOSED, 100
    );

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("PENDING_ASSIGNMENT", UNASSIGNED),
            Map.entry("UNASSIGNED", UNASSIGNED),
            Map.entry("ASSIGNED", ASSIGNED),
            Map.entry("PENDING_ACCEPT", ASSIGNED),
            Map.entry("PENDING", PENDING),
            Map.entry("PROCESSING", PROCESSING),
            Map.entry("IN_PROGRESS", PROCESSING),
            Map.entry("PAUSED", PAUSED),
            Map.entry("WAITING_PARTS", WAITING_PARTS),
            Map.entry("CONFIRMING", CONFIRMING),
            Map.entry("TO_CONFIRM", CONFIRMING),
            Map.entry("COMPLETED", COMPLETED),
            Map.entry("CLOSED", CLOSED)
    );

    private static final Set<String> ACCEPTED_LEGACY_STATUSES = Set.of(UNASSIGNED, ASSIGNED, PENDING);

    private WorkOrderStatus() {
    }

    public static String normalize(Object value, Object acceptedAt) {
        return normalize(value, acceptedAt, PENDING);
    }

    public static String normalize(Object value, Object acceptedAt, String fallback) {
        String raw = value == null ? "" : String.valueOf(value).trim();
        String alias = ALIASES.get(raw.toUpperCase(Locale.ROOT));
        String status = alias != null ? alias : raw;
        if (!PROGRESS.containsKey(status)) {
            status = PROGRESS.containsKey(fallback) ? fallback : PENDING;
        }
        if (hasValue(acceptedAt) && ACCEPTED_LEGACY_STATUSES.contains(status)) {
            return PROCESSING;
        }
        return status;
    }

    public static int progress(Object value, Object explicitProgress, Object acceptedAt) {
        String status = normalize(value, acceptedAt);
        Integer mapped = PROGRESS.get(status);
        if (mapped != null) {
            return mapped;
        }
        if (explicitProgress == null) {
            return 0;
        }
        try {
            return Math.max(0, Math.min(100, (int) Math.round(Double.parseDouble(String.valueOf(explicitProgress)))));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    public static boolean isClosed(String value) {
        String status = normalize(value, null);
        return CLOSED.equals(status) || COMPLETED.equals(status);
    }

    private static boolean hasValue(Object value) {
        return value != null && !String.valueOf(value).trim().isEmpty();
    }
}
