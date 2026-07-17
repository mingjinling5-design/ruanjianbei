package com.it.g.aifix.service;

import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AiTrustServiceTest {

    private final AiTrustService service = new AiTrustService();

    @Test
    void highRiskAnswerWithoutSafetyRequiresHumanConfirmation() {
        Map<String, Object> result = service.evaluate("如何带电拆线", "直接带电拆除联锁", List.of(), false);

        assertThat(result.get("riskLevel")).isEqualTo("HIGH");
        assertThat(result.get("requiresHumanConfirmation")).isEqualTo(true);
        assertThat((Integer) result.get("confidence")).isLessThan(60);
    }

    @Test
    void evidenceAndSafetyImproveTrustResult() {
        RagEvidence evidence = new RagEvidence(RagEvidenceType.TEXT, 1L, 2L, null, "设备手册",
                "停机断电并挂牌上锁后检查轴承", null, 12, 0.9, Map.of("source", "manual"));

        Map<String, Object> result = service.evaluate("轴承异响如何检查", "先停机断电并挂牌，再依据手册检查轴承。", List.of(evidence), false);

        assertThat(result.get("evidenceCount")).isEqualTo(1);
        assertThat(result.get("safetyCovered")).isEqualTo(true);
        assertThat((Integer) result.get("confidence")).isGreaterThanOrEqualTo(50);
    }
}
