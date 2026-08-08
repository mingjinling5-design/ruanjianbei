package com.it.g.aifix.service.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 证据降级答案（仅模型调用失败且未输出任何 delta 时使用）必须是通用抽取：
 * 不得硬编码 DX-2025、风扇、温升等固定词，应能覆盖通用步骤型与参数型问题，
 * 且不得拼接明显无关证据的句子。
 */
class OpenAiCompatibleModelServiceEvidenceModeTest {

    @Test
    void evidenceModeAnswersTorqueFromMatchedEvidenceOnly() {
        OpenAiCompatibleModelService service = new OpenAiCompatibleModelService(
                null,
                null,
                new ObjectMapper(),
                null,
                null,
                Runnable::run
        );

        String answer = service.buildEvidenceModeAnswer(
                "风扇固定螺钉扭矩是多少？",
                new ChatGenerationOptions(null, List.of(), retrieval())
        );

        assertThat(answer)
                .contains("0.8 N·m")
                .contains("使用扭矩螺丝刀按 0.8 N·m 复核风扇固定螺钉")
                .contains("DX-2025 控制柜维护手册（演示）");
        assertThat(answer)
                .doesNotContain("轴承")
                .doesNotContain("联轴器")
                .doesNotContain("润滑状态");
    }

    @Test
    void evidenceModeAnswersTemperatureRiseWithEvidenceSteps() {
        OpenAiCompatibleModelService service = new OpenAiCompatibleModelService(
                null,
                null,
                new ObjectMapper(),
                null,
                null,
                Runnable::run
        );

        String answer = service.buildEvidenceModeAnswer(
                "风扇温升异常怎么处理？",
                new ChatGenerationOptions(null, List.of(), retrieval())
        );

        assertThat(answer)
                .contains("确认设备状态，必要时停机、断电、挂牌")
                .contains("先检查散热风扇运转状态")
                .contains("检查风扇线束和接插件")
                .contains("打开下方引用原文复核");
        assertThat(answer).doesNotContain("联轴器对中");
    }

    @Test
    void evidenceModeFallsBackToExplicitInsufficientMessageWhenNoEvidenceMatches() {
        OpenAiCompatibleModelService service = new OpenAiCompatibleModelService(
                null,
                null,
                new ObjectMapper(),
                null,
                null,
                Runnable::run
        );

        String answer = service.buildEvidenceModeAnswer(
                "如何校准光谱仪波长？",
                new ChatGenerationOptions(null, List.of(), retrieval())
        );

        assertThat(answer).contains("原文片段不足以直接给出具体参数或步骤");
        assertThat(answer).contains("DX-2025 控制柜维护手册（演示）");
    }

    private HybridRetrievalResponse retrieval() {
        RagEvidence evidence = new RagEvidence(
                RagEvidenceType.TEXT,
                6L,
                86L,
                null,
                "DX-2025 控制柜维护手册（演示）",
                evidenceContent(),
                null,
                null,
                0.96D,
                Map.of("source", "test")
        );
        return new HybridRetrievalResponse(
                "DX-2025 E03 温升异常先检查什么？",
                List.of(evidence),
                List.of(),
                List.of(evidence),
                0.96D
        );
    }

    private String evidenceContent() {
        return """
                DX-2025 控制柜维护手册（演示）

                章节 4.2 E03 温升异常排查
                故障代码：E03
                安全前置动作：
                1. 确认设备状态，必要时停机、断电、挂牌，并佩戴绝缘手套。
                2. 等待柜内高温部件冷却后再打开柜门。

                优先排查顺序：
                1. 先检查散热风扇运转状态，确认无卡滞、无异响、无反转。
                2. 检查风扇线束和接插件，确认无松动、烧蚀或接触不良。
                3. 检查进风口、滤网和散热片清洁度，必要时清理灰尘。
                4. 验证温控传感器读数，并与现场温度计结果对比。

                章节 4.3 风扇固定件维护
                风扇固定螺钉拧紧力矩：0.8 N·m。
                复核要求：使用扭矩螺丝刀按 0.8 N·m 复核风扇固定螺钉，避免过紧导致风扇壳体变形。
                """;
    }
}
