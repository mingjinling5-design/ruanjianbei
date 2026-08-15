package com.it.g.aifix.service.ai;

import com.it.g.aifix.dto.RagEvidence;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 判断一轮 RAG 回答是否值得"采纳到工单"。
 * 纯启发式、零模型调用：仅当回答基于证据、非降级、且包含可沉淀内容（编号步骤/参数值）时返回 true，
 * 由 done 事件下发 canAdopt 供前端决定是否展示"采纳到工单"入口。
 */
public final class AdoptabilityJudge {

    private static final Pattern STEP_PATTERN = Pattern.compile("(?s).*\\n\\s*\\d+[.、)）]\\s+\\S.*");
    private static final Pattern PARAM_PATTERN = Pattern.compile(
            "\\d+(?:\\.\\d+)?\\s*(N·m|kN·m|N\\.m|mm|cm|℃|°C|kPa|MPa|bar|Ω|kΩ|rpm|Hz|kHz|kg|g|L|A|V|W|kW)");
    private static final Pattern DEGRADED_PATTERN = Pattern.compile(
            "打开下方引用原文复核|未检索到可核验的维修依据|原文片段不足以|纯检索模式|已停止生成|暂时无法完成分析");
    private static final int MIN_ADOPT_CHARS = 100;

    private AdoptabilityJudge() {
    }

    public static boolean canAdopt(String answer, List<RagEvidence> references, String intent) {
        if (!"DEVICE".equals(intent) || answer == null || answer.isBlank()) {
            return false;
        }
        if (references == null || references.isEmpty()) {
            return false;
        }
        if (DEGRADED_PATTERN.matcher(answer).find()) {
            return false;
        }
        if (STEP_PATTERN.matcher(answer).find() || PARAM_PATTERN.matcher(answer).find()) {
            return true;
        }
        return answer.length() >= MIN_ADOPT_CHARS;
    }
}
