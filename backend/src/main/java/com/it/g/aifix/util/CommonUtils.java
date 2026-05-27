package com.it.g.aifix.util;

import java.util.List;
import java.util.Map;

/**
 * 通用工具方法集。
 *
 * <p>本类集中提供项目中多处重复出现的空值安全处理、类型转换等零依赖静态工具方法。
 * 来源：合并自 20+ 个 Service/Config 中各自定义的 private 副本（详见
 * {@code mvp_status_and_next_plan.md} C-7 / P1-9）。
 *
 * <p>所有方法均为纯函数，线程安全。迁移策略：新建代码统一使用本类；
 * 存量代码在去门面化重构时逐步替换。
 */
public final class CommonUtils {

    private CommonUtils() {
    }

    // ──────────── 字符串空值处理 ────────────

    /**
     * 返回第一个不为 {@code null} 且非空白的字符串。
     *
     * @param values 候选值，按优先级降序排列
     * @return 第一个有效值；全为空时返回 {@code null}
     */
    public static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    /**
     * 若字符串为 {@code null} 或空白则返回 {@code null}，否则去除首尾空白后返回。
     */
    public static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }

    /**
     * 若对象为 {@code null} 则返回空字符串，否则返回 {@link String#valueOf(Object)}。
     */
    public static String nullToEmpty(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /**
     * 判断字符串非 {@code null} 且非空白。
     */
    public static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    // ──────────── 安全数值转换 ────────────

    /**
     * 安全地将对象转为 {@link Long}。
     * 支持 {@link Number} 子类和字符串；输入为 {@code null} 或格式错误时返回 {@code null}。
     */
    public static Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 安全地将字符串解析为 {@link Long}。
     */
    public static Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 安全地将对象转为 {@link Integer}。
     */
    public static Integer asInteger(Object value) {
        Long longValue = asLong(value);
        return longValue == null ? null : longValue.intValue();
    }

    /**
     * 安全地将字符串解析为 {@link Integer}。
     */
    public static Integer parseInteger(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 将字符串解析为 {@code boolean}。
     * {@code "true"} / {@code "1"} / {@code "yes"}（不区分大小写）视为 {@code true}。
     */
    public static boolean parseBoolean(String value) {
        return value != null && ("true".equalsIgnoreCase(value) || "1".equals(value) || "yes".equalsIgnoreCase(value));
    }

    /**
     * 将字符串解析为可空的 {@link Boolean}。
     * 输入为 {@code null} 或空白时返回 {@code null}，用于区分"未传"与"传 false"。
     */
    public static Boolean parseOptionalBoolean(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return parseBoolean(value);
    }

    // ──────────── Map 安全写入 ────────────

    /**
     * 仅在 value 不为 {@code null} 时写入 Map。
     */
    public static void putIfNotNull(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    /**
     * 仅在 value 不为 {@code null} 且非空白时写入 Map。
     */
    public static void putIfNotBlank(Map<String, Object> target, String key, String value) {
        if (value != null && !value.isBlank()) {
            target.put(key, value);
        }
    }

    // ──────────── 数值边界处理 ────────────

    /**
     * 若值为 {@code null} 则返回 0。
     */
    public static long nullToZero(Long value) {
        return value == null ? 0L : value;
    }

    /**
     * 若值为 0 则返回 {@code null}，用于屏蔽 MyBatis 等框架的默认值。
     */
    public static Long zeroToNull(Long value) {
        return value != null && value == 0L ? null : value;
    }

    /**
     * 安全地将对象转为字符串；{@code null} 返回空字符串。
     */
    public static String asString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /**
     * 安全地将对象转为字符串；{@code null} 或空白字符串返回 {@code null}。
     */
    public static String asStringOrNull(Object value) {
        if (value == null) {
            return null;
        }
        String str = String.valueOf(value);
        return str.isBlank() ? null : str;
    }

    // ──────────── 安全对象布尔转换 ────────────

    /**
     * 安全地将对象转为 {@link Boolean}。
     * 支持 {@link Boolean} 实例和字符串；{@code "true"} / {@code "1"} / {@code "yes"} 视为 {@code true}。
     * 输入为 {@code null} 或空白字符串时返回 {@code null}。
     */
    public static Boolean asBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        if (text.isBlank()) {
            return null;
        }
        return parseBoolean(text);
    }

    // ──────────── 安全 List 转换 ────────────

    /**
     * 安全地将对象转为 {@code List<String>}。
     * 仅当对象为 {@link List} 时转换元素；否则返回 {@code null}。
     */
    @SuppressWarnings("unchecked")
    public static List<String> asStringList(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return null;
    }

    /**
     * 安全地将对象转为 {@code List<Long>}。
     * 仅当对象为 {@link List} 时转换元素，过滤掉无法解析或非正的值；否则返回 {@code null}。
     */
    @SuppressWarnings("unchecked")
    public static List<Long> asLongList(Object value) {
        if (value instanceof List<?> list) {
            return list.stream()
                    .map(CommonUtils::asLong)
                    .filter(v -> v != null && v > 0)
                    .toList();
        }
        return null;
    }
}