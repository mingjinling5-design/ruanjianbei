package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IntentClassificationServiceMotorcycleTest {

    @Test
    void classifiesMotorcycleEngineQuestionsAsDeviceMaintenance() {
        IntentClassificationService service = new IntentClassificationService(
                null,
                null,
                null,
                new ObjectMapper(),
                false,
                "qwen3-32b",
                true
        );

        assertThat(service.classify("摩托车发动机火花塞标准间隙和安装扭矩是多少？"))
                .isEqualTo(IntentClassificationService.Intent.DEVICE);
        assertThat(service.classify("摩托车发动机进气门和排气门的间隙标准值分别是多少？"))
                .isEqualTo(IntentClassificationService.Intent.DEVICE);
        assertThat(service.classify("精滤芯呢？"))
                .isEqualTo(IntentClassificationService.Intent.DEVICE);
    }
}
