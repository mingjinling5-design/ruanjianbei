package com.it.g.aifix.service.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.PromptTemplateService;
import com.it.g.aifix.service.SseEventStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class OpenAiCompatibleModelService implements LanguageModelService, EmbeddingModelService, VisionModelService {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleModelService.class);

    private static final String FALLBACK_VISION_PROMPT = "请识别图片中的设备信息、铭牌文字、故障现象和可见风险点。";

    private final AiProperties aiProperties;
    private final ConversationContextService conversationContextService;
    private final ObjectMapper objectMapper;
    private final SseEventStoreService sseEventStoreService;
    private final PromptTemplateService promptTemplateService;
    private final Executor streamExecutor;
    private final AtomicLong localSseSequence = new AtomicLong(System.currentTimeMillis() * 1000L);

    public OpenAiCompatibleModelService(
            AiProperties aiProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService
    ) {
        this(aiProperties, conversationContextService, objectMapper, sseEventStoreService, promptTemplateService, ForkJoinPool.commonPool());
    }

    OpenAiCompatibleModelService(
            AiProperties aiProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService,
            Executor streamExecutor
    ) {
        this.aiProperties = aiProperties;
        this.conversationContextService = conversationContextService;
        this.objectMapper = objectMapper;
        this.sseEventStoreService = sseEventStoreService;
        this.promptTemplateService = promptTemplateService;
        this.streamExecutor = streamExecutor == null ? ForkJoinPool.commonPool() : streamExecutor;
    }

    // ---- LanguageModelService ----

    @Override
    public String chat(String conversationId, String prompt) {
        return chat(conversationId, prompt, ChatGenerationOptions.none());
    }

    @Override
    public String chat(String conversationId, String prompt, ChatGenerationOptions options) {
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        String model = resolveModel();
        ConversationContextService.ChatTurnContext context = conversationContextService.startTurn(
                conversationId, prompt, model, safeOptions.effectivePrompt(prompt)
        );
        String answer = executeChat(context.prompt(), context.messages(), safeOptions.safeImageUrls());
        conversationContextService.completeTurn(context, answer, model, false, safeOptions.retrievalResponse());
        return answer;
    }

    @Override
    public SseEmitter streamChat(String conversationId, String prompt) {
        return streamChat(conversationId, prompt, ChatGenerationOptions.none());
    }

    @Override
    public SseEmitter streamChat(String conversationId, String prompt, ChatGenerationOptions options) {
        SseEmitter emitter = new SseEmitter(resolveTimeout() * 1000L);
        AuthPrincipal principal = UserContextHolder.get();
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        CompletableFuture.runAsync(() -> {
            UserContextHolder.set(principal);
            try {
                doStreamChat(emitter, conversationId, prompt, safeOptions);
            } finally {
                UserContextHolder.clear();
            }
        }, streamExecutor);
        return emitter;
    }

    // ---- EmbeddingModelService ----

    @Override
    public List<Double> embedText(String text) {
        String apiKey = resolveApiKey();
        String baseUrl = resolveEmbeddingBaseUrl();
        String model = resolveEmbeddingModel();

        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.put("input", text);

        String response = httpPost(baseUrl + "/embeddings", apiKey, body.toString(), false);

        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode data = root.get("data");
            if (data == null || !data.isArray() || data.isEmpty()) {
                throw new BusinessException(500, "向量模型未返回 embedding 结果");
            }
            JsonNode embedding = data.get(0).get("embedding");
            if (embedding == null || !embedding.isArray()) {
                throw new BusinessException(500, "向量模型未返回 embedding 结果");
            }
            List<Double> result = new ArrayList<>(embedding.size());
            for (JsonNode val : embedding) {
                result.add(val.asDouble());
            }
            return result;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "向量模型服务暂时不可用");
        }
    }


    @Override
    public List<List<Double>> embedTexts(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        String apiKey = resolveApiKey();
        String baseUrl = resolveEmbeddingBaseUrl();
        String model = resolveEmbeddingModel();

        ArrayNode input = objectMapper.createArrayNode();
        for (String text : texts) {
            input.add(text == null ? "" : text);
        }
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.set("input", input);

        String response = httpPost(baseUrl + "/embeddings", apiKey, body.toString(), false);

        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode data = root.get("data");
            if (data == null || !data.isArray() || data.isEmpty()) {
                throw new BusinessException(500, "向量模型未返回 embedding 结果");
            }
            Map<Integer, JsonNode> byIndex = new TreeMap<>();
            for (JsonNode item : data) {
                int index = item.path("index").asInt(-1);
                if (index >= 0) {
                    byIndex.put(index, item);
                }
            }
            List<List<Double>> result = new ArrayList<>(texts.size());
            for (int i = 0; i < texts.size(); i++) {
                JsonNode item = byIndex.get(i);
                JsonNode embedding = item == null ? null : item.get("embedding");
                if (embedding == null || !embedding.isArray()) {
                    throw new BusinessException(500, "向量模型未返回 embedding 结果");
                }
                List<Double> vector = new ArrayList<>(embedding.size());
                for (JsonNode val : embedding) {
                    vector.add(val.asDouble());
                }
                result.add(vector);
            }
            return result;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "向量模型服务暂时不可用");
        }
    }

    // ---- VisionModelService ----

    @Override
    public String extractTextFromImage(String imageUrl, String prompt) {
        String finalPrompt = (prompt == null || prompt.isBlank())
                ? (promptTemplateService != null
                    ? promptTemplateService.renderOrDefault("vision_inspect", null, FALLBACK_VISION_PROMPT)
                    : FALLBACK_VISION_PROMPT)
                : prompt.strip();

        ArrayNode content = objectMapper.createArrayNode();
        ObjectNode imagePart = objectMapper.createObjectNode();
        imagePart.put("type", "image_url");
        ObjectNode imageUrlNode = objectMapper.createObjectNode();
        imageUrlNode.put("url", toDataUrl(imageUrl));
        imagePart.set("image_url", imageUrlNode);
        content.add(imagePart);

        ObjectNode textPart = objectMapper.createObjectNode();
        textPart.put("type", "text");
        textPart.put("text", finalPrompt);
        content.add(textPart);

        ObjectNode userMessage = objectMapper.createObjectNode();
        userMessage.put("role", "user");
        userMessage.set("content", content);

        ArrayNode messages = objectMapper.createArrayNode();
        messages.add(userMessage);

        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", resolveVisionModel());
        body.set("messages", messages);

        return callChatApi(body, resolveVisionBaseUrl());
    }

    // ---- Internal ----

    private String executeChat(String prompt, List<Map<String, String>> sourceMessages, List<String> imageUrls) {
        ArrayNode messages = buildMessages(sourceMessages, imageUrls);
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", resolveChatModel());
        body.set("messages", messages);
        return callChatApi(body, resolveChatBaseUrl());
    }

    private void doStreamChat(SseEmitter emitter, String conversationId, String prompt, ChatGenerationOptions options) {
        ConversationContextService.ChatTurnContext context = null;
        try {
            String model = resolveChatModel();
            String baseUrl = resolveChatBaseUrl();
            context = conversationContextService.startTurn(conversationId, prompt, model, options.effectivePrompt(prompt));
            ConversationContextService.ChatTurnContext currentContext = context;

            sendEvent(emitter, currentContext.conversationId(), "session", new SessionEvent(
                    currentContext.conversationId(),
                    currentContext.assistantMessageId(),
                    currentContext.userMessageId(),
                    options.safeTextEvidences(),
                    options.safeImageEvidences()
            ));

            if (hasRetrievalEvidence(options)) {
                String answer = buildEvidenceModeAnswer(prompt, options);
                conversationContextService.completeTurn(currentContext, answer, model, true, options.retrievalResponse());
                sendEvent(emitter, currentContext.conversationId(), "message",
                        new DeltaEvent(currentContext.conversationId(), currentContext.assistantMessageId(), answer));
                sendEvent(emitter, currentContext.conversationId(), "done", new DoneEvent(
                        currentContext.conversationId(), currentContext.assistantMessageId(),
                        answer, options.safeTextEvidences(), options.safeImageEvidences()
                ));
                emitter.complete();
                return;
            }

            ArrayNode messages = buildMessages(currentContext.messages(), options.safeImageUrls());
            ObjectNode body = objectMapper.createObjectNode();
            body.put("model", model);
            body.put("stream", true);
            body.set("messages", messages);

            StringBuilder answer = new StringBuilder();
            streamChatApi(baseUrl, body.toString(), chunk -> {
                answer.append(chunk);
                sendEvent(emitter, currentContext.conversationId(), "message",
                        new DeltaEvent(currentContext.conversationId(), currentContext.assistantMessageId(), chunk));
            });

            if (answer.isEmpty()) {
                throw new BusinessException(500, "模型未返回有效内容");
            }
            conversationContextService.completeTurn(currentContext, answer.toString(), model, true, options.retrievalResponse());
            sendEvent(emitter, currentContext.conversationId(), "done", new DoneEvent(
                    currentContext.conversationId(), currentContext.assistantMessageId(),
                    answer.toString(), options.safeTextEvidences(), options.safeImageEvidences()
            ));
            emitter.complete();
        } catch (BusinessException e) {
            sendError(emitter, context, conversationId, e.getMessage());
        } catch (Exception e) {
            sendError(emitter, context, conversationId, "模型连接中断，请稍后重试。");
        }
    }

    private boolean hasRetrievalEvidence(ChatGenerationOptions options) {
        return options != null
                && options.retrievalResponse() != null
                && options.retrievalResponse().hasEvidence();
    }

    String buildEvidenceModeAnswer(String prompt, ChatGenerationOptions options) {
        List<RagEvidence> evidences = options.retrievalResponse().mergedEvidences();
        RagEvidence first = evidences == null || evidences.isEmpty() ? null : evidences.get(0);
        String title = first == null || first.title() == null || first.title().isBlank()
                ? "知识库资料"
                : first.title().strip();
        String pageText = first != null && first.pageNo() != null ? "第" + first.pageNo() + "页" : "";
        String normalizedPrompt = prompt == null || prompt.isBlank() ? "" : prompt.strip();
        List<String> snippets = evidenceSnippets(normalizedPrompt, evidences);

        StringBuilder answer = new StringBuilder();
        if (snippets.isEmpty()) {
            answer.append("当前仅检索到《").append(title).append("》").append(pageText)
                    .append("，但原文片段不足以直接给出具体参数或步骤；请打开下方引用原文复核后再处理。");
            return answer.toString();
        }
        for (String snippet : snippets) {
            appendSentence(answer, snippet);
        }
        answer.append("打开下方引用原文复核：《").append(title).append("》").append(pageText).append("。");
        return answer.toString();
    }

    private List<String> evidenceSnippets(String prompt, List<RagEvidence> evidences) {
        if (evidences == null || evidences.isEmpty()) {
            return List.of();
        }
        Set<String> snippets = new LinkedHashSet<>();
        boolean torqueIntent = containsAny(prompt, "扭矩", "力矩", "torque");
        boolean stepIntent = containsAny(prompt, "先检查", "排查", "如何处理", "怎么处理", "步骤", "异常", "报警", "温升");
        for (RagEvidence evidence : evidences) {
            String content = evidence == null ? "" : evidence.content();
            if (content == null || content.isBlank()) {
                continue;
            }
            List<String> lines = normalizedEvidenceLines(content);
            if (torqueIntent) {
                collectMatchingLines(snippets, lines, 3, "扭矩", "力矩", "N·m", "N.m", "N-m", "Nm");
            }
            if (stepIntent) {
                collectMatchingLines(snippets, lines, 5,
                        "停机", "断电", "挂牌", "绝缘手套", "冷却",
                        "先检查", "检查散热风扇", "检查风扇线束", "检查进风口", "检查滤网", "检查散热片",
                        "验证温控传感器", "检查控制柜内部接线端子");
            }
            if (!torqueIntent && !stepIntent) {
                collectMatchingLines(snippets, lines, 4,
                        "故障代码", "故障现象", "安全前置", "优先排查", "复核要求", "记录");
            }
        }
        return snippets.stream()
                .filter(line -> !line.isBlank())
                .limit(6)
                .toList();
    }

    private List<String> normalizedEvidenceLines(String content) {
        List<String> lines = new ArrayList<>();
        for (String rawLine : content.split("\\R+")) {
            String line = rawLine == null ? "" : rawLine.strip();
            if (line.isBlank()) {
                continue;
            }
            line = line.replaceAll("^\\d+[.、]\\s*", "");
            if (!line.isBlank()) {
                lines.add(line);
            }
        }
        return lines;
    }

    private void collectMatchingLines(Set<String> snippets, List<String> lines, int limit, String... keywords) {
        for (String line : lines) {
            if (snippets.size() >= limit) {
                return;
            }
            if (containsAny(line, keywords)) {
                snippets.add(truncate(line, 120));
            }
        }
    }

    private boolean containsAny(String text, String... keywords) {
        if (text == null || text.isBlank() || keywords == null) {
            return false;
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        for (String keyword : keywords) {
            if (keyword != null && !keyword.isBlank()
                    && normalized.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private void appendSentence(StringBuilder answer, String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        answer.append(text.strip());
        if (!text.endsWith("。") && !text.endsWith("！") && !text.endsWith("？")
                && !text.endsWith(".") && !text.endsWith("!") && !text.endsWith("?")) {
            answer.append("。");
        }
    }

    private String truncate(String text, int maxLength) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String normalized = text.strip().replaceAll("\\s+", " ");
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength) + "...";
    }

    private String callChatApi(ObjectNode body, String baseUrl) {
        String apiKey = resolveApiKey();

        String response = httpPost(baseUrl + "/chat/completions", apiKey, body.toString(), false);

        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode choices = root.get("choices");
            if (choices == null || !choices.isArray() || choices.isEmpty()) {
                throw new BusinessException(500, "模型未返回有效内容");
            }
            JsonNode message = choices.get(0).get("message");
            if (message == null) {
                throw new BusinessException(500, "模型未返回有效内容");
            }
            // openai-compatible models may return content in "content" or reasoning in "reasoning_content"
            String content = extractTextFromNode(message);
            if (content == null || content.isBlank()) {
                throw new BusinessException(500, "模型未返回有效内容");
            }
            return content;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "模型服务暂时不可用");
        }
    }

    private void streamChatApi(String baseUrl, String bodyJson, Consumer<String> chunkConsumer) {
        String apiKey = resolveApiKey();

        HttpClient httpClient = newTrustAllHttpClient(30);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/chat/completions"))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .timeout(Duration.ofSeconds(resolveTimeout()))
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<java.util.stream.Stream<String>> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofLines());

            if (response.statusCode() != 200) {
                String errorBody = response.body().reduce("", (a, b) -> a + b);
                throw new BusinessException(500, "模型 API 返回错误: " + response.statusCode());
            }

            response.body().forEach(line -> {
                if (!line.startsWith("data: ")) return;
                String data = line.substring("data: ".length()).trim();
                if ("[DONE]".equals(data)) return;

                try {
                    JsonNode root = objectMapper.readTree(data);
                    JsonNode choices = root.get("choices");
                    if (choices == null || !choices.isArray() || choices.isEmpty()) return;
                    JsonNode delta = choices.get(0).get("delta");
                    if (delta == null) return;
                    // openai-compatible models may return reasoning_content (thinking) and content (answer)
                    // we only stream the final content to the user
                    String content = extractTextFromNode(delta);
                    if (content != null && !content.isEmpty()) {
                        chunkConsumer.accept(content);
                    }
                } catch (Exception ignored) {
                }
            });
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "模型流式连接中断: " + e.getMessage());
        }
    }

    protected String httpPost(String url, String apiKey, String bodyJson, boolean stream) {
        HttpClient httpClient = newTrustAllHttpClient(30);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(resolveTimeout()))
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new BusinessException(500, "模型 API 返回错误: " + response.statusCode() + " - " + response.body());
            }
            return response.body();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "模型服务连接失败: " + e.getMessage());
        }
    }

    private String extractTextFromNode(JsonNode node) {
        if (node == null) return null;
        JsonNode contentNode = node.get("content");
        if (contentNode != null && !contentNode.isNull() && !contentNode.asText().isEmpty()) {
            return contentNode.asText();
        }
        return null;
    }

    private ArrayNode buildMessages(List<Map<String, String>> sourceMessages, List<String> imageUrls) {
        ArrayNode messages = objectMapper.createArrayNode();
        boolean hasImages = imageUrls != null && !imageUrls.isEmpty();
        int lastUserIndex = -1;
        if (hasImages) {
            for (int i = sourceMessages.size() - 1; i >= 0; i--) {
                if ("user".equals(sourceMessages.get(i).get("role"))) {
                    lastUserIndex = i;
                    break;
                }
            }
        }

        for (int i = 0; i < sourceMessages.size(); i++) {
            Map<String, String> src = sourceMessages.get(i);
            String role = src.getOrDefault("role", "user");
            String content = src.getOrDefault("content", "");

            if (i == lastUserIndex) {
                ArrayNode contentArr = objectMapper.createArrayNode();
                for (String url : imageUrls) {
                    ObjectNode imgPart = objectMapper.createObjectNode();
                    imgPart.put("type", "image_url");
                    ObjectNode imgUrl = objectMapper.createObjectNode();
                    imgUrl.put("url", toDataUrl(url));
                    imgPart.set("image_url", imgUrl);
                    contentArr.add(imgPart);
                }
                ObjectNode textPart = objectMapper.createObjectNode();
                textPart.put("type", "text");
                textPart.put("text", content);
                contentArr.add(textPart);

                ObjectNode msg = objectMapper.createObjectNode();
                msg.put("role", role);
                msg.set("content", contentArr);
                messages.add(msg);
            } else {
                ObjectNode msg = objectMapper.createObjectNode();
                msg.put("role", role);
                msg.put("content", content);
                messages.add(msg);
            }
        }
        return messages;
    }

    private String toDataUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.startsWith("data:image/")) {
            return imageUrl;
        }
        try {
            HttpClient httpClient = newTrustAllHttpClient(10);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(imageUrl))
                    .timeout(Duration.ofSeconds(20))
                    .GET()
                    .build();
            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300 || response.body().length == 0) {
                log.warn("Fetch image for vision failed: status={}, url={}", response.statusCode(), imageUrl);
                return imageUrl;
            }
            String mime = resolveImageMime(
                    response.headers().firstValue("Content-Type").orElse(""),
                    imageUrl
            );
            return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(response.body());
        } catch (Exception exception) {
            log.warn("Fetch image for vision failed, sending original url: {}", imageUrl);
            return imageUrl;
        }
    }

    private String resolveImageMime(String contentType, String url) {
        if (contentType != null && !contentType.isBlank()) {
            String type = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            if (type.startsWith("image/")) {
                return type;
            }
        }
        String lower = url == null ? "" : url.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".bmp")) return "image/bmp";
        return "image/png";
    }

    private HttpClient newTrustAllHttpClient(int connectTimeoutSeconds) {
        try {
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, new TrustManager[]{new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return new X509Certificate[0];
                }
            }}, new SecureRandom());
            javax.net.ssl.SSLParameters sslParameters = new javax.net.ssl.SSLParameters();
            sslParameters.setEndpointIdentificationAlgorithm("");
            return HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(connectTimeoutSeconds))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .sslContext(sslContext)
                    .sslParameters(sslParameters)
                    .build();
        } catch (Exception exception) {
            log.warn("Failed to build trust-all SSLContext, using default: {}", exception.getMessage());
            return HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(connectTimeoutSeconds))
                    .build();
        }
    }

    // ---- Config resolution ----

    private AiProperties.OpenAiCompatibleProvider openAiCompatibleProvider() {
        if (aiProperties == null || aiProperties.providers() == null) return null;
        return aiProperties.providers().openAiCompatible();
    }

    private String resolveApiKey() {
        AiProperties.OpenAiCompatibleProvider provider = openAiCompatibleProvider();
        String key = provider == null ? null : provider.apiKey();
        if (key == null || key.isBlank()) {
            throw new BusinessException(500, "未配置 OPENAI_API_KEY，无法调用模型。");
        }
        return key;
    }

    private String resolveBaseUrl() {
        AiProperties.OpenAiCompatibleProvider provider = openAiCompatibleProvider();
        String url = provider == null ? null : provider.baseUrl();
        if (url == null || url.isBlank()) {
            throw new BusinessException(500, "未配置 OPENAI_BASE_URL。");
        }
        return url.replaceAll("/+$", "");
    }

    private String resolveModel() {
        return resolveChatModel();
    }

    private String resolveChatModel() {
        AiProperties.Capability chat = aiProperties == null ? null : aiProperties.chat();
        String model = chat == null ? null : chat.model();
        if (model != null && !model.isBlank()) return model;
        AiProperties.OpenAiCompatibleProvider provider = openAiCompatibleProvider();
        String providerModel = provider == null ? null : provider.model();
        return (providerModel == null || providerModel.isBlank()) ? "deepseek-v4-flash" : providerModel;
    }

    private String resolveChatBaseUrl() {
        AiProperties.Capability chat = aiProperties == null ? null : aiProperties.chat();
        String url = chat == null ? null : chat.baseUrl();
        if (url != null && !url.isBlank()) return url.replaceAll("/+$", "");
        return resolveBaseUrl();
    }

    private String resolveEmbeddingModel() {
        AiProperties.Capability embedding = aiProperties == null ? null : aiProperties.embedding();
        String model = embedding == null ? null : embedding.model();
        if (model != null && !model.isBlank()) return model;
        return resolveChatModel();
    }

    private String resolveEmbeddingBaseUrl() {
        AiProperties.Capability embedding = aiProperties == null ? null : aiProperties.embedding();
        String url = embedding == null ? null : embedding.baseUrl();
        if (url != null && !url.isBlank()) return url.replaceAll("/+$", "");
        return resolveBaseUrl();
    }

    private String resolveVisionModel() {
        AiProperties.Capability vision = aiProperties == null ? null : aiProperties.vision();
        String model = vision == null ? null : vision.model();
        if (model != null && !model.isBlank()) return model;
        return resolveChatModel();
    }

    private String resolveVisionBaseUrl() {
        AiProperties.Capability vision = aiProperties == null ? null : aiProperties.vision();
        String url = vision == null ? null : vision.baseUrl();
        if (url != null && !url.isBlank()) return url.replaceAll("/+$", "");
        return resolveBaseUrl();
    }

    private int resolveTimeout() {
        AiProperties.OpenAiCompatibleProvider provider = openAiCompatibleProvider();
        Integer timeout = provider == null ? null : provider.timeout();
        return (timeout != null && timeout > 0) ? timeout : 120;
    }

    // ---- SSE helpers ----

    private void sendError(SseEmitter emitter, ConversationContextService.ChatTurnContext context, String fallbackConversationId, String message) {
        String conversationId = context == null ? conversationContextService.resolveConversationId(fallbackConversationId) : context.conversationId();
        String messageId = context == null ? null : context.assistantMessageId();
        sendEvent(emitter, conversationId, "error", new ErrorEvent(conversationId, messageId, message));
        emitter.complete();
    }

    private boolean sendEvent(SseEmitter emitter, String conversationId, String eventName, Object payload) {
        try {
            String eventId = appendEvent(null, conversationId, eventName, payload);
            emitter.send(SseEmitter.event().id(eventId).name(eventName).data(objectMapper.writeValueAsString(payload)));
            return true;
        } catch (Exception e) {
            emitter.complete();
            return false;
        }
    }

    private String appendEvent(String runId, String conversationId, String eventName, Object payload) {
        if (sseEventStoreService == null) {
            return String.valueOf(localSseSequence.incrementAndGet());
        }
        return sseEventStoreService.append(runId, conversationId, eventName, payload).id();
    }

    private record SessionEvent(String conversationId, String messageId, String userMessageId, List<RagEvidence> references, List<RagEvidence> images) {}
    private record DeltaEvent(String conversationId, String messageId, String content) {}
    private record DoneEvent(String conversationId, String messageId, String answer, List<RagEvidence> references, List<RagEvidence> images) {}
    private record ErrorEvent(String conversationId, String messageId, String error) {}
}
