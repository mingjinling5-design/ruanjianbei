package com.it.g.aifix.service.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LocalHashEmbeddingModelServiceTest {

    private final LocalHashEmbeddingModelService service = new LocalHashEmbeddingModelService(1024);

    @Test
    void createsDeterministicNormalizedVectorsWithConfiguredDimensions() {
        List<Double> first = service.embedText("DX-2025 E03 温升故障");
        List<Double> second = service.embedText("DX-2025 E03 温升故障");

        assertThat(first).hasSize(1024).containsExactlyElementsOf(second);
        assertThat(l2Norm(first)).isCloseTo(1.0D, within(0.000_001D));
    }

    @Test
    void ranksRelatedChineseMaintenanceTextAboveUnrelatedText() {
        List<Double> query = service.embedText("空压机异常振动应该检查轴承和联轴器");
        List<Double> related = service.embedText("空压机出现异常振动时检查轴承磨损、联轴器对中和地脚螺栓");
        List<Double> unrelated = service.embedText("杭州明天多云，午后有短时降雨，出门携带雨具");

        assertThat(cosine(query, related)).isGreaterThan(cosine(query, unrelated));
        assertThat(cosine(query, related)).isGreaterThan(0.2D);
    }

    @Test
    void normalizesCaseWidthAndWhitespace() {
        assertThat(service.embedText("  VF-800   OVERLOAD "))
                .containsExactlyElementsOf(service.embedText("vf-800 overload"));
    }

    private double cosine(List<Double> left, List<Double> right) {
        double dot = 0.0D;
        for (int index = 0; index < left.size(); index++) {
            dot += left.get(index) * right.get(index);
        }
        return dot;
    }

    private double l2Norm(List<Double> vector) {
        double sum = 0.0D;
        for (Double value : vector) {
            sum += value * value;
        }
        return Math.sqrt(sum);
    }

    private org.assertj.core.data.Offset<Double> within(double value) {
        return org.assertj.core.data.Offset.offset(value);
    }
}
