package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LocalLightweightInferenceServiceTest {

    private final LocalLightweightInferenceService service = new LocalLightweightInferenceService(
            new ObjectMapper(), false, "http://127.0.0.1:8091", 1
    );

    @Test
    void classifiesVibrationFaultWithoutExternalService() {
        Map<String, Object> result = service.classify("水泵轴承振动并伴随异响");

        assertThat(result.get("label")).isEqualTo("MECHANICAL_VIBRATION");
        assertThat(result.get("mode")).isEqualTo("RULE_ENGINE");
    }

    @Test
    void detectsOutOfRangeMeasurement() {
        Map<String, Object> result = service.anomaly(Map.of("value", 95, "max", 80));

        assertThat(result.get("anomaly")).isEqualTo(true);
        assertThat(result.get("label")).isEqualTo("OUT_OF_RANGE");
    }
}
