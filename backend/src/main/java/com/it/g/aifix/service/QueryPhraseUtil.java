package com.it.g.aifix.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 通用中文检修问句短语工具。
 *
 * <p>对“如何/怎么/请问/？”等口语前缀做清洗后，抽取通用的“动作+对象”短语，
 * 例如“如何安装发动机？” -&gt; “安装发动机”、“摩托车火花塞如何更换” -&gt; “更换/火花塞”。
 * 同时提供审核流程话术、编号步骤、目录行、数值单位等通用判定，供检索加权与降级答案抽取复用。
 * 该工具不允许包含任何具体型号、零件或业务词表。</p>
 */
public final class QueryPhraseUtil {

    private static final List<String> QUESTION_PREFIXES = List.of(
            "请问", "如何", "怎么", "怎样", "咋", "为什么", "为何", "是否",
            "能不能", "可以", "应该", "该", "请", "想", "要", "帮我", "帮"
    );
    private static final List<String> QUESTION_MIDDLE_SUFFIXES = List.of(
            "请问", "如何", "怎么", "怎样", "咋", "为什么", "为何", "是否", "能不能",
            "吗", "呢", "啊", "呀", "？", "?", "！", "!", "。", "，", ",", "：", ":"
    );

    /** 通用检修动作词表（不含型号/零件名）。 */
    private static final List<String> MAINTENANCE_VERBS = List.of(
            "安装", "更换", "拆卸", "拆除", "拆装", "检查", "检测", "调整", "调节", "校准",
            "清洗", "清洁", "加注", "添加", "紧固", "拧紧", "松开", "润滑", "维护", "保养",
            "修理", "维修", "组装", "装配", "调试", "测量", "设置", "排查", "处理", "修复",
            "复位", "恢复", "启动", "停机", "断电", "接线", "配线", "检修", "拆检", "复装"
    );

    /** 审核/反馈流程话术，命中说明该内容更像审核流水而非可执行结论。 */
    private static final List<String> FEEDBACK_FLOW_PHRASES = List.of(
            "当前知识库无直接证据",
            "可沉淀为知识库经验",
            "请审核该回答",
            "是否生成作业指导",
            "请补充设备型号",
            "建议以现场手册复核",
            "以现场手册和具备资质人员复核",
            "系统已进入保守降级模式",
            "请在反馈中补充",
            "原文片段不足以直接给出",
            "请打开下方引用原文复核",
            "等待管理员审核",
            "待管理员审核"
    );

    private static final Pattern NUMBERED_STEP_PATTERN = Pattern.compile(
            "^\\s*\\d+\\s*[.、)）]\\s*\\S+.*"
    );
    private static final Pattern TOC_LINE_PATTERN = Pattern.compile(
            "(?i)^\\s*(目录|目\\s*录|contents)\\s*$"
    );
    private static final Pattern HEADING_ONLY_LINE_PATTERN = Pattern.compile(
            "^\\s*第[一二三四五六七八九十百千0-9]+[章节篇]\\s+\\S+\\s*$"
    );
    private static final Pattern SECTION_HEADING_LINE_PATTERN = Pattern.compile(
            "^\\s*(?:(?:\\d+\\.){1,3}\\d+|[一二三四五六七八九十百千]+[、.])\\s+\\S(?:.*\\S)?\\s*$"
    );
    private static final Pattern NUMERIC_UNIT_PATTERN = Pattern.compile(
            "(?i)\\d+(?:\\.\\d+)?\\s*(?:n\\s*[·.×x]?\\s*m|mm|cm|mpa|bar|psi|v|a|kw|w|rpm|r/min|%|℃|°c|牛·米|牛米|毫米|伏|安|千瓦)"
    );
    private static final Pattern CJK_RUN_PATTERN = Pattern.compile("[\\p{IsHan}]+");

    private QueryPhraseUtil() {
    }

    public record Phrase(String cleaned, String verb, String object) {

        public boolean hasVerb() {
            return verb != null && !verb.isBlank();
        }

        /** 对象词尾：长名词只取尾部 4 字（如“摩托车火花塞”取“火花塞”），便于行内子串匹配。 */
        public String objectTail() {
            if (object == null || object.isBlank()) {
                return "";
            }
            return object.length() <= 4 ? object : object.substring(object.length() - 4);
        }

        /** 连续同现的完整短语（动作+对象或对象+动作）。 */
        public String contiguousPhrase() {
            if (!hasVerb() || object == null || object.isBlank()) {
                return "";
            }
            return verb + object;
        }

        public boolean isBlank() {
            return (cleaned == null || cleaned.isBlank()) && !hasVerb();
        }
    }

    /**
     * 从用户问句中抽取通用“动作+对象”短语。无动作词时返回清洗后的整句。
     */
    public static Phrase extractPhrase(String query) {
        String text = normalizeQuestion(query);
        if (text.isBlank()) {
            return new Phrase("", "", "");
        }

        for (String verb : MAINTENANCE_VERBS) {
            int verbIndex = text.indexOf(verb);
            if (verbIndex < 0) {
                continue;
            }
            String after = text.substring(verbIndex + verb.length());
            String objectAfter = firstNounRun(after);
            if (objectAfter != null) {
                return new Phrase(text, verb, objectAfter);
            }
            String before = text.substring(0, verbIndex);
            String objectBefore = lastNounRun(before);
            return new Phrase(text, verb, objectBefore == null ? "" : objectBefore);
        }
        return new Phrase(text, "", "");
    }

