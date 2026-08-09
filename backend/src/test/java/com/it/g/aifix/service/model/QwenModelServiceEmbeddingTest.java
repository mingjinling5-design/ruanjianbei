package com.it.g.aifix.service.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.config.QwenProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class QwenModelServiceEmbeddingTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Test
    void textEmbeddingV4UsesTextEmbeddingEndpointAndDimension() throws Exception {
        CapturingQwenModelService service = new CapturingQwenModelService(aiProperties("text-embedding-v4", 1024));

        List<Double> embedding = service.embedText("火花塞如何更换");

        assertThat(embedding).containsExactly(0.1D, 0.2D);
        assertThat(service.endpoint()).contains("/embeddings/text-embedding/text-embedding");
        JsonNode body = OBJECT_MAPPER.readTree(service.body());
        assertThat(body.path("model").asText()).isEqualTo("text-embedding-v4");
        assertThat(body.path("input").path("texts").path(0).asText()).isEqualTo("火花塞如何更换");
        assertThat(body.path("input").has("contents")).isFalse();
        assertThat(body.path("parameters").path("dimension").asInt()).isEqualTo(1024);
    }

    @Test
    void legacyMultimodalEmbeddingModelUsesMultimodalEndpoint() throws Exception {
        CapturingQwenModelService service = new CapturingQwenModelService(aiProperties("tongyi-embedding-vision-flash-2026-03-06", null));

        service.embedText("火花塞如何更换");

        assertThat(service.endpoint()).contains("/embeddings/multimodal-embedding/multimodal-embedding");
        JsonNode body = OBJECT_MAPPER.readTree(service.body());
        assertThat(body.path("model").asText()).isEqualTo("tongyi-embedding-vision-flash-2026-03-06");
        assertThat(body.path("input").path("contents").path(0).path("text").asText()).isEqualTo("火花塞如何更换");
        assertThat(body.path("input").has("texts")).isFalse();
    }

    private static AiProperties aiProperties(String embeddingModel, Integer dimensions) {
        return new AiProperties(
                "qwen",
                null,
                new AiProperties.Capability("qwen", null, embeddingModel, dimensions, null, null, null, null),
                null,
                null,
                null,
                null,
                null,
                new AiProperties.Providers(
                        new AiProperties.QwenProvider("test-api-key", null, 5, 0),
                        null,
                        null,
                        null
                )
        );
    }

    private static class CapturingQwenModelService extends QwenModelService {
        private String endpoint;
        private String body;

        CapturingQwenModelService(AiProperties aiProperties) {
            super(aiProperties, qwenProperties(), null, OBJECT_MAPPER, Runnable::run);
        }

        @Override
        protected String callDashScopeEndpoint(String endpoint, String body) {
            this.endpoint = endpoint;
            this.body = body;
            return "{\"output\":{\"embeddings\":[{\"embedding\":[0.1,0.2]}]}}";
        }

        String endpoint() {
            return endpoint;
        }

        String body() {
            return body;
        }

        private static QwenProperties qwenProperties() {
            return new QwenProperties(
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    5,
                    0
            );
        }
    }
}
