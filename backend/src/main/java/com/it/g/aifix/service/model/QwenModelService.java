package com.it.g.aifix.service.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.QwenProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

@Service
public class QwenModelService implements LanguageModelService, EmbeddingModelService, VisionModelService {

    private static final String MOCK_CHAT_REPLY = "您好，我是设备检修智能助手。根据您的描述，建议先检查变频器负载、散热风道和报警代码，确认断电挂牌后再按标准流程排查。";

    private final QwenProperties qwenProperties;
    private final ObjectMapper objectMapper;
    private final ConversationContextService conversationContextService;
    private final HttpClient httpClient;

    public QwenModelService(
            QwenProperties qwenProperties,
            ObjectMapper objectMapper,
            ConversationContextService conversationContextService
    ) {
        this.qwenProperties = qwenProperties;
        this.objectMapper = objectMapper;
        this.conversationContextService = conversationContextService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(qwenProperties.timeoutSeconds()))
                .build();
    }

    @Override
    public String chat(String conversationId, String prompt) {
        if (!hasApiKey()) {
            conversationContextService.appendExchange(conversationId, prompt, MOCK_CHAT_REPLY);
            return MOCK_CHAT_REPLY;
        }
        Map<String, Object> body = Map.of(
                "model", qwenProperties.chatModel(),
                "messages", conversationContextService.buildMessages(conversationId, prompt)
        );
        JsonNode root = postJson("/chat/completions", body);
        String answer = root.path("choices").path(0).path("message").path("content").asText();
        conversationContextService.appendExchange(conversationId, prompt, answer);
        return answer;
    }

    @Override
    public SseEmitter streamChat(String conversationId, String prompt) {
        SseEmitter emitter = new SseEmitter(qwenProperties.timeoutSeconds() * 1000L);
        CompletableFuture.runAsync(() -> doStreamChat(emitter, conversationId, prompt));
        return emitter;
    }

    @Override
    public List<Double> embedText(String text) {
        if (!hasApiKey()) {
            throw new BusinessException("未配置DASHSCOPE_API_KEY，无法调用千问向量模型");
        }
        Map<String, Object> body = Map.of(
                "model", qwenProperties.embeddingModel(),
                "input", text
        );
        JsonNode root = postJson("/embeddings", body);
        JsonNode embeddingNode = root.path("data").path(0).path("embedding");
        List<Double> embedding = new ArrayList<>();
        for (JsonNode value : embeddingNode) {
            embedding.add(value.asDouble());
        }
        return embedding;
    }

    @Override
    public String extractTextFromImage(String imageUrl, String prompt) {
        if (!hasApiKey()) {
            return "未配置DASHSCOPE_API_KEY，无法调用千问视觉模型。";
        }
        String finalPrompt = prompt == null || prompt.isBlank()
                ? "请识别图片中的设备信息、铭牌文字、故障现象和可见风险点。"
                : prompt;
        Map<String, Object> body = Map.of(
                "model", qwenProperties.visionModel(),
                "messages", List.of(Map.of(
                        "role", "user",
                        "content", List.of(
                                Map.of("type", "image_url", "image_url", Map.of("url", imageUrl)),
                                Map.of("type", "text", "text", finalPrompt)
                        )
                ))
        );
        JsonNode root = postJson("/chat/completions", body);
        return root.path("choices").path(0).path("message").path("content").asText();
    }

    private void doStreamChat(SseEmitter emitter, String conversationId, String prompt) {
        if (!hasApiKey()) {
            for (String chunk : MOCK_CHAT_REPLY.split("(?<=。|，)")) {
                send(emitter, chunk);
                sleep(180);
            }
            conversationContextService.appendExchange(conversationId, prompt, MOCK_CHAT_REPLY);
            emitter.complete();
            return;
        }
        Map<String, Object> body = Map.of(
                "model", qwenProperties.chatModel(),
                "stream", true,
                "messages", conversationContextService.buildMessages(conversationId, prompt)
        );

        try {
            HttpRequest request = buildRequest("/chat/completions", body);
            HttpResponse<Stream<String>> response = httpClient.send(request, HttpResponse.BodyHandlers.ofLines());
            if (response.statusCode() >= 400) {
                sendAndComplete(emitter, "千问模型服务暂时不可用，请稍后重试。");
                return;
            }
            StringBuilder answer = new StringBuilder();
            try (Stream<String> lines = response.body()) {
                lines.filter(line -> line.startsWith("data:"))
                        .map(line -> line.substring("data:".length()).trim())
                        .takeWhile(data -> !"[DONE]".equals(data))
                        .map(this::extractDeltaContent)
                        .filter(content -> content != null && !content.isBlank())
                        .forEach(content -> {
                            answer.append(content);
                            send(emitter, content);
                        });
            }
            conversationContextService.appendExchange(conversationId, prompt, answer.toString());
            emitter.complete();
        } catch (Exception exception) {
            sendAndComplete(emitter, "千问模型连接中断，请稍后重试。");
        }
    }

    private JsonNode postJson(String path, Map<String, Object> body) {
        int retryLimit = Math.max(0, qwenProperties.maxRetries());
        for (int attempt = 0; attempt <= retryLimit; attempt++) {
            try {
                HttpResponse<String> response = httpClient.send(buildRequest(path, body), HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() < 400) {
                    return objectMapper.readTree(response.body());
                }
            } catch (Exception exception) {
                if (attempt == retryLimit) {
                    throw new BusinessException(500, "千问模型调用失败");
                }
            }
        }
        throw new BusinessException(500, "千问模型服务暂时不可用");
    }

    private HttpRequest buildRequest(String path, Map<String, Object> body) throws Exception {
        return HttpRequest.newBuilder()
                .uri(URI.create(qwenProperties.baseUrl() + path))
                .timeout(Duration.ofSeconds(qwenProperties.timeoutSeconds()))
                .header("Authorization", "Bearer " + qwenProperties.apiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
    }

    private String extractDeltaContent(String data) {
        try {
            JsonNode root = objectMapper.readTree(data);
            return root.path("choices").path(0).path("delta").path("content").asText();
        } catch (Exception exception) {
            return null;
        }
    }

    private void sendAndComplete(SseEmitter emitter, String data) {
        send(emitter, data);
        emitter.complete();
    }

    private void send(SseEmitter emitter, String data) {
        try {
            emitter.send(SseEmitter.event().name("message").data(data));
        } catch (Exception exception) {
            emitter.completeWithError(exception);
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean hasApiKey() {
        return qwenProperties.apiKey() != null && !qwenProperties.apiKey().isBlank();
    }
}