    /**
     * 清洗问句用于检索/重排：去掉“请问/如何/怎么/是否/呢/吗/？”等口语词，
     * 去掉设备上下文行，返回可做词法相似度计算的用户问题原文。
     */
    public static String normalizeQuestion(String query) {
        if (query == null || query.isBlank()) {
            return "";
        }
        String text = normalize(query.strip());
        int deviceModelMarker = text.indexOf("设备型号：");
        if (deviceModelMarker > 0) {
            text = text.substring(0, deviceModelMarker).strip();
        }
        int deviceNameMarker = text.indexOf("设备名称：");
        if (deviceNameMarker > 0) {
            text = text.substring(0, deviceNameMarker).strip();
        }
        text = stripQuestionMarks(text);
        for (String middle : QUESTION_MIDDLE_SUFFIXES) {
            text = text.replace(middle, "");
        }
        return text.replaceAll("\\s+", " ").strip();
    }

    /** 设备上下文行（设备型号：…）不作为问句内容参与短语抽取。 */
    private static void stripDeviceContextBlock(String text) {
        // no-op placeholder to keep intent explicit; device block is appended after the question
    }

    private static String stripQuestionMarks(String text) {
        String stripped = text;
        while (stripped.endsWith("？") || stripped.endsWith("?") || stripped.endsWith("！")
                || stripped.endsWith("!") || stripped.endsWith("。")) {
            stripped = stripped.substring(0, stripped.length() - 1).strip();
        }
        return stripped;
    }

    /** 动词后紧跟的第一个中文名词串（含间隔“的/地/。”等），最多 10 字。 */
    private static String firstNounRun(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String candidate = text.split("[\\s，。！？；、,.?!;:：\\n\\r]|$", 2)[0];
        if (candidate.startsWith("的") || candidate.startsWith("地") || candidate.startsWith("之")) {
            candidate = candidate.substring(1);
        }
        if (candidate.isBlank()) {
            return null;
        }
        return candidate.length() > 10 ? candidate.substring(0, 10) : candidate;
    }

    /** 动词前紧邻的中文名词串（取最后一个中文段），最多 10 字。 */
    private static String lastNounRun(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String candidate = text;
        int tail = text.length() - 1;
        while (tail >= 0 && (text.charAt(tail) == '的' || text.charAt(tail) == '地'
                || text.charAt(tail) == '之')) {
            tail--;
        }
        if (tail >= 0) {
            candidate = text.substring(0, tail + 1);
        }
        if (candidate.isBlank()) {
            return null;
        }
        return candidate.length() > 10 ? candidate.substring(candidate.length() - 10) : candidate;
    }

    /**
     * 判断文本是否包含审核流程话术。
     */
    public static boolean hasFeedbackFlowPhrase(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalized = normalize(text);
        for (String phrase : FEEDBACK_FLOW_PHRASES) {
            if (normalized.contains(phrase)) {
                return true;
            }
        }
        return false;
    }

    /** 判断一行是否为编号步骤（“1.”、“2、”等开头）。 */
    public static boolean isNumberedStep(String line) {
        return line != null && NUMBERED_STEP_PATTERN.matcher(line).matches();
    }

    /** 判断一行是否为纯目录行。 */
    public static boolean isTocLine(String line) {
        return line != null && TOC_LINE_PATTERN.matcher(line).matches();
    }

    /** 判断一行是否为“第X章/节 标题”式的纯章节标题。 */
    public static boolean isHeadingOnlyLine(String line) {
        return line != null && HEADING_ONLY_LINE_PATTERN.matcher(line).matches();
    }

    /** 判断一行是否为数字/中文编号的小节标题（如“1.2 检查火花塞”）。 */
    public static boolean isSectionHeadingLine(String line) {
        return line != null && SECTION_HEADING_LINE_PATTERN.matcher(line).matches();
    }

    /** 判断一行是否包含数值+单位（扭矩、间隙等通用参数行）。 */
    public static boolean hasNumericUnit(String line) {
        return line != null && NUMERIC_UNIT_PATTERN.matcher(line).find();
    }

    /** 是否包含任一 2 字以上的中文词段或非空关键词。 */
    public static boolean containsAnyTerm(String line, String... terms) {
        if (line == null || line.isBlank() || terms == null) {
            return false;
        }
        String normalizedLine = normalize(line);
        for (String term : terms) {
            if (term == null || term.isBlank()) {
                continue;
            }
            String normalizedTerm = normalize(term);
            if (!normalizedTerm.isBlank() && normalizedLine.contains(normalizedTerm)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 对象词片段命中：正文包含完整对象、对象词尾，或对象的任意 2~4 字窗口。
     * 用于“摩托车火花塞如何更换”这类动作词前带长名词的问句，
     * 使正文中的“火花塞”也能命中对象“摩托车火花塞”。
     */
    public static boolean containsObjectFragment(String text, String object) {
        if (text == null || object == null || object.isBlank()) {
            return false;
        }
        if (text.contains(object)) {
            return true;
        }
        String tail = object.length() <= 4 ? object : object.substring(object.length() - 4);
        if (text.contains(tail)) {
            return true;
        }
        int maxWindow = Math.min(4, object.length());
        for (int window = 2; window <= maxWindow; window++) {
            for (int start = 0; start + window <= object.length(); start++) {
                if (text.contains(object.substring(start, start + window))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 提取一行内的中文词段（用于“同一行出现完整短语”判定）。 */
    public static List<String> cjkRuns(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return CJK_RUN_PATTERN.matcher(text).results()
                .map(match -> match.group())
                .toList();
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .strip();
    }
}
