package com.it.g.aifix.service.ai.rerank;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LocalLexicalRerankServiceTest {

    private final LocalLexicalRerankService service = new LocalLexicalRerankService(1024);

    @Test
    void promotesSemanticallyRelatedChineseCandidate() {
        RerankCandidate weather = new RerankCandidate("weather", "杭州天气和降雨概率", 0.9D);
        RerankCandidate maintenance = new RerankCandidate(
                "maintenance",
                "空压机异常振动时检查轴承磨损和联轴器对中",
                0.2D
        );

        List<RerankResult> results = service.rerank(
                "空压机振动应该检查轴承还是联轴器",
                List.of(weather, maintenance),
                2
        );

        assertThat(results).hasSize(2);
        assertThat(results.get(0).candidate().id()).isEqualTo("maintenance");
        assertThat(results.get(0).rank()).isEqualTo(1);
        assertThat(results.get(0).score()).isGreaterThan(results.get(1).score());
    }

    @Test
    void honorsTopKAndHandlesEmptyInput() {
        assertThat(service.rerank("query", List.of(), 3)).isEmpty();
        assertThat(service.rerank("", List.of(new RerankCandidate("1", "text", 1.0D)), 1)).isEmpty();

        List<RerankResult> result = service.rerank(
                "轴承温度",
                List.of(
                        new RerankCandidate("1", "轴承温度异常", 0.5D),
                        new RerankCandidate("2", "风扇检查", 0.4D)
                ),
                1
        );
        assertThat(result).hasSize(1);
    }
}
