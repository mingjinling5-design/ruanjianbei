package com.it.g.aifix.service;

import com.it.g.aifix.dto.RagEvidence;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class AiTrustService {

    private static final Pattern NUMBER_WITH_UNIT = Pattern.compile("\\d+(?:\\.\\d+)?\\s*(?:V|A|kV|mA|℃|°C|MPa|kPa|N·m|Nm|mm|rpm|Hz|伏|安|度|毫米|牛米)", Pattern.CASE_INSENSITIVE);
    private static final List<String> HIGH_RISK_TERMS = List.of(
            "带电", "送电", "短接", "拆除联锁", "屏蔽保护", "高压", "高温", "动火", "受限空间", "起重", "旋转部件"
    );
    private static final List<String> SAFETY_TERMS = List.of("停机", "断电", "挂牌", "上锁", "验电", "泄压", "防误启动", "PPE", "防护");

    public Map<String, Object> evaluate(String question, String answer, List<RagEvidence> evidences, boolean degraded) {
        String safeQuestion = text(question);
        String safeAnswer = text(answer);
        List<RagEvidence> safeEvidences = evidences == null ? List.of() : evidences;
        List<String> warnings = new ArrayList<>();
        Set<String> sourceTypes = new LinkedHashSet<>();
        safeEvidences.forEach(evidence -> {
            if (evidence != null && evidence.evidenceType() != null) sourceTypes.add(evidence.evidenceType().name());
            if (evidence != null && evidence.metadata() != null && evidence.metadata().get("source") != null) {
                sourceTypes.add(String.valueOf(evidence.metadata().get("source")));
            }
        });

        boolean highRiskQuestion = containsAny(safeQuestion, HIGH_RISK_TERMS);
        boolean highRiskAnswer = containsAny(safeAnswer, HIGH_RISK_TERMS);
        boolean safetyCovered = containsAny(safeAnswer, SAFETY_TERMS);
        boolean numericClaim = NUMBER_WITH_UNIT.matcher(safeAnswer).find();
        int evidenceCount = safeEvidences.size();
        int confidence = 45;
        confidence += Math.min(35, evidenceCount * 8);
        if (degraded) confidence -= 15;
        if (numericClaim && evidenceCount == 0) {
            confidence -= 20;
            warnings.add("回答包含具体参数，但没有可核验的知识库证据");
        }
        if ((highRiskQuestion || highRiskAnswer) && !safetyCovered) {
            confidence -= 25;
            warnings.add("涉及高风险操作，但安全隔离提醒不足");
        }
        if (evidenceCount == 0) warnings.add("当前回答缺少知识库引用，应以设备手册和现场规程为准");
        if (degraded) warnings.add("外部模型不可用，当前为检索降级模式");
        confidence = Math.max(0, Math.min(100, confidence));
        String riskLevel = highRiskQuestion || highRiskAnswer ? "HIGH" : numericClaim || evidenceCount == 0 ? "MEDIUM" : "LOW";
        boolean requiresConfirmation = "HIGH".equals(riskLevel) || confidence < 60 || (numericClaim && evidenceCount < 1);
        if (requiresConfirmation) warnings.add("执行前必须由具备资质的维修人员人工确认");

        return Map.of(
                "confidence", confidence,
                "riskLevel", riskLevel,
                "evidenceCount", evidenceCount,
                "sourceTypes", List.copyOf(sourceTypes),
                "hasNumericClaim", numericClaim,
                "safetyCovered", safetyCovered,
                "requiresHumanConfirmation", requiresConfirmation,
                "warnings", warnings
        );
    }

    private boolean containsAny(String text, List<String> terms) {
        String normalized = text.toLowerCase(Locale.ROOT);
        return terms.stream().anyMatch(term -> normalized.contains(term.toLowerCase(Locale.ROOT)));
    }

    private String text(String value) {
        return value == null ? "" : value.strip();
    }
}
