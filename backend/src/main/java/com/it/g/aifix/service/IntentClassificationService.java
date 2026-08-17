package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.it.g.aifix.config.AiProperties;
import com.it.g.aifix.config.QwenProperties;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.service.model.LanguageModelService;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class IntentClassificationService {

    private static final Logger log = LoggerFactory.getLogger(IntentClassificationService.class);

    private static final Pattern GREETING_PATTERN = Pattern.compile(
            "^(你好|您好|嗨|hi|hello|hey|早上好|下午好|晚上好|在吗|在不在|你是谁|你是啥|你能做什么|你能干啥|帮助|help|谢谢|感谢|好的|明白|知道了|嗯|哦|ok|OK)$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern DEVICE_KEYWORD_PATTERN = Pattern.compile(
            "(设备|机器|机组|装置|生产线|故障|异常|报警|维修|检修|维护|保养|振动|温度|压力|电压|电流|泄漏|噪音|异响|磨损|更换|拆装|安装|参数|规格|扭矩|间隙|校准|设置|调整|检查|排查|处理|解决|诊断|原因|分析|步骤|流程|方案|工单|SOP|手册|电机|发动机|摩托车|火花塞|气门|气缸|活塞|凸轮轴|曲轴|平衡轴|离合器|机油泵|水泵|变速鼓|拨叉|泵|阀门|传感器|轴承|齿轮|皮带|密封件|变压器|motor|engine|motorcycle|spark plug|pump|valve|sensor|bearing|gear|belt|seal|alarm|maintenance|repair|vibration|temperature|pressure|leak)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern IRRELEVANT_KEYWORD_PATTERN = Pattern.compile(
            "(天气|股票|新闻|娱乐|体育|政治|美食|旅游|购物|电影|音乐|写诗|笑话|小说|历史|文学|数学|物理|编程|代码|算法|数据库|游戏)",
            Pattern.CASE_INSENSITIVE
    );
    /** 通用算术题（“一加一等于多少”“1+1=?”），命中即按无关问题处理。 */
    private static final Pattern IRRELEVANT_ARITHMETIC_PATTERN = Pattern.compile(
            "[0-9一二三四五六七八九十百千万]+(?:加|减|乘|除|乘以|除以|[＋+×*÷/])[0-9一二三四五六七八九十百千万]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final String FALLBACK_CLASSIFICATION_PROMPT = """
            你是Aifix设备维修智能系统的意图分类器。你的唯一任务是判断用户问题的类别。

            【分类规则】
            DEVICE - 以下情况归为设备相关：
            - 设备故障、异常、报警、维修、检修、维护、保养
            - 设备参数、规格、扭矩、间隙、压力、温度、电压
            - 操作手册、SOP、检修流程、作业指引
            - 具体设备部件：电机、泵、阀门、传感器、轴承、齿轮、皮带、密封件
            - 工单、检修记录、设备台账
            - 故障诊断、原因分析、处理方案
            - 拆装、安装、更换、调整、校准

            GREETING - 以下情况归为问候闲聊：
            - 你好、您好、hi、hello、嗨、早上好、下午好
            - 谢谢、好的、明白、知道了、嗯
            - 你是谁、你能做什么、帮助

            IRRELEVANT - 以下情况归为无关问题：
            - 天气、股票、新闻、娱乐、体育、政治
            - 生活问题：美食、旅游、购物、电影、音乐
            - 学术问题：数学、物理、历史、文学
            - 编程问题：代码、算法、数据库（除非是设备相关系统）
            - 完全不包含设备维修关键词的长文本

            【输出要求】
            - 只输出一个分类标签：DEVICE、GREETING、IRRELEVANT
            - 不要输出任何解释或额外内容

            【用户问题】
            {{query}}

            【分类结果】
            """;

    private final AiProperties aiProperties;
    private final QwenProperties qwenProperties;
    private final LanguageModelService languageModelService;
    private final PromptTemplateService promptTemplateService;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String model;
    private final boolean fallbackToDeviceOnError;
    private final RedisCacheService redisCacheService;
    private final boolean cacheEnabled;
    private final long cacheTtlSeconds;

    @org.springframework.beans.factory.annotation.Autowired
    public IntentClassificationService(
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            LanguageModelService languageModelService,
            PromptTemplateService promptTemplateService,
            ObjectMapper objectMapper,
            RedisCacheService redisCacheService,
            @Value("${aifix.rag.intent-classification.enabled:true}") boolean enabled,
            @Value("${aifix.rag.intent-classification.model:${QWEN_INTENT_CLASSIFICATION_MODEL:qwen3.6-27b}}") String model,
            @Value("${aifix.rag.intent-classification.fallback-to-device-on-error:true}") boolean fallbackToDeviceOnError,
            @Value("${aifix.rag.intent-classification.cache-enabled:true}") boolean cacheEnabled,
            @Value("${aifix.rag.intent-classification.cache-ttl-seconds:3600}") long cacheTtlSeconds
    ) {
        this.aiProperties = aiProperties;
        this.qwenProperties = qwenProperties;
        this.languageModelService = languageModelService;
        this.promptTemplateService = promptTemplateService;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.model = model;
        this.fallbackToDeviceOnError = fallbackToDeviceOnError;
        this.redisCacheService = redisCacheService;
        this.cacheEnabled = cacheEnabled;
        this.cacheTtlSeconds = Math.max(60L, cacheTtlSeconds);
    }

    public IntentClassificationService(
            AiProperties aiProperties,
            QwenProperties qwenProperties,
            PromptTemplateService promptTemplateService,
            ObjectMapper objectMapper,
            boolean enabled,
            String model,
            boolean fallbackToDeviceOnError
    ) {
        this(aiProperties, qwenProperties, null, promptTemplateService, objectMapper, null,
                enabled, model, fallbackToDeviceOnError, false, 3600L);
    }

    public Intent classify(String query) {
        String normalizedQuery = query == null ? "" : query.strip();
        Intent ruleIntent = classifyByRule(normalizedQuery);
        if (ruleIntent != Intent.UNKNOWN) {
            return ruleIntent;
        }
        if (!enabled || !hasClassifierCredentials()) {
            return fallbackIntent();
        }
        String cacheKey = intentCacheKey(normalizedQuery);
        if (cacheEnabled && redisCacheService != null) {
            try {
                Intent cached = parseIntent(redisCacheService.get(cacheKey).orElse(""));
                if (cached != Intent.UNKNOWN) {
                    return cached;
                }
            } catch (Exception ignored) {
                // A cache outage must never change the classification path.
            }
        }
        try {
            Intent modelIntent = classifyByModel(normalizedQuery);
            Intent resolved = modelIntent == Intent.UNKNOWN ? fallbackIntent() : modelIntent;
            if (cacheEnabled && redisCacheService != null) {
                try {
                    redisCacheService.set(cacheKey, resolved.name(), java.time.Duration.ofSeconds(cacheTtlSeconds));
                } catch (Exception ignored) {
                    // A cache outage must never fail a chat request.
                }
            }
            return resolved;
        } catch (Exception exception) {
            log.warn("意图分类模型调用失败，使用降级策略: {}", safeError(exception));
            return fallbackIntent();
        }
    }

    public boolean isDeviceRelated(String query) {
        return classify(query) == Intent.DEVICE;
    }

    private Intent classifyByRule(String query) {
        if (query == null || query.isBlank()) {
            return Intent.GREETING;
        }
        String trimmed = query.strip();
        if (trimmed.length() <= 10 && GREETING_PATTERN.matcher(trimmed).matches()) {
            return Intent.GREETING;
        }
        if (DEVICE_KEYWORD_PATTERN.matcher(trimmed).find()) {
            return Intent.DEVICE;
        }
        if (IRRELEVANT_KEYWORD_PATTERN.matcher(trimmed).find()
                || IRRELEVANT_ARITHMETIC_PATTERN.matcher(trimmed).find()) {
            return Intent.IRRELEVANT;
        }
        // Keep unknown queries on the model-classification path. The orchestrator adds
        // device/conversation context for short follow-ups before it calls this service.
        return Intent.UNKNOWN;
    }

    private Intent classifyByModel(String query) throws Exception {
        String prompt = promptTemplateService.renderOrDefault(
                "intent_classification",
                Map.of("query", query),
                FALLBACK_CLASSIFICATION_PROMPT.replace("{{query}}", query)
        );

        // 意图分类跟随主 LanguageModelService，因而主模型切换时不会遗留一条隐蔽的 Qwen 链路。
        // 保留旧的 Qwen 直连分支，兼容没有主模型 Bean 的单元测试及旧部署。
        if (languageModelService != null) {
            return parseIntent(languageModelService.chatWithoutTrace(prompt, ChatGenerationOptions.none()));
        }

        ObjectNode userMessage = objectMapper.createObjectNode();
        userMessage.put("role", "user");
        userMessage.put("content", prompt);

        ArrayNode messages = objectMapper.createArrayNode();
        messages.add(userMessage);

        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", resolveModel());
        body.put("temperature", 0);
        body.put("max_tokens", 16);
        // qwen3-32b 等思考模型非流式调用必须显式关闭思考，否则返回 HTTP 400 Required body invalid。
        body.put("enable_thinking", false);
        body.set("messages", messages);

        String response = postJson(resolveBaseUrl() + "/chat/completions", resolveApiKey(), body.toString());
        JsonNode root = objectMapper.readTree(response);
        JsonNode choices = root.get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty()) {
            return Intent.UNKNOWN;
        }
        JsonNode content = choices.get(0).path("message").path("content");
        return parseIntent(content.asText(""));
    }

    private Intent parseIntent(String rawLabel) {
        if (rawLabel == null) {
            return Intent.UNKNOWN;
        }
        String label = rawLabel.strip().toUpperCase();
        if (label.contains("DEVICE")) {
            return Intent.DEVICE;
        }
        if (label.contains("GREETING")) {
            return Intent.GREETING;
        }
        if (label.contains("IRRELEVANT")) {
            return Intent.IRRELEVANT;
        }
        return Intent.UNKNOWN;
    }

    private String postJson(String url, String apiKey, String bodyJson) throws Exception {
        HttpClient client = buildHttpClient(url);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(resolveTimeout()))
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("模型 API 返回错误: " + response.statusCode());
        }
        return response.body();
    }

    private boolean hasClassifierCredentials() {
        if (languageModelService != null) {
            String openAiKey = aiProperties == null || aiProperties.providers() == null
                    || aiProperties.providers().openAiCompatible() == null
                    ? null
                    : aiProperties.providers().openAiCompatible().apiKey();
            String qwenKey = resolveQwenProvider() == null ? null : resolveQwenProvider().apiKey();
            return firstNonBlank(openAiKey, qwenKey, qwenProperties == null ? null : qwenProperties.apiKey()) != null;
        }
        return firstNonBlank(resolveQwenProvider() == null ? null : resolveQwenProvider().apiKey(),
                qwenProperties == null ? null : qwenProperties.apiKey()) != null;
    }

    private String resolveApiKey() {
        return firstNonBlank(resolveQwenProvider() == null ? null : resolveQwenProvider().apiKey(),
                qwenProperties == null ? null : qwenProperties.apiKey());
    }

    private String intentCacheKey(String query) {
        return "aifix:rag:intent:" + sha256(resolveModel() + "\n" + query);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte item : digest) result.append(String.format("%02x", item));
            return result.toString();
        } catch (Exception exception) {
            return Integer.toHexString(value.hashCode());
        }
    }

    private HttpClient buildHttpClient(String url) {
        HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10));
        if (url == null || !url.contains("***REMOVED***")) {
            return builder.build();
        }
        try {
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, new TrustManager[]{new X509TrustManager() {
                public void checkClientTrusted(X509Certificate[] chain, String authType) { }
                public void checkServerTrusted(X509Certificate[] chain, String authType) { }
                public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            }}, new SecureRandom());
            javax.net.ssl.SSLParameters parameters = new javax.net.ssl.SSLParameters();
            parameters.setEndpointIdentificationAlgorithm("");
            return builder.sslContext(context).sslParameters(parameters).build();
        } catch (Exception exception) {
            return builder.build();
        }
    }

    private String safeError(Exception exception) {
        String message = exception == null ? "" : exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message.replaceAll("(?i)(api[-_ ]?key|authorization|bearer|password|secret)\\s*[:=]\\s*[^\\s,;]+", "$1=***");
    }

    private String resolveBaseUrl() {
        String baseUrl = firstNonBlank(resolveQwenProvider() == null ? null : resolveQwenProvider().baseUrl(),
                qwenProperties == null ? null : qwenProperties.baseUrl(),
                "https://dashscope.aliyuncs.com/compatible-mode/v1");
        return baseUrl.replaceAll("/+$", "");
    }

    private String resolveModel() {
        return firstNonBlank(model, qwenProperties == null ? null : qwenProperties.chatModel(), "qwen3.6-27b");
    }

    private int resolveTimeout() {
        Integer timeout = resolveQwenProvider() == null ? null : resolveQwenProvider().timeout();
        if (timeout == null && qwenProperties != null) {
            timeout = qwenProperties.timeoutSeconds();
        }
        return timeout == null || timeout <= 0 ? 10 : timeout;
    }

    private AiProperties.QwenProvider resolveQwenProvider() {
        return aiProperties == null || aiProperties.providers() == null ? null : aiProperties.providers().qwen();
    }

    private Intent fallbackIntent() {
        return fallbackToDeviceOnError ? Intent.DEVICE : Intent.IRRELEVANT;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    public enum Intent {
        DEVICE,
        GREETING,
        IRRELEVANT,
        UNKNOWN
    }
}
