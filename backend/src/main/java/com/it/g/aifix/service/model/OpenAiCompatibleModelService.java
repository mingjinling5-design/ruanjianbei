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
import com.it.g.aifix.service.QueryPhraseUtil;
import com.it.g.aifix.service.SseEventStoreService;
import com.it.g.aifix.service.ai.AdoptabilityJudge;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class OpenAiCompatibleModelService implements LanguageModelService, EmbeddingModelService, VisionModelService {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleModelService.class);

    @Override
    public String selectedModel() {
        return resolveChatModel();
    }

    private static final String FALLBACK_VISION_PROMPT = "请识别图片中的设备信息、铭牌文字、故障现象和可见风险点。";

    private final AiProperties aiProperties;
    private final ConversationContextService conversationContextService;
    private final ObjectMapper objectMapper;
    private final SseEventStoreService sseEventStoreService;
    private final PromptTemplateService promptTemplateService;
    private final Executor streamExecutor;
    private final AtomicLong localSseSequence = new AtomicLong(System.currentTimeMillis() * 1000L);
    /** 需要走 Responses 的模型名单由环境变量维护，避免模型切换时改 Java。 */
    @Value("${AIFIX_AI_RESPONSES_MODELS:}")
    private String responsesModels = "";

    /**
     * MiMo 等思考模型在兼容 Chat Completions 时默认可能把输出预算全部用于 reasoning，
     * 最终出现 HTTP 200 但 message.content=null。对这类模型显式关闭思考，保证业务拿到可展示答案。
     */
    @Value("${AIFIX_AI_REASONING_EFFORT_NONE_MODELS:}")
    private String reasoningEffortNoneModels = "";

    public OpenAiCompatibleModelService(
            AiProperties aiProperties,
            ConversationContextService conversationContextService,
            ObjectMapper objectMapper,
            SseEventStoreService sseEventStoreService,
            PromptTemplateService promptTemplateService
    ) {
        this(aiProperties, conversationContextService, objectMapper, sseEventStoreService, promptTemplateService, Runnable::run);
    }

    public OpenAiCompatibleModelService(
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
        this.streamExecutor = streamExecutor == null ? Runnable::run : streamExecutor;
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
    public String chatWithoutTrace(String prompt, ChatGenerationOptions options) {
        ChatGenerationOptions safeOptions = options == null ? ChatGenerationOptions.none() : options;
        String effectivePrompt = safeOptions.effectivePrompt(prompt);
        List<Map<String, String>> messages = List.of(Map.of("role", "user", "content", effectivePrompt));
        return executeChat(effectivePrompt, messages, safeOptions.safeImageUrls());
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
        return extractTextFromImage(imageUrl, prompt, null);
    }

    /**
     * 图片描述允许显式指定模型；默认跟随视觉配置，模型切换无需改代码。
     */
    public String extractTextFromImage(String imageUrl, String prompt, String modelOverride) {
        String finalPrompt = (prompt == null || prompt.isBlank())
                ? (promptTemplateService != null
                    ? promptTemplateService.renderOrDefault("vision_inspect", null, FALLBACK_VISION_PROMPT)
                    : FALLBACK_VISION_PROMPT)
                : prompt.strip();

        String model = firstNonBlank(modelOverride, resolveVisionModel());
        if (useResponsesApi(model)) {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("model", model);
            body.set("input", buildResponsesInput(
                    List.of(Map.of("role", "user", "content", finalPrompt)),
                    List.of(imageUrl)
            ));
            return callResponsesApi(body, resolveVisionBaseUrl());
        }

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
        body.put("model", model);
        body.set("messages", messages);

        return callChatApi(body, resolveVisionBaseUrl());
    }

    // ---- Internal ----

    private String executeChat(String prompt, List<Map<String, String>> sourceMessages, List<String> imageUrls) {
        String model = hasMultimodalChatTurn(imageUrls) ? resolveMultimodalChatModel() : resolveChatModel();
        if (useResponsesApi(model)) {
            ObjectNode body = buildResponsesBody(model, sourceMessages,
                    hasMultimodalChatTurn(imageUrls) ? imageUrls : List.of());
            return callResponsesApi(body, resolveChatBaseUrl());
        }
        ArrayNode messages = buildMessages(sourceMessages, imageUrls);
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.set("messages", messages);
        return callChatApi(body, resolveChatBaseUrl());
    }

    private void doStreamChat(SseEmitter emitter, String conversationId, String prompt, ChatGenerationOptions options) {
        ConversationContextService.ChatTurnContext context = null;
        StringBuilder answer = new StringBuilder();
        try {
            boolean multimodalTurn = hasMultimodalChatTurn(options.safeImageUrls());
            String model = multimodalTurn ? resolveMultimodalChatModel() : resolveChatModel();
            String baseUrl = resolveChatBaseUrl();
            context = conversationContextService.startTurn(conversationId, prompt, model, options.effectivePrompt(prompt));
            ConversationContextService.ChatTurnContext currentContext = context;

            sendEvent(emitter, currentContext.conversationId(), "session", new SessionEvent(
                    currentContext.conversationId(),
                    currentContext.assistantMessageId(),
                    currentContext.userMessageId(),
                    List.of(),
                    List.of(),
                    options.intent()
            ));

            boolean modelFailed = false;
            int[] lastPersistedLength = {0};
            try {
                ObjectNode body;
                if (useResponsesApi(model)) {
                    body = buildResponsesBody(model, currentContext.messages(), options.safeImageUrls());
                    applyResponsesModelOptions(body);
                } else {
                    ArrayNode messages = buildMessages(currentContext.messages(), options.safeImageUrls());
                    body = objectMapper.createObjectNode();
                    body.put("model", model);
                    body.set("messages", messages);
                    applyChatModelOptions(body);
                }
                body.put("stream", true);
                Consumer<String> chunkConsumer = chunk -> {
                    answer.append(chunk);
                    if (answer.length() - lastPersistedLength[0] >= 1000) {
                        conversationContextService.persistPartialTurn(currentContext, answer.toString(), model, true, options.retrievalResponse());
                        lastPersistedLength[0] = answer.length();
                    }
                    sendEvent(emitter, currentContext.conversationId(), "message",
                            new DeltaEvent(currentContext.conversationId(), currentContext.assistantMessageId(), chunk));
                };
                if (useResponsesApi(model)) {
                    streamResponsesApi(baseUrl, body.toString(), chunkConsumer);
                } else {
                    streamChatApi(baseUrl, body.toString(), chunkConsumer);
                }
            } catch (BusinessException failure) {
                modelFailed = true;
                log.warn("OpenAI compatible stream chat failed: conversationId={}, error={}", conversationId,
                        safeError(failure));
            } catch (Exception failure) {
                modelFailed = true;
                log.warn("OpenAI compatible stream chat failed: conversationId={}, error={}", conversationId,
                        safeError(failure));
            }

            if (!modelFailed && answer.isEmpty()) {
                modelFailed = true;
            }

            if (modelFailed && answer.isEmpty() && hasRetrievalEvidence(options)) {
                // 仅在模型调用失败且尚未输出任何 delta 时才使用证据降级答案。
                String fallbackAnswer = buildEvidenceModeAnswer(prompt, options);
                conversationContextService.completeTurn(currentContext, fallbackAnswer, model, true, options.retrievalResponse());
                sendEvent(emitter, currentContext.conversationId(), "message",
                        new DeltaEvent(currentContext.conversationId(), currentContext.assistantMessageId(), fallbackAnswer));
                sendDone(emitter, currentContext, options, fallbackAnswer);
                emitter.complete();
                return;
            }
            if (modelFailed) {
                // 已输出部分内容后失败，不得再追加另一套降级答案造成混合正文。
                if (!answer.isEmpty()) {
                    conversationContextService.persistPartialTurn(currentContext, answer.toString(), model, true, options.retrievalResponse());
                }
                String message = answer.isEmpty()
                        ? "模型服务暂时不可用，请稍后重试。"
                        : "模型连接中断，回答不完整，请重试。";
                sendError(emitter, context, conversationId, message);
                return;
            }

            conversationContextService.completeTurn(currentContext, answer.toString(), model, true, options.retrievalResponse());
            sendDone(emitter, currentContext, options, answer.toString());
            emitter.complete();
        } catch (BusinessException e) {
            if (context != null && !answer.isEmpty()) {
                persistPartialSafely(context, answer, options);
            }
            sendError(emitter, context, conversationId, safeError(e));
        } catch (Exception e) {
            if (context != null && !answer.isEmpty()) {
                persistPartialSafely(context, answer, options);
            }
            sendError(emitter, context, conversationId, "模型连接中断，请稍后重试。");
        }
    }

    private void persistPartialSafely(
            ConversationContextService.ChatTurnContext context,
            StringBuilder answer,
            ChatGenerationOptions options
    ) {
        try {
            conversationContextService.persistPartialTurn(context, answer.toString(), resolveChatModel(), true, options.retrievalResponse());
        } catch (Exception persistenceException) {
            log.warn("OpenAI partial answer persistence failed: conversationId={}, error={}",
                    context == null ? "" : context.conversationId(), safeError(persistenceException));
        }
    }

    private void sendDone(
            SseEmitter emitter,
            ConversationContextService.ChatTurnContext currentContext,
            ChatGenerationOptions options,
            String answer
    ) {
        List<RagEvidence> references = options.finalReferences(ChatGenerationOptions.DEFAULT_CITATION_COUNT);
        sendEvent(emitter, currentContext.conversationId(), "done", new DoneEvent(
                currentContext.conversationId(), currentContext.assistantMessageId(),
                answer, references, options.safeImageEvidences(),
                AdoptabilityJudge.canAdopt(answer, references, options.intent())
        ));
    }

    private boolean hasRetrievalEvidence(ChatGenerationOptions options) {
        return options != null
                && options.retrievalResponse() != null
                && options.retrievalResponse().hasEvidence();
    }

    /**
     * 仅作为模型调用失败且尚未输出任何 delta 时的证据降级方案。
     * 通用抽取：从与问句动作/对象短语相关的证据行中抽取编号步骤与参数行，
     * 不做任何型号、零件或业务词表硬编码，也不拼接明显无关证据的句子。
     */
    String buildEvidenceModeAnswer(String prompt, ChatGenerationOptions options) {
        List<RagEvidence> evidences = options == null || options.retrievalResponse() == null
                ? List.of()
                : options.retrievalResponse().mergedEvidences();
        RagEvidence first = evidences == null || evidences.isEmpty() ? null : evidences.get(0);
        String title = first == null || first.title() == null || first.title().isBlank()
                ? "知识库资料"
                : first.title().strip();
        String pageText = first != null && first.pageNo() != null ? "第" + first.pageNo() + "页" : "";
        String normalizedPrompt = prompt == null || prompt.isBlank() ? "" : prompt.strip();
        QueryPhraseUtil.Phrase phrase = QueryPhraseUtil.extractPhrase(normalizedPrompt);
        List<String> snippets = evidenceSnippets(normalizedPrompt, phrase, evidences);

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

    private List<String> evidenceSnippets(String prompt, QueryPhraseUtil.Phrase phrase, List<RagEvidence> evidences) {
        if (evidences == null || evidences.isEmpty()) {
            return List.of();
        }
        Set<String> snippets = new LinkedHashSet<>();
        List<String> promptTerms = promptTerms(prompt, phrase);
        int evidenceBudget = Math.min(8, evidences.size());
        for (int evidenceIndex = 0; evidenceIndex < evidenceBudget; evidenceIndex++) {
            RagEvidence evidence = evidences.get(evidenceIndex);
            String content = evidence == null ? "" : evidence.content();
            if (content == null || content.isBlank()) {
                continue;
            }
            List<String> lines = normalizedEvidenceLines(content);
            boolean evidenceRelevant = isEvidenceRelevant(evidence, prompt, phrase, promptTerms, lines);
            if (!evidenceRelevant) {
                continue;
            }
            collectRelevantSnippets(snippets, lines, phrase, promptTerms);
            if (snippets.size() >= 6) {
                break;
            }
        }
        return snippets.stream()
                .filter(line -> !line.isBlank())
                .limit(6)
                .toList();
    }

    private List<String> promptTerms(String prompt, QueryPhraseUtil.Phrase phrase) {
        Set<String> terms = new LinkedHashSet<>();
        if (phrase != null) {
            if (phrase.hasVerb()) {
                terms.add(phrase.verb());
            }
            if (phrase.object() != null && !phrase.object().isBlank()) {
                terms.add(phrase.object());
                String tail = phrase.objectTail();
                if (!tail.equals(phrase.object())) {
                    terms.add(tail);
                }
            }
            if (phrase.contiguousPhrase() != null && !phrase.contiguousPhrase().isBlank()) {
                terms.add(phrase.contiguousPhrase());
            }
        }
        if (prompt != null) {
            for (String run : QueryPhraseUtil.cjkRuns(prompt)) {
                if (run.length() >= 2) {
                    terms.add(run);
                }
                addChineseWindows(terms, run);
            }
        }
        return List.copyOf(terms);
    }

    /** 中文词段按 2~4 字窗口展开，支持“扭矩/间隙/风扇”等词元的行内命中。 */
    private void addChineseWindows(Set<String> terms, String run) {
        int maxWindow = Math.min(4, run.length());
        for (int window = 2; window <= maxWindow; window++) {
            for (int start = 0; start + window <= run.length(); start++) {
                terms.add(run.substring(start, start + window));
            }
        }
    }

    private boolean isEvidenceRelevant(
            RagEvidence evidence,
            String prompt,
            QueryPhraseUtil.Phrase phrase,
            List<String> promptTerms,
            List<String> lines
    ) {
        String title = evidence == null ? "" : nullToText(evidence.title());
        String section = evidence == null || evidence.metadata() == null
                ? ""
                : nullToText(evidence.metadata().get("sectionTitle"));
        if (phrase != null && phrase.hasVerb()) {
            String fullText = String.join("\n", title, section, String.join("\n", lines));
            String verb = phrase.verb();
            String object = phrase.object() == null ? "" : phrase.object();
            String objectTail = phrase.objectTail();
            boolean hasVerb = fullText.contains(verb);
            boolean hasObject = object.isBlank()
                    || QueryPhraseUtil.containsObjectFragment(fullText, object)
                    || fullText.contains(objectTail);
            if (hasVerb && hasObject) {
                return true;
            }
            if (hasObject) {
                return true;
            }
        }
        if (promptTerms.isEmpty()) {
            return false;
        }
        return lines.stream().anyMatch(line -> QueryPhraseUtil.containsAnyTerm(line, promptTerms.toArray(new String[0])));
    }

    private void collectRelevantSnippets(Set<String> snippets, List<String> lines, QueryPhraseUtil.Phrase phrase, List<String> promptTerms) {
        int limit = 6;
        String verb = phrase == null ? "" : phrase.verb();
        String object = phrase == null ? "" : phrase.object();
        String objectTail = phrase == null ? "" : phrase.objectTail();

        boolean paragraphCandidate = false;
        for (String line : lines) {
            if (snippets.size() >= limit) {
                return;
            }
            if (QueryPhraseUtil.isTocLine(line) || QueryPhraseUtil.isHeadingOnlyLine(line)) {
                continue;
            }
            boolean lineMatches = !verb.isBlank()
                    && (line.contains(verb + object) || line.contains(object + verb)
                    || (line.contains(verb) && (object.isBlank()
                    || QueryPhraseUtil.containsObjectFragment(line, object)
                    || line.contains(objectTail))))
                    || (object.length() >= 2 && QueryPhraseUtil.containsObjectFragment(line, object))
                    || (objectTail.length() >= 2 && line.contains(objectTail));
            if (lineMatches) {
                snippets.add(truncate(stripStepNumber(line), 120));
                paragraphCandidate = true;
                continue;
            }
            if (paragraphCandidate && QueryPhraseUtil.isNumberedStep(line)) {
                snippets.add(truncate(stripStepNumber(line), 120));
                continue;
            }
            if (QueryPhraseUtil.isNumberedStep(line) && QueryPhraseUtil.hasNumericUnit(line)
                    && (QueryPhraseUtil.containsAnyTerm(line, promptTerms.toArray(new String[0]))
                    || promptContainsParameterIntent(verb, object, objectTail))) {
                snippets.add(truncate(stripStepNumber(line), 120));
                continue;
            }
            if (verb.isBlank() && QueryPhraseUtil.hasNumericUnit(line)
                    && QueryPhraseUtil.containsAnyTerm(line, promptTerms.toArray(new String[0]))) {
                snippets.add(truncate(stripStepNumber(line), 120));
            }
        }
    }

    private boolean promptContainsParameterIntent(String verb, String object, String objectTail) {
        String joined = verb + object + objectTail;
        return joined.contains("扭矩") || joined.contains("力矩") || joined.contains("间隙")
                || joined.contains("拧紧") || joined.contains("机油") || joined.contains("加注")
                || joined.contains("标准值") || joined.contains("torque");
    }

    private List<String> normalizedEvidenceLines(String content) {
        List<String> lines = new ArrayList<>();
        for (String rawLine : content.split("\\R+")) {
            String line = rawLine == null ? "" : rawLine.strip();
            if (line.isBlank()) {
                continue;
            }
            lines.add(line);
        }
        return lines;
    }

    /** 插入摘要前去掉“1.”/“2、”编号前缀。 */
    private String stripStepNumber(String line) {
        return line == null ? "" : line.replaceFirst("^\\d+\\s*[.、)）]\\s*", "").strip();
    }

    private String nullToText(Object value) {
        return value == null ? "" : String.valueOf(value);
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

        applyChatModelOptions(body);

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

    private String callResponsesApi(ObjectNode body, String baseUrl) {
        String apiKey = resolveApiKey();
        applyResponsesModelOptions(body);
        String response = httpPost(baseUrl + "/responses", apiKey, body.toString(), false);
        try {
            JsonNode root = objectMapper.readTree(response);
            String content = extractResponsesText(root);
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

    void streamChatApi(String baseUrl, String bodyJson, Consumer<String> chunkConsumer) {
        String apiKey = resolveApiKey();
        AtomicBoolean emitted = new AtomicBoolean(false);
        BusinessException lastFailure = null;
        for (int attempt = 0; attempt <= resolveMaxRetries(); attempt++) {
            try {
                streamChatApiOnce(baseUrl, bodyJson, apiKey, chunk -> {
                    emitted.set(true);
                    chunkConsumer.accept(chunk);
                });
                return;
            } catch (BusinessException exception) {
                lastFailure = exception;
                if (emitted.get() || attempt >= resolveMaxRetries()) {
                    throw exception;
                }
                backoff(attempt);
            }
        }
        throw lastFailure == null ? new BusinessException(500, "模型流式连接中断") : lastFailure;
    }

    private void streamResponsesApi(String baseUrl, String bodyJson, Consumer<String> chunkConsumer) {
        String apiKey = resolveApiKey();
        AtomicBoolean emitted = new AtomicBoolean(false);
        BusinessException lastFailure = null;
        for (int attempt = 0; attempt <= resolveMaxRetries(); attempt++) {
            try {
                streamResponsesApiOnce(baseUrl, bodyJson, apiKey, chunk -> {
                    emitted.set(true);
                    chunkConsumer.accept(chunk);
                });
                return;
            } catch (BusinessException exception) {
                lastFailure = exception;
                if (emitted.get() || attempt >= resolveMaxRetries()) {
                    throw exception;
                }
                backoff(attempt);
            }
        }
        throw lastFailure == null ? new BusinessException(500, "模型流式连接中断") : lastFailure;
    }

    private void streamChatApiOnce(String baseUrl, String bodyJson, String apiKey, Consumer<String> chunkConsumer) {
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
                response.body().close();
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
                    String content = extractTextFromNode(delta);
                    if (content != null && !content.isEmpty()) chunkConsumer.accept(content);
                } catch (Exception ignored) {
                    // Ignore malformed provider chunks; the stream remains usable.
                }
            });
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(500, "模型流式连接中断");
        }
    }

    private void streamResponsesApiOnce(String baseUrl, String bodyJson, String apiKey, Consumer<String> chunkConsumer) {
        HttpClient httpClient = newTrustAllHttpClient(30);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/responses"))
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
                response.body().close();
                throw new BusinessException(500, "模型 API 返回错误: " + response.statusCode());
            }
            response.body().forEach(line -> {
                if (line == null || !line.startsWith("data:")) return;
                String data = line.substring("data:".length()).trim();
                if (data.isBlank() || "[DONE]".equals(data)) return;
                try {
                    JsonNode root = objectMapper.readTree(data);
                    String type = root.path("type").asText("");
                    if (type.contains("failed")) {
                        String message = root.path("response").path("error").path("message").asText("");
                        throw new BusinessException(500, message.isBlank() ? "模型流式请求失败" : message);
                    }
                    if ("response.output_text.delta".equals(type)) {
                        String delta = root.path("delta").asText("");
                        if (!delta.isEmpty()) chunkConsumer.accept(delta);
                    }
                } catch (BusinessException exception) {
                    throw exception;
                } catch (Exception ignored) {
                    // Ignore malformed provider chunks; the stream remains usable.
                }
            });
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(500, "模型流式连接中断");
        }
    }

    protected String httpPost(String url, String apiKey, String bodyJson, boolean stream) {
        BusinessException lastFailure = null;
        for (int attempt = 0; attempt <= resolveMaxRetries(); attempt++) {
            try {
                HttpClient httpClient = newTrustAllHttpClient(30);
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Authorization", "Bearer " + apiKey)
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(resolveTimeout()))
                        .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) {
                    String detail = response.body();
                    String detailText = detail == null || detail.isBlank()
                            ? ""
                            : " " + (detail.length() > 300 ? detail.substring(0, 300) : detail);
                    throw new BusinessException(500, "模型 API 返回错误: " + response.statusCode() + detailText);
                }
                return response.body();
            } catch (BusinessException exception) {
                lastFailure = exception;
            } catch (Exception exception) {
                lastFailure = new BusinessException(500, "模型服务连接失败");
            }
            if (attempt < resolveMaxRetries()) {
                backoff(attempt);
            }
        }
        throw lastFailure == null ? new BusinessException(500, "模型服务暂时不可用") : lastFailure;
    }

    private String extractTextFromNode(JsonNode node) {
        if (node == null) return null;
        JsonNode contentNode = node.get("content");
        if (contentNode != null && !contentNode.isNull() && !contentNode.asText().isEmpty()) {
            return contentNode.asText();
        }
        if (contentNode != null && contentNode.isArray()) {
            List<String> parts = new ArrayList<>();
            for (JsonNode part : contentNode) {
                String text = part.path("text").asText("");
                if (text.isBlank()) text = part.path("output_text").asText("");
                if (!text.isBlank()) parts.add(text);
            }
            if (!parts.isEmpty()) return String.join("", parts);
        }
        return null;
    }

    private boolean isMultimodalChatEnabled() {
        AiProperties.Capability chat = aiProperties == null ? null : aiProperties.chat();
        return chat != null && Boolean.TRUE.equals(chat.multimodalEnabled());
    }

    /** 本回合是否带现场图片：开启多模态 chat 且请求含图时，改用多模态模型直读图片。 */
    private boolean hasMultimodalChatTurn(List<String> imageUrls) {
        return isMultimodalChatEnabled() && imageUrls != null && !imageUrls.isEmpty();
    }

    private String resolveMultimodalChatModel() {
        AiProperties.Capability chat = aiProperties == null ? null : aiProperties.chat();
        String configured = chat == null ? null : chat.multimodalModel();
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        AiProperties.Capability vision = aiProperties == null ? null : aiProperties.vision();
        String visionModel = vision == null ? null : vision.model();
        return visionModel != null && !visionModel.isBlank() ? visionModel : resolveChatModel();
    }

    private ObjectNode buildResponsesBody(
            String model,
            List<Map<String, String>> sourceMessages,
            List<String> imageUrls
    ) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.set("input", buildResponsesInput(sourceMessages, imageUrls));
        return body;
    }

    /** 将内部消息转换成 Responses API 的 input message；图片统一内联为 data URL。 */
    private ArrayNode buildResponsesInput(
            List<Map<String, String>> sourceMessages,
            List<String> imageUrls
    ) {
        ArrayNode input = objectMapper.createArrayNode();
        List<Map<String, String>> messages = sourceMessages == null ? List.of() : sourceMessages;
        boolean hasImages = imageUrls != null && imageUrls.stream().anyMatch(url -> url != null && !url.isBlank());
        int lastUserIndex = -1;
        if (hasImages) {
            for (int i = messages.size() - 1; i >= 0; i--) {
                if ("user".equalsIgnoreCase(messages.get(i).getOrDefault("role", "user"))) {
                    lastUserIndex = i;
                    break;
                }
            }
        }

        for (int i = 0; i < messages.size(); i++) {
            Map<String, String> source = messages.get(i);
            String role = source.getOrDefault("role", "user");
            String content = source.getOrDefault("content", "");
            ObjectNode message = objectMapper.createObjectNode();
            message.put("role", role);
            if (i != lastUserIndex) {
                message.put("content", content);
                input.add(message);
                continue;
            }

            ArrayNode contentParts = objectMapper.createArrayNode();
            ObjectNode textPart = objectMapper.createObjectNode();
            textPart.put("type", "input_text");
            textPart.put("text", content);
            contentParts.add(textPart);
            for (String imageUrl : imageUrls) {
                if (imageUrl == null || imageUrl.isBlank()) continue;
                ObjectNode imagePart = objectMapper.createObjectNode();
                imagePart.put("type", "input_image");
                imagePart.put("image_url", toDataUrl(imageUrl));
                contentParts.add(imagePart);
            }
            message.set("content", contentParts);
            input.add(message);
        }
        return input;
    }

    private ArrayNode buildMessages(List<Map<String, String>> sourceMessages, List<String> imageUrls) {
        ArrayNode messages = objectMapper.createArrayNode();
        // 现场图片已由 extractImageInsights 转为文本洞察进入提示词；
        // 仅当 chat 模型明确支持多模态（aifix.ai.chat.multimodal-enabled=true）才发送原始图片，
        // 否则纯文本模型（如 deepseek-v4-flash）收到 image_url 会直接 400。
        boolean multimodalChat = isMultimodalChatEnabled();
        boolean hasImages = multimodalChat && imageUrls != null && !imageUrls.isEmpty();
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
            log.warn("Fetch image for vision failed, sending original URL as-is");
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

    private String extractResponsesText(JsonNode root) {
        if (root == null) return null;
        String outputText = root.path("output_text").asText("");
        if (!outputText.isBlank()) return outputText;

        List<String> parts = new ArrayList<>();
        JsonNode output = root.path("output");
        if (output.isArray()) {
            for (JsonNode item : output) {
                String directText = item.path("text").asText("");
                if (!directText.isBlank()) parts.add(directText);
                JsonNode content = item.path("content");
                if (content.isArray()) {
                    for (JsonNode part : content) {
                        String text = part.path("text").asText("");
                        if (text.isBlank()) text = part.path("output_text").asText("");
                        if (!text.isBlank()) parts.add(text);
                    }
                }
            }
        }
        return parts.isEmpty() ? null : String.join("", parts);
    }

    private boolean useResponsesApi(String model) {
        if (model == null || model.isBlank()) return false;
        String configured = responsesModels == null ? "" : responsesModels;
        for (String candidate : configured.split(",")) {
            if (model.equalsIgnoreCase(candidate.strip())) return true;
        }
        return false;
    }

    private void applyChatModelOptions(ObjectNode body) {
        if (body == null) return;
        String model = body.path("model").asText("");
        if (matchesConfiguredModel(model, reasoningEffortNoneModels)) {
            // OpenAI-compatible Chat Completions dialect used by the MiMo gateway.
            body.put("reasoning_effort", "none");
        }
    }

    private void applyResponsesModelOptions(ObjectNode body) {
        if (body == null) return;
        String model = body.path("model").asText("");
        if (matchesConfiguredModel(model, reasoningEffortNoneModels)) {
            body.putObject("reasoning").put("effort", "none");
        }
    }

    private boolean matchesConfiguredModel(String model, String configuredModels) {
        if (model == null || model.isBlank() || configuredModels == null || configuredModels.isBlank()) {
            return false;
        }
        for (String candidate : configuredModels.split(",")) {
            if (model.equalsIgnoreCase(candidate.strip())) return true;
        }
        return false;
    }

    private String firstNonBlank(String... values) {
        if (values == null) return "";
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return "";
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
            log.warn("Failed to build trust-all SSLContext, using default: {}", safeError(exception));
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
        return (timeout != null && timeout > 0) ? timeout : 300;
    }

    private int resolveMaxRetries() {
        AiProperties.OpenAiCompatibleProvider provider = openAiCompatibleProvider();
        Integer retries = provider == null ? null : provider.maxRetries();
        return Math.max(0, Math.min(5, retries == null ? 2 : retries));
    }

    private void backoff(int attempt) {
        try {
            Thread.sleep(Math.min(1000L, 200L * (attempt + 1L)));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private String safeError(Exception exception) {
        String message = exception == null ? "" : exception.getMessage();
        if (message == null || message.isBlank()) {
            return exception == null ? "未知错误" : exception.getClass().getSimpleName();
        }
        return message.replaceAll(
                "(?i)(api[-_ ]?key|access[-_ ]?token|authorization|bearer|password|secret)\\s*[:=]\\s*[^\\s,;]+",
                "$1=***"
        );
    }

    // ---- SSE helpers ----

    private void sendError(SseEmitter emitter, ConversationContextService.ChatTurnContext context, String fallbackConversationId, String message) {
        String conversationId = context == null ? conversationContextService.resolveConversationId(fallbackConversationId) : context.conversationId();
        String messageId = context == null ? null : context.assistantMessageId();
        String safeMessage = message == null || message.isBlank() ? "模型服务暂时不可用，请稍后重试。" : message;
        sendEvent(emitter, conversationId, "error", new ErrorEvent(conversationId, messageId, safeMessage));
        emitter.complete();
    }

    boolean sendEvent(SseEmitter emitter, String conversationId, String eventName, Object payload) {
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

    private record SessionEvent(String conversationId, String messageId, String userMessageId, List<RagEvidence> references, List<RagEvidence> images, String intent) {}
    private record DeltaEvent(String conversationId, String messageId, String content) {}
    private record DoneEvent(String conversationId, String messageId, String answer, List<RagEvidence> references, List<RagEvidence> images, Boolean canAdopt) {}
    private record ErrorEvent(String conversationId, String messageId, String error) {}
}
