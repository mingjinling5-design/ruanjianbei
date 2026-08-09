package com.it.g.aifix.service.ai.visual;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalHttpVisualEmbeddingServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static String vector512() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 512; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(i * 0.001D);
        }
        return sb.toString();
    }

    @Test
    void imageEmbeddingPostsBase64AndParsesResponse() throws Exception {
        try (LocalVisualServer server = LocalVisualServer.ok("{\"embedding\":[" + vector512() + "]}")) {
            LocalHttpVisualEmbeddingService service = service(server.endpoint());

            List<Double> result = service.embedImage("data:image/png;base64,AAAA");

            assertThat(result).hasSize(512);
            assertThat(result.get(0)).isEqualTo(0.0D);
            assertThat(result.get(511)).isEqualTo(0.511D);
            JsonNode body = objectMapper.readTree(server.requestBody());
            assertThat(body.path("image").asText()).isEqualTo("data:image/png;base64,AAAA");
        }
    }

    @Test
    void textEmbeddingPostsTextAndParsesResponse() throws Exception {
        try (LocalVisualServer server = LocalVisualServer.ok("{\"embedding\":[" + vector512() + "]}")) {
            LocalHttpVisualEmbeddingService service = service(server.endpoint());

            List<Double> result = service.embedText("更换发动机机油滤清器");

            assertThat(result).hasSize(512);
            JsonNode body = objectMapper.readTree(server.requestBody());
            assertThat(body.path("text").asText()).isEqualTo("更换发动机机油滤清器");
        }
    }

    @Test
    void rejectsDimensionMismatch() throws Exception {
        try (LocalVisualServer server = LocalVisualServer.ok("{\"embedding\":[0.1,0.2,0.3]}")) {
            LocalHttpVisualEmbeddingService service = service(server.endpoint());

            assertThatThrownBy(() -> service.embedText("hello"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("dimension mismatch");
        }
    }

    @Test
    void throwsOnHttpError() throws Exception {
        try (LocalVisualServer server = LocalVisualServer.error(500, "boom")) {
            LocalHttpVisualEmbeddingService service = service(server.endpoint());

            assertThatThrownBy(() -> service.embedText("hello"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("HTTP 500");
        }
    }

    @Test
    void throwsOnMissingEmbeddingField() throws Exception {
        try (LocalVisualServer server = LocalVisualServer.ok("{\"data\":[]}")) {
            LocalHttpVisualEmbeddingService service = service(server.endpoint());

            assertThatThrownBy(() -> service.embedText("hello"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("no embedding");
        }
    }

    @Test
    void throwsOnBlankInput() {
        LocalHttpVisualEmbeddingService service = new LocalHttpVisualEmbeddingService(
                "http://127.0.0.1:1", 5, 512, objectMapper);

        assertThatThrownBy(() -> service.embedImage("  "))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("must not be blank");
        assertThatThrownBy(() -> service.embedText(null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    void supportsTextAndReportsDimensions() {
        LocalHttpVisualEmbeddingService service = new LocalHttpVisualEmbeddingService(null, 5, 512, objectMapper);

        assertThat(service.supportsText()).isTrue();
        assertThat(service.dimensions()).isEqualTo(512);
        assertThat(service.isAvailable()).isTrue();
    }

    private LocalHttpVisualEmbeddingService service(String endpoint) {
        return new LocalHttpVisualEmbeddingService(endpoint, 5, 512, objectMapper);
    }

    static class LocalVisualServer implements AutoCloseable {

        private final HttpServer server;
        private final AtomicReference<String> requestBody = new AtomicReference<>("");
        private final AtomicInteger requestCount = new AtomicInteger();

        static LocalVisualServer ok(String responseBody) {
            return new LocalVisualServer(200, responseBody);
        }

        static LocalVisualServer error(int statusCode, String responseBody) {
            return new LocalVisualServer(statusCode, responseBody);
        }

        LocalVisualServer(int statusCode, String responseBody) {
            try {
                this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to create local visual server", exception);
            }
            this.server.createContext("/", exchange -> {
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
            return "http://127.0.0.1:" + server.getAddress().getPort();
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
