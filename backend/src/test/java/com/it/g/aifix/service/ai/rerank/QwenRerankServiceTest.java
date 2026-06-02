package com.it.g.aifix.service.ai.rerank;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class QwenRerankServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void qwen3RerankRequestBodyUsesInputParametersFormat() throws Exception {
        try (LocalRerankServer server = LocalRerankServer.ok("""
                {"output":{"results":[{"index":0,"relevance_score":0.91}]}}
                """)) {
            QwenRerankService service = service("qwen3-rerank", server.endpoint());

            service.rerank("reset relay", candidates(), 1);

            JsonNode body = objectMapper.readTree(server.requestBody());
            assertThat(body.path("model").asText()).isEqualTo("qwen3-rerank");
            assertThat(body.path("input").path("query").asText()).isEqualTo("reset relay");
            assertThat(body.path("input").path("documents")).hasSize(2);
            assertThat(body.path("input").path("documents").get(0).asText()).isEqualTo("Reset the overload relay.");
            assertThat(body.path("parameters").path("top_n").asInt()).isEqualTo(1);
            assertThat(body.path("parameters").path("return_documents").asBoolean()).isFalse();
            assertThat(body.has("query")).isFalse();
            assertThat(body.has("documents")).isFalse();
            assertThat(body.has("top_n")).isFalse();
        }
    }

    @Test
    void gteRerankRequestBodyUsesInputAndParameters() throws Exception {
        try (LocalRerankServer server = LocalRerankServer.ok("""
                {"output":{"results":[{"index":0,"relevance_score":0.91}]}}
                """)) {
            QwenRerankService service = service("gte-rerank-v2", server.endpoint());

            service.rerank("reset relay", candidates(), 2);

            JsonNode body = objectMapper.readTree(server.requestBody());
            assertThat(body.path("model").asText()).isEqualTo("gte-rerank-v2");
            assertThat(body.path("input").path("query").asText()).isEqualTo("reset relay");
            assertThat(body.path("input").path("documents")).hasSize(2);
            assertThat(body.path("input").path("documents").get(1).asText()).isEqualTo("Inspect pressure switch wiring.");
            assertThat(body.path("parameters").path("top_n").asInt()).isEqualTo(2);
            assertThat(body.path("parameters").path("return_documents").asBoolean()).isFalse();
            assertThat(body.has("query")).isFalse();
            assertThat(body.has("documents")).isFalse();
            assertThat(body.has("top_n")).isFalse();
        }
    }

    @Test
    void parsesTopLevelResultsWithScoreField() {
        try (LocalRerankServer server = LocalRerankServer.ok("""
                {"results":[{"index":1,"score":0.82},{"index":0,"score":0.35}]}
                """)) {
            QwenRerankService service = service("qwen3-rerank", server.endpoint());

            List<RerankResult> results = service.rerank("pressure switch", candidates(), 2);

            assertThat(results).hasSize(2);
            assertThat(results.get(0).candidate().id()).isEqualTo("TEXT:101");
            assertThat(results.get(0).score()).isEqualTo(0.82D);
            assertThat(results.get(0).rank()).isEqualTo(1);
            assertThat(results.get(1).candidate().id()).isEqualTo("TEXT:100");
        }
    }

    @Test
    void parsesOutputResultsWithRelevanceScoreField() {
        try (LocalRerankServer server = LocalRerankServer.ok("""
                {"output":{"results":[{"index":0,"relevance_score":0.93},{"index":1,"relevance_score":0.41}]}}
                """)) {
            QwenRerankService service = service("qwen3-rerank", server.endpoint());

            List<RerankResult> results = service.rerank("relay reset", candidates(), 2);

            assertThat(results).hasSize(2);
            assertThat(results.get(0).candidate().id()).isEqualTo("TEXT:100");
            assertThat(results.get(0).score()).isEqualTo(0.93D);
            assertThat(results.get(0).rank()).isEqualTo(1);
            assertThat(results.get(1).candidate().id()).isEqualTo("TEXT:101");
        }
    }

    private QwenRerankService service(String model, String endpoint) {
        return new QwenRerankService(
                "test-api-key",
                model,
                endpoint,
                5,
                0,
                objectMapper
        );
    }

    private List<RerankCandidate> candidates() {
        return List.of(
                new RerankCandidate("TEXT:100", "Reset the overload relay.", 0.72D),
                new RerankCandidate("TEXT:101", "Inspect pressure switch wiring.", 0.61D)
        );
    }

    static class LocalRerankServer implements AutoCloseable {

        private final HttpServer server;
        private final AtomicReference<String> requestBody = new AtomicReference<>("");
        private final AtomicInteger requestCount = new AtomicInteger();

        static LocalRerankServer ok(String responseBody) {
            return new LocalRerankServer(200, responseBody);
        }

        LocalRerankServer(int statusCode, String responseBody) {
            try {
                this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to create local rerank server", exception);
            }
            this.server.createContext("/rerank", exchange -> {
                requestCount.incrementAndGet();
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(statusCode, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            this.server.start();
        }

        String endpoint() {
            return "http://127.0.0.1:" + server.getAddress().getPort() + "/rerank";
        }

        String requestBody() {
            assertThat(requestCount.get()).isEqualTo(1);
            return requestBody.get();
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
