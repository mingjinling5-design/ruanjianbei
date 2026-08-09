package com.it.g.aifix.service.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.config.AiProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenAiCompatibleModelServiceEmbeddingTest {

    @Test
    void embedTextsSendsSingleBatchRequestAndMapsByIndex() {
        CapturingService service = new CapturingService(
                aiProperties(),
                "{\"data\":[{\"index\":1,\"embedding\":[0.3,0.4]},{\"index\":0,\"embedding\":[0.1,0.2]}]}"
        );

        List<List<Double>> result = service.embedTexts(List.of("first", "second"));

        assertThat(service.capturedUrl()).endsWith("/v1/embeddings");
        assertThat(service.capturedBody()).contains("\"input\":[\"first\",\"second\"]");
        assertThat(result).containsExactly(List.of(0.1D, 0.2D), List.of(0.3D, 0.4D));
    }

    @Test
    void embedTextsReturnsEmptyForEmptyInput() {
        CapturingService service = new CapturingService(aiProperties(), "{}");

        assertThat(service.embedTexts(null)).isEmpty();
        assertThat(service.embedTexts(List.of())).isEmpty();
        assertThat(service.capturedUrl()).isNull();
    }

    private static AiProperties aiProperties() {
        return new AiProperties(
                "openai-compatible",
                null,
                new AiProperties.Capability("openai-compatible", null, "bge-m3", 1024, null, "https://***REMOVED***:31780/v1", null, null),
                null,
                null,
                null,
                null,
                null,
                new AiProperties.Providers(
                        null,
                        new AiProperties.OpenAiCompatibleProvider("test-key", "https://***REMOVED***:31780/v1", "bge-m3", 30, 2),
                        null,
                        null
                )
        );
    }

    private static class CapturingService extends OpenAiCompatibleModelService {
        private final String response;
        private String capturedUrl;
        private String capturedBody;

        CapturingService(AiProperties aiProperties, String response) {
            super(aiProperties, null, new ObjectMapper(), null, null, Runnable::run);
            this.response = response;
        }

        @Override
        protected String httpPost(String url, String apiKey, String bodyJson, boolean stream) {
            this.capturedUrl = url;
            this.capturedBody = bodyJson;
            return response;
        }

        String capturedUrl() {
            return capturedUrl;
        }

        String capturedBody() {
            return capturedBody;
        }
    }
}
