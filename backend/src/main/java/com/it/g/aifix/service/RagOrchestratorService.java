package com.it.g.aifix.service;

import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagChatResult;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.model.ConversationContextService;
import com.it.g.aifix.service.model.LanguageModelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.stream.Collectors;

@Service
public class RagOrchestratorService {
    private static final Logger log = LoggerFactory.getLogger(RagOrchestratorService.class);

    private static final int DEFAULT_TEXT_TOP_K = 5;
    private static final int DEFAULT_IMAGE_TOP_K = 3;
    /** 进 prompt 的证据上限：只精选重排分最高的前 N 条，避免候选全量注入稀释检索信号（超多文档时退化为 context stuffing）。 */
    private static final int PROMPT_TEXT_EVIDENCE_LIMIT = 8;
    private static final int PROMPT_IMAGE_EVIDENCE_LIMIT = 3;
    /** 单条证据正文进 prompt 的截断长度：关键数值/步骤都在 chunk 开头，9000 字符全量注入只会放大模型处理成本。 */
    private static final int MAX_TEXT_CHARS = 2000;
    private static final int MAX_IMAGE_CHARS = 800;

    private static final String FALLBACK_DEFAULT_QUERY = "请给出设备维修建议。";
    private static final String FALLBACK_DIRECT_CHAT = """
            你是专业设备检修问答助手。当前用户未启用知识库检索，请直接回答用户问题。
            要求：
            1. 可以基于通用检修经验给出建议；涉及具体设备参数、扭矩、接线、拆装顺序时，必须提示以现场手册和规程为准。
            2. 如果问题与设备检修无关，请礼貌引导用户回到设备维修话题。
            3. 禁止使用 Markdown 格式，使用纯文本。
            4. 回复要简洁、清楚、可执行。
            %s

            用户问题：
            %s
            """;
    private static final String FALLBACK_RAG_SYSTEM = """
            你是专业设备维修问答助手。请严格基于下面的文本证据和图片证据回答用户问题；回答对象是一线检修人员，语言要直接、短句、可执行。
            核心要求：
            1. 不得编造手册中没有的参数、规格或操作步骤。
            2. 正文不要输出 [TXT-...]、{IMG:...}、依据、参考图片、证据清单；证据由前端“引用知识库”按钮展示。
               每个独立事实优先引用包含该事实的最精确章节证据；不同事实来自不同证据时分别使用对应编号，不要无依据地全文重复同一个编号。
            3. 如果证据不足，只用一句话说明“该设备型号需现场手册复核”。
            4. 如果设备正在运行、带电、高温或有运动部件，第一句必须提醒停机、断电或熄火、冷却、防误启动。
            5. 全文建议不超过 350 字。
            6. 不要输出“初步判断、可能原因、风险等级、建议检查项、是否生成作业指导”等模板标题。

            文本证据：
            %s

            图片证据：
            %s
            %s

            现场工单：
            %s

            用户问题：
            %s
            """;
    private static final String NO_EVIDENCE_DEGRADED_ANSWER = """
            知识库中暂未找到与该问题匹配的维修依据，本次未能基于知识库生成维修结论。
            建议补充设备型号、故障现象或现场图片后重新提问，或联系知识库管理员补充相关资料。
            涉及带电、运转或高温设备时，请先停机、断电并完成安全许可，再以现场手册和具备资质人员复核为准。
            """;
    private static final String FALLBACK_IRRELEVANT_CHAT = """
            你是 Aifix 设备检修智能助手，专注于工业设备维修问答。
            当前问题与设备维修无关。请礼貌说明你的专业范围是设备维修，不要回答无关内容，并引导用户提出设备相关问题。
            可参考的问题：如何检查电机轴承磨损；水泵振动异常怎么处理；变压器油温升高是什么原因。
            禁止使用 Markdown 格式，使用纯文本。

            用户问题：
            %s
            """;
    private final HybridRetrievalService hybridRetrievalService;
    private final LanguageModelService languageModelService;
    private final ImageDescriptionService imageDescriptionService;
    private final PromptTemplateService promptTemplateService;
    private final IntentClassificationService intentClassificationService;
    private final DeviceMapper deviceMapper;
    private final WorkOrderMapper workOrderMapper;
    private final ConversationContextService conversationContextService;
    private final Executor imageInsightExecutor;
    private final Executor chatStreamExecutor;
    private final ScheduledExecutorService heartbeatScheduler;
    private final RedisCacheService redisCacheService;
    private final boolean imageInsightCacheEnabled;
    private final long imageInsightCacheTtlSeconds;
    private final boolean pureRagMode;
    private final boolean queryRewriteEnabled;
    private final long chatStreamTimeoutMillis;
    private final long heartbeatIntervalSeconds;
    private final StorageProperties storageProperties;

    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService,
            IntentClassificationService intentClassificationService,
            DeviceMapper deviceMapper
    ) {
        this(hybridRetrievalService, languageModelService, imageDescriptionService,
                promptTemplateService, intentClassificationService, deviceMapper, null,
                null, Runnable::run, Runnable::run, null, null, false, 3600L, true, false, 300L, 15L, null, null);
    }

    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService,
            IntentClassificationService intentClassificationService,
            DeviceMapper deviceMapper,
            WorkOrderMapper workOrderMapper
    ) {
        this(hybridRetrievalService, languageModelService, imageDescriptionService,
                promptTemplateService, intentClassificationService, deviceMapper, workOrderMapper,
                null, Runnable::run, Runnable::run, null, null, false, 3600L, true, false, 300L, 15L, null, null);
    }

    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService,
            IntentClassificationService intentClassificationService,
            DeviceMapper deviceMapper,
            WorkOrderMapper workOrderMapper,
            ConversationContextService conversationContextService
    ) {
        this(hybridRetrievalService, languageModelService, imageDescriptionService,
                promptTemplateService, intentClassificationService, deviceMapper, workOrderMapper,
                conversationContextService, Runnable::run, Runnable::run, null, null,
                false, 3600L, true, false, 300L, 15L, null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService,
            IntentClassificationService intentClassificationService,
            DeviceMapper deviceMapper,
            WorkOrderMapper workOrderMapper,
            ConversationContextService conversationContextService,
            @Qualifier("imageInsightExecutor") Executor imageInsightExecutor,
            @Qualifier("chatStreamExecutor") Executor chatStreamExecutor,
            @Qualifier("sseHeartbeatScheduler") ScheduledExecutorService heartbeatScheduler,
            RedisCacheService redisCacheService,
            @Value("${aifix.image-insight.cache-enabled:true}") boolean imageInsightCacheEnabled,
            @Value("${aifix.image-insight.cache-ttl-seconds:3600}") long imageInsightCacheTtlSeconds,
            @Value("${aifix.rag.query-rewrite.enabled:true}") boolean queryRewriteEnabled,
            @Value("${aifix.rag.pure-mode:false}") boolean pureRagMode,
            @Value("${aifix.chat-stream.timeout-seconds:300}") long chatStreamTimeoutSeconds,
            @Value("${aifix.agent.stream.heartbeat-seconds:15}") long heartbeatIntervalSeconds,
            StorageProperties storageProperties
    ) {
        this(hybridRetrievalService, languageModelService, imageDescriptionService, promptTemplateService,
                intentClassificationService, deviceMapper, workOrderMapper, conversationContextService,
                imageInsightExecutor, chatStreamExecutor, heartbeatScheduler, redisCacheService, imageInsightCacheEnabled,
                imageInsightCacheTtlSeconds, queryRewriteEnabled, pureRagMode, chatStreamTimeoutSeconds, heartbeatIntervalSeconds, null,
                storageProperties);
    }

    private RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService,
            IntentClassificationService intentClassificationService,
            DeviceMapper deviceMapper,
            WorkOrderMapper workOrderMapper,
            ConversationContextService conversationContextService,
            Executor imageInsightExecutor,
            Executor chatStreamExecutor,
            ScheduledExecutorService heartbeatScheduler,
            RedisCacheService redisCacheService,
            boolean imageInsightCacheEnabled,
            long imageInsightCacheTtlSeconds,
            boolean queryRewriteEnabled,
            boolean pureRagMode,
            long chatStreamTimeoutSeconds,
            long heartbeatIntervalSeconds,
            Object constructorMarker,
            StorageProperties storageProperties
    ) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.languageModelService = languageModelService;
        this.imageDescriptionService = imageDescriptionService;
        this.promptTemplateService = promptTemplateService;
        this.intentClassificationService = intentClassificationService;
        this.deviceMapper = deviceMapper;
        this.workOrderMapper = workOrderMapper;
        this.conversationContextService = conversationContextService;
        this.imageInsightExecutor = imageInsightExecutor == null ? Runnable::run : imageInsightExecutor;
        this.chatStreamExecutor = chatStreamExecutor == null ? Runnable::run : chatStreamExecutor;
        this.heartbeatScheduler = heartbeatScheduler;
        this.redisCacheService = redisCacheService;
        this.imageInsightCacheEnabled = imageInsightCacheEnabled;
        this.imageInsightCacheTtlSeconds = Math.max(60L, imageInsightCacheTtlSeconds);
        this.queryRewriteEnabled = queryRewriteEnabled;
        this.pureRagMode = pureRagMode;
        this.chatStreamTimeoutMillis = Math.max(1L, chatStreamTimeoutSeconds) * 1000L;
        this.heartbeatIntervalSeconds = Math.max(1L, heartbeatIntervalSeconds);
        this.storageProperties = storageProperties;
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK) {
        return streamChat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, List.of());
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK,
                                 List<String> imageUrls) {
        return streamChat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, imageUrls, null);
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK,
                                 List<String> imageUrls, Long workOrderId) {
        long startedNanos = System.nanoTime();
        List<String> safeImageUrls = sanitizeImageUrls(imageUrls);
        String imageInsight = extractImageInsights(safeImageUrls);
        List<String> modelImageUrls = safeImageUrls.stream()
                .map(this::resolveAccessibleImageUrl)
                .toList();
        DeviceContext deviceContext = resolveDeviceContext(deviceId);
        WorkOrderContext workOrderContext = resolveWorkOrderContext(workOrderId);

        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        IntentClassificationService.Intent intent = classifyIntent(
                // Classify only the user's question. Device metadata is retrieval context,
                // not user intent; including it makes every workbench message look like DEVICE.
                buildRetrievalQuery(normalizedQuery, imageInsight),
                conversationId,
                deviceContext
        );
        if (intent == IntentClassificationService.Intent.GREETING) {
            logTurn("stream-dispatch", conversationId, intent, false, startedNanos);
            log.info("检测到问候/简单闲聊，跳过RAG检索");
            String simplePrompt = promptTemplateService.renderOrDefault("conversation_simple_chat", Map.of("query", normalizedQuery), "你好，我是设备检修助手。");
            return withHeartbeat(languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(simplePrompt, List.of(), null, modelImageUrls, intent.name())
            ));
        }
        if (intent == IntentClassificationService.Intent.IRRELEVANT) {
            logTurn("stream-dispatch", conversationId, intent, false, startedNanos);
            log.info("检测到非设备检修问题，跳过RAG检索");
            String irrelevantPrompt = buildIrrelevantPrompt(normalizedQuery);
            return withHeartbeat(languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(irrelevantPrompt, List.of(), null, modelImageUrls, intent.name())
            ));
        }
        if (Boolean.FALSE.equals(useKnowledge)) {
            logTurn("stream-dispatch", conversationId, intent, false, startedNanos);
            log.info("用户关闭知识库检索，使用直连对话 prompt");
            String directPrompt = buildDirectPrompt(normalizedQuery, imageInsight);
            return withHeartbeat(languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(directPrompt, List.of(), null, modelImageUrls, intent.name())
            ));
        }

        String constraintQuery = buildRetrievalQuery(query, imageInsight);
        String retrievalQuery = buildConversationAwareRetrievalQuery(
                conversationId, query, imageInsight, deviceContext, workOrderContext);
        HybridRetrievalResponse retrieval = retrieve(
                retrievalQuery, constraintQuery, deviceId, useKnowledge, topK, imageTopK);
        if (!hasEvidence(retrieval)) {
            logTurn("stream-dispatch", conversationId, intent, false, startedNanos);
            return withHeartbeat(streamNoEvidenceDegradation(intent));
        }
        String modelPrompt = buildPrompt(query, imageInsight, retrieval, deviceContext, workOrderContext);
        if (pureRagMode) {
            logTurn("stream-dispatch", conversationId, intent, true, startedNanos);
            return withHeartbeat(streamPureRagAnswer(retrieval, intent));
        }
        logTurn("stream-dispatch", conversationId, intent, true, startedNanos);
        return withHeartbeat(languageModelService.streamChat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences(), retrieval, modelImageUrls, intent.name())
        ));
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK) {
        return chat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, List.of());
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK,
                              List<String> imageUrls) {
        return chat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, imageUrls, null);
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK,
                              List<String> imageUrls, Long workOrderId) {
        long startedNanos = System.nanoTime();
        List<String> safeImageUrls = sanitizeImageUrls(imageUrls);
        String imageInsight = extractImageInsights(safeImageUrls);
        List<String> modelImageUrls = safeImageUrls.stream()
                .map(this::resolveAccessibleImageUrl)
                .toList();
        DeviceContext deviceContext = resolveDeviceContext(deviceId);
        WorkOrderContext workOrderContext = resolveWorkOrderContext(workOrderId);

        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        IntentClassificationService.Intent intent = classifyIntent(
                // Keep device context out of intent classification for the same reason as streamChat.
                buildRetrievalQuery(normalizedQuery, imageInsight),
                conversationId,
                deviceContext
        );
        if (intent == IntentClassificationService.Intent.GREETING) {
            log.info("检测到问候/简单闲聊，跳过RAG检索");
            String simplePrompt = promptTemplateService.renderOrDefault("conversation_simple_chat", Map.of("query", normalizedQuery), "你好，我是设备检修助手。");
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(simplePrompt, List.of(), null, modelImageUrls, intent.name())
            );
            logTurn("sync-complete", conversationId, intent, false, startedNanos);
            return new RagChatResult(answer, List.of(), null);
        }
        if (intent == IntentClassificationService.Intent.IRRELEVANT) {
            log.info("检测到非设备检修问题，跳过RAG检索");
            String irrelevantPrompt = buildIrrelevantPrompt(normalizedQuery);
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(irrelevantPrompt, List.of(), null, modelImageUrls, intent.name())
            );
            logTurn("sync-complete", conversationId, intent, false, startedNanos);
            return new RagChatResult(answer, List.of(), null);
        }
        if (Boolean.FALSE.equals(useKnowledge)) {
            log.info("用户关闭知识库检索，使用直连对话 prompt");
            String directPrompt = buildDirectPrompt(normalizedQuery, imageInsight);
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(directPrompt, List.of(), null, modelImageUrls, intent.name())
            );
            logTurn("sync-complete", conversationId, intent, false, startedNanos);
            return new RagChatResult(answer, List.of(), null);
        }

        String constraintQuery = buildRetrievalQuery(query, imageInsight);
        String retrievalQuery = buildConversationAwareRetrievalQuery(
                conversationId, query, imageInsight, deviceContext, workOrderContext);
        HybridRetrievalResponse retrieval = retrieve(
                retrievalQuery, constraintQuery, deviceId, useKnowledge, topK, imageTopK);
        if (!hasEvidence(retrieval)) {
            logTurn("sync-complete", conversationId, intent, false, startedNanos);
            return new RagChatResult(noEvidenceDegradedAnswer(), List.of(), retrieval);
        }
        if (pureRagMode) {
            logTurn("sync-complete", conversationId, intent, true, startedNanos);
            return new RagChatResult(buildPureRagAnswer(retrieval), withoutKnowledgeGraphEvidence(retrieval.imageEvidences()), retrieval);
        }
        String modelPrompt = buildPrompt(query, imageInsight, retrieval, deviceContext, workOrderContext);
        String answer = languageModelService.chat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences(), retrieval, modelImageUrls, intent.name())
        );
        logTurn("sync-complete", conversationId, intent, true, startedNanos);
        return new RagChatResult(answer, retrieval.imageEvidences(), retrieval);
    }

    public RagChatResult retrieveOnly(String query, Long deviceId, Boolean useKnowledge, Integer topK, Integer imageTopK) {
        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        DeviceContext deviceContext = resolveDeviceContext(deviceId);
        String constraintQuery = buildRetrievalQuery(normalizedQuery, "");
        String retrievalQuery = buildRetrievalQuery(normalizedQuery, "", deviceContext);
        HybridRetrievalResponse retrieval = retrieve(
                retrievalQuery, constraintQuery, deviceId, useKnowledge, topK, imageTopK);
        return new RagChatResult("", retrieval.imageEvidences(), retrieval);
    }

    private List<String> sanitizeImageUrls(List<String> imageUrls) {
        if (imageUrls == null) {
            return List.of();
        }
        return imageUrls.stream()
                .filter(url -> url != null && !url.isBlank())
                .map(String::strip)
                .distinct()
                .toList();
    }

    /**
     * 用视觉模型提取现场图片中的设备信息、故障现象，失败时返回空字符串（降级不阻断）。
     */
    private String extractImageInsights(List<String> imageUrls) {
        if (imageUrls.isEmpty()) {
            return "";
        }
        List<CompletableFuture<String>> futures = imageUrls.stream()
                .map(imageUrl -> CompletableFuture.supplyAsync(() -> describeImageWithCache(imageUrl), imageInsightExecutor))
                .toList();
        List<String> insights = new ArrayList<>();
        for (CompletableFuture<String> future : futures) {
            try {
                String insight = future.join();
                if (insight != null && !insight.isBlank()) insights.add(insight);
            } catch (Exception exception) {
                log.warn("现场图片识别失败，已降级跳过: error={}", safeError(exception));
            }
        }
        return String.join("\n---\n", insights);
    }

    /**
     * 把浏览器侧图片地址转成视觉模型可访问的形式。
     * 上传目录的公共路径（/files/...，含带浏览器 origin 的完整 URL）改为从本地磁盘读取为 data URL，
     * 避免后端容器无法回访浏览器 origin（如本地开发 localhost:5173）导致视觉调用失败。
     */
    private String resolveAccessibleImageUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank() || storageProperties == null) {
            return imageUrl;
        }
        String publicPrefix = storageProperties.publicPrefix() == null || storageProperties.publicPrefix().isBlank()
                ? "/files"
                : storageProperties.publicPrefix().strip();
        String path = imageUrl;
        try {
            URI uri = new URI(imageUrl);
            if (uri.isAbsolute()) {
                String uriPath = uri.getPath();
                // data: URL 没有传统 path；保留原始内容，交给模型适配器继续处理。
                if (uriPath != null && !uriPath.isBlank()) {
                    path = uriPath;
                }
            }
        } catch (Exception ignored) {
            // 非 URL 形式（data:/相对路径）按原样处理。
        }
        if (!path.startsWith(publicPrefix) || storageProperties.uploadDir() == null) {
            return imageUrl;
        }
        try {
            Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
            Path target = uploadDir.resolve(path.substring(publicPrefix.length()).replaceFirst("^/+", "")).normalize();
            if (!target.startsWith(uploadDir) || !Files.isRegularFile(target)) {
                return imageUrl;
            }
            byte[] bytes = Files.readAllBytes(target);
            String mime = Files.probeContentType(target);
            return "data:" + (mime == null || mime.isBlank() ? "image/jpeg" : mime) + ";base64,"
                    + Base64.getEncoder().encodeToString(bytes);
        } catch (Exception exception) {
            log.warn("现场图片本地读取失败，按原始 URL 传递 error={}", safeError(exception));
            return imageUrl;
        }
    }

    private String describeImageWithCache(String imageUrl) {
        String key = "aifix:rag:image-insight:" + sha256(imageUrl);
        if (imageInsightCacheEnabled && redisCacheService != null) {
            try {
                String cached = redisCacheService.get(key).orElse("");
                if (!cached.isBlank()) return cached;
            } catch (Exception ignored) {
                // Cache failures degrade to the vision provider.
            }
        }
        try {
            String insight = imageDescriptionService.describe(resolveAccessibleImageUrl(imageUrl), null);
            if (insight != null && !insight.isBlank() && imageInsightCacheEnabled && redisCacheService != null) {
                try {
                    redisCacheService.set(key, insight, java.time.Duration.ofSeconds(imageInsightCacheTtlSeconds));
                } catch (Exception ignored) {
                    // Cache failures must not affect image analysis.
                }
            }
            return insight;
        } catch (Exception exception) {
            throw new IllegalStateException(safeError(exception));
        }
    }

    /**
     * 将用户原始 query 与图片识别结果合并为检索 query。
     */
    private String buildRetrievalQuery(String query, String imageInsight) {
        String normalizedQuery = normalizeRetrievalQuestion(query);
        if (imageInsight == null || imageInsight.isBlank()) {
            return normalizedQuery;
        }
        if (normalizedQuery.isBlank()) {
            return "现场图片信息：" + imageInsight;
        }
        return normalizedQuery + "\n现场图片信息：" + imageInsight;
    }

    private String buildRetrievalQuery(String query, String imageInsight, DeviceContext deviceContext) {
        return buildRetrievalQuery(query, imageInsight, deviceContext, WorkOrderContext.empty());
    }

    private String buildRetrievalQuery(String query, String imageInsight, DeviceContext deviceContext, WorkOrderContext workOrderContext) {
        String retrievalQuery = buildRetrievalQuery(query, imageInsight);
        String deviceBlock = buildDeviceContextBlock(deviceContext, retrievalQuery);
        if (!deviceBlock.isBlank()) {
            retrievalQuery = retrievalQuery.isBlank() ? deviceBlock : retrievalQuery + "\n" + deviceBlock;
        }
        if (workOrderContext != null && !workOrderContext.isBlank()) {
            // 引用工单只进召回，不作为“动作+对象”短语约束，避免稀释用户问题本身。
            retrievalQuery = retrievalQuery.isBlank()
                    ? "现场工单：" + workOrderContext.text()
                    : retrievalQuery + "\n现场工单：" + workOrderContext.text();
        }
        return retrievalQuery;
    }

    /**
     * 将承接式短追问绑定到上一轮有实际主题的用户问题，再交给混合检索。
     *
     * 模型对话上下文由 LanguageModelService 负责，但 RAG 召回在模型调用之前执行；
     * 原实现只把“然后呢？”送入向量检索，置信度自然为 0，随后直接触发保守降级。
     * 这里不改写用户原话（原话仍进入最终模型提示词），只扩展召回 query。
     */
    private String buildConversationAwareRetrievalQuery(
            String conversationId,
            String query,
            String imageInsight,
            DeviceContext deviceContext,
            WorkOrderContext workOrderContext
    ) {
        String fallbackQuery = buildRetrievalQuery(query, imageInsight, deviceContext, workOrderContext);
        if (!queryRewriteEnabled
                || conversationContextService == null
                || conversationId == null
                || conversationId.isBlank()
                || !isShortFollowUp(query)) {
            return fallbackQuery;
        }

        try {
            List<Map<String, String>> history = conversationContextService
                    .recentMessagesForRetrieval(conversationId);
            String anchor = findRetrievalAnchor(history);
            if (anchor.isBlank()) {
                return fallbackQuery;
            }

            String currentQuestion = normalizeRetrievalQuestion(query);
            String rewrittenQuery = "上一轮用户问题：" + truncateRetrievalContext(anchor)
                    + "\n当前用户追问：" + truncateRetrievalContext(currentQuestion);
            String retrievalQuery = buildRetrievalQuery(
                    rewrittenQuery, imageInsight, deviceContext, workOrderContext);
            log.debug("RAG follow-up query rewritten: conversationId={}, historySize={}, anchorChars={}, queryChars={}",
                    conversationId, history == null ? 0 : history.size(), anchor.length(), retrievalQuery.length());
            return retrievalQuery;
        } catch (Exception exception) {
            // 会话历史读取失败不应阻断本轮对话；退回原始 query，保留现有降级路径。
            log.debug("RAG follow-up query rewrite skipped: conversationId={}, error={}",
                    conversationId, safeError(exception));
            return fallbackQuery;
        }
    }

    private String findRetrievalAnchor(List<Map<String, String>> history) {
        if (history == null || history.isEmpty()) {
            return "";
        }
        String latestUserMessage = "";
        for (int index = history.size() - 1; index >= 0; index--) {
            Map<String, String> message = history.get(index);
            if (message == null || !"user".equalsIgnoreCase(message.get("role"))) {
                continue;
            }
            String content = normalizeRetrievalQuestion(message.get("content"));
            if (content.isBlank()) {
                continue;
            }
            if (latestUserMessage.isBlank()) {
                latestUserMessage = content;
            }
            if (!isShortFollowUp(content)) {
                return content;
            }
        }
        return latestUserMessage;
    }

    private String truncateRetrievalContext(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String normalized = text.strip();
        return normalized.length() <= 1600 ? normalized : normalized.substring(0, 1600);
    }

    /**
     * 加载引用工单上下文：单号 + 故障现象，缺省/不存在时返回空上下文，行为与旧版一致。
     */
    private WorkOrderContext resolveWorkOrderContext(Long workOrderId) {
        if (workOrderId == null || workOrderMapper == null) {
            return WorkOrderContext.empty();
        }
        try {
            WorkOrder workOrder = workOrderMapper.selectById(workOrderId);
            if (workOrder == null || Integer.valueOf(1).equals(workOrder.getDeleted())) {
                return WorkOrderContext.empty();
            }
            String orderNo = firstNonBlankText(workOrder.getWorkOrderNo(), String.valueOf(workOrder.getId()));
            String problem = firstNonBlankText(
                    workOrder.getProblemDesc(),
                    workOrder.getFaultPhenomenon(),
                    workOrder.getTitle()
            );
            if (problem == null || problem.isBlank()) {
                problem = "现场问题待核实";
            }
            return new WorkOrderContext(orderNo, problem);
        } catch (Exception exception) {
            log.warn("引用工单上下文加载失败，已降级忽略: workOrderId={}, error={}", workOrderId, safeError(exception));
            return WorkOrderContext.empty();
        }
    }

    private String firstNonBlankText(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        return null;
    }

    private String buildDeviceContextBlock(DeviceContext deviceContext, String existingQuery) {
        if (deviceContext == null || deviceContext.isEmpty()) {
            return "";
        }
        List<String> lines = new ArrayList<>();
        if (hasText(deviceContext.model()) && !containsIgnoreCase(existingQuery, deviceContext.model())) {
            lines.add("设备型号：" + deviceContext.model());
        }
        if (hasText(deviceContext.name()) && !containsIgnoreCase(existingQuery, deviceContext.name())) {
            lines.add("设备名称：" + deviceContext.name());
        }
        return String.join("\n", lines);
    }

    private String normalizeRetrievalQuestion(String query) {
        if (query == null || query.isBlank()) {
            return "";
        }
        String normalized = query.strip();
        int markerIndex = normalized.lastIndexOf("现场问题：");
        if (markerIndex >= 0) {
            String question = normalized.substring(markerIndex + "现场问题：".length()).strip();
            if (!question.isBlank()) {
                return question;
            }
        }
        markerIndex = normalized.toLowerCase().lastIndexOf("site question:");
        if (markerIndex >= 0) {
            String question = normalized.substring(markerIndex + "site question:".length()).strip();
            if (!question.isBlank()) {
                return question;
            }
        }
        return normalized;
    }

    private String buildDirectPrompt(String query, String imageInsight) {
        String normalizedQuery = query == null || query.isBlank()
                ? promptTemplateService.renderOrDefault("rag_default_query", null, FALLBACK_DEFAULT_QUERY)
                : query.strip();
        String imageInsightBlock = (imageInsight != null && !imageInsight.isBlank())
                ? "\n现场图片识别：\n" + imageInsight
                : "";
        String templateResult = promptTemplateService.render("conversation_direct_chat", Map.of(
                "query", normalizedQuery,
                "image_insight_block", imageInsightBlock
        ));
        if (templateResult != null) {
            return templateResult;
        }
        return FALLBACK_DIRECT_CHAT.formatted(imageInsightBlock, normalizedQuery);
    }

    private String buildIrrelevantPrompt(String query) {
        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        return promptTemplateService.renderOrDefault(
                "conversation_irrelevant",
                Map.of("query", normalizedQuery),
                FALLBACK_IRRELEVANT_CHAT.formatted(normalizedQuery)
        );
    }

    private IntentClassificationService.Intent classifyIntent(
            String query,
            String conversationId,
            DeviceContext deviceContext
    ) {
        if (looksLikeDeviceMaintenanceQuery(query)) {
            return IntentClassificationService.Intent.DEVICE;
        }
        if (hasConversationContext(conversationId, deviceContext) && !isGreetingQuery(query)) {
            // 代词式追问（这/那/怎么/多少…）任何时候都按设备追问处理；
            // 仅靠“短问句”兜底只允许在已有会话中生效，避免首条消息把
            // “一加一等于多少”这类无关问题误判为设备问题并挂上检索引用。
            if (isFollowUpPronounQuery(query)) {
                return IntentClassificationService.Intent.DEVICE;
            }
            if (hasOngoingConversation(conversationId) && isShortFollowUp(query)) {
                return IntentClassificationService.Intent.DEVICE;
            }
        }
        try {
            IntentClassificationService.Intent intent = intentClassificationService.classify(query);
            return intent == null ? IntentClassificationService.Intent.DEVICE : intent;
        } catch (Exception exception) {
            log.warn("意图分类失败，降级执行RAG检索: {}", safeError(exception));
            return IntentClassificationService.Intent.DEVICE;
        }
    }

    private boolean hasOngoingConversation(String conversationId) {
        return conversationId != null && !conversationId.isBlank();
    }

    /** 代词/承接式追问前缀，视为对当前设备与话题的延续。 */
    private boolean isFollowUpPronounQuery(String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String normalized = query.strip();
        return normalized.matches("^(这|那|它|该|还|是否|多少|哪里|怎么|呢|如果|然后|继续|还有).*");
    }

    private boolean hasConversationContext(String conversationId, DeviceContext deviceContext) {
        return (conversationId != null && !conversationId.isBlank())
                || (deviceContext != null && !deviceContext.isEmpty());
    }

    private boolean isShortFollowUp(String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String normalized = query.strip();
        return normalized.length() <= 12
                || normalized.matches("^(这|那|它|该|还|是否|多少|哪里|怎么|呢|如果|然后|继续|还有).*" );
    }

    private boolean isGreetingQuery(String query) {
        return query != null && query.strip().matches("(?i)^(你好|您好|嗨|hi|hello|hey|谢谢|感谢|好的|明白|知道了|ok)$");
    }

    private boolean looksLikeDeviceMaintenanceQuery(String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String normalized = query.toLowerCase();
        return List.of(
                "设备", "检修", "维修", "故障", "异常", "报警", "巡检", "保养", "停机", "断电",
                "水泵", "泵", "电机", "轴承", "联轴器", "风机", "变频器", "变压器",
                "振动", "温升", "温度", "过热", "异响", "漏油", "润滑",
                "pump", "motor", "bearing", "vibration", "temperature", "maintenance", "repair", "fault", "alarm"
        ).stream().anyMatch(normalized::contains);
    }

    private HybridRetrievalResponse retrieve(
            String query,
            String constraintQuery,
            Long deviceId,
            Boolean useKnowledge,
            Integer topK,
            Integer imageTopK
    ) {
        if (Boolean.FALSE.equals(useKnowledge)) {
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
        try {
            int resolvedTopK = topK == null ? DEFAULT_TEXT_TOP_K : topK;
            int resolvedImageTopK = imageTopK == null ? DEFAULT_IMAGE_TOP_K : imageTopK;
            HybridRetrievalResponse retrieval = query.equals(constraintQuery)
                    ? hybridRetrievalService.retrieve(query, deviceId, resolvedTopK, resolvedImageTopK)
                    : hybridRetrievalService.retrieve(
                            query, constraintQuery, deviceId, resolvedTopK, resolvedImageTopK);
            return retrieval;
        } catch (Exception exception) {
            log.warn("RAG 混合检索失败，已降级返回空结果: {}", safeError(exception));
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
    }

    private String buildPrompt(String query, String imageInsight, HybridRetrievalResponse retrieval, DeviceContext deviceContext) {
        return buildPrompt(query, imageInsight, retrieval, deviceContext, WorkOrderContext.empty());
    }

    private String buildPrompt(String query, String imageInsight, HybridRetrievalResponse retrieval, DeviceContext deviceContext, WorkOrderContext workOrderContext) {
        String normalizedQuery = query == null || query.isBlank()
                ? promptTemplateService.renderOrDefault("rag_default_query", null, FALLBACK_DEFAULT_QUERY)
                : query.strip();

        String imageInsightBlock = (imageInsight != null && !imageInsight.isBlank())
                ? "\n\n现场图片识别：\n" + imageInsight
                : "";
        String workOrderBlock = (workOrderContext != null && !workOrderContext.isBlank())
                ? "\n当前引用工单：" + workOrderContext.text()
                : "";
        // 最终提示词只使用 mergedEvidences 的最终顺序，按 evidenceType 分组，不得再使用重排前列表。
        List<RagEvidence> merged = retrieval.mergedEvidences() == null ? List.of() : retrieval.mergedEvidences();
        // 可引用证据（与 finalReferences 共用同一份去重列表）：编号 [1]..[N] 与前端引用条 1:1 对齐。
        // 其余证据作为补充证据附加，提示词要求模型不得为其标注编号。
        List<RagEvidence> citable = ChatGenerationOptions.citationList(
                retrieval, ChatGenerationOptions.DEFAULT_CITATION_COUNT);
        Map<String, Integer> citableIndex = new LinkedHashMap<>();
        for (int index = 0; index < citable.size(); index++) {
            citableIndex.put(evidenceKey(citable.get(index)), index + 1);
        }
        List<RagEvidence> textMerged = merged.stream()
                .filter(evidence -> evidence != null && evidence.evidenceType() == RagEvidenceType.TEXT)
                .limit(PROMPT_TEXT_EVIDENCE_LIMIT)
                .toList();
        List<RagEvidence> imageMerged = merged.stream()
                .filter(evidence -> evidence != null && evidence.evidenceType() == RagEvidenceType.IMAGE)
                .limit(PROMPT_IMAGE_EVIDENCE_LIMIT)
                .toList();
        String textEvidence = formatNumberedEvidences(textMerged, citableIndex, MAX_TEXT_CHARS);
        String imageEvidence = formatNumberedEvidences(imageMerged, citableIndex, MAX_IMAGE_CHARS);
        String templateResult = promptTemplateService.render("rag_system", Map.of(
                "text_evidence", textEvidence,
                "image_evidence", imageEvidence,
                "image_insight_block", imageInsightBlock,
                "work_order_block", workOrderBlock,
                "query", normalizedQuery,
                "device_model", deviceContext == null ? "" : nullToText(deviceContext.model()),
                "device_name", deviceContext == null ? "" : nullToText(deviceContext.name())
        ));
        if (templateResult != null) {
            return templateResult;
        }
        return FALLBACK_RAG_SYSTEM.formatted(textEvidence, imageEvidence, imageInsightBlock, workOrderBlock, normalizedQuery);
    }

    /**
     * 编号证据格式化：可引用证据输出 [n] 编号（n 与 finalReferences 顺序对齐），
     * 补充证据标记为“补充证据”，提示词要求模型不得为其标注编号。
     */
    private String formatNumberedEvidences(
            List<RagEvidence> evidences,
            Map<String, Integer> citableIndex,
            int maxContentChars
    ) {
        if (evidences == null || evidences.isEmpty()) {
            return "无";
        }
        return evidences.stream()
                .map(evidence -> {
                    Integer number = citableIndex.get(evidenceKey(evidence));
                    if (number != null) {
                        return formatCitableEvidence(number, evidence, maxContentChars);
                    }
                    return "【补充证据，不得在正文标注编号】" + formatEvidenceBody(evidence, maxContentChars);
                })
                .collect(Collectors.joining("\n\n"));
    }

    /** 可引用证据正文块：编号 + 标题/页码 + 内容，不输出检索内部标签。 */
    private String formatCitableEvidence(int number, RagEvidence evidence, int maxContentChars) {
        StringBuilder builder = new StringBuilder();
        builder.append("[").append(number).append("] ");
        if (evidence.title() != null && !evidence.title().isBlank()) {
            builder.append(evidence.title()).append(" ");
        }
        if (evidence.pageNo() != null) {
            builder.append("《").append(evidence.pageNo()).append("》");
        }
        builder.append("score=").append(evidence.score() == null ? 0.0D : evidence.score()).append("\n");
        builder.append(truncate(evidence.content(), maxContentChars));
        return builder.toString();
    }

    /** 证据内容块（不含编号前缀），供补充证据使用。 */
    private String formatEvidenceBody(RagEvidence evidence, int maxContentChars) {
        StringBuilder builder = new StringBuilder();
        if (evidence.title() != null && !evidence.title().isBlank()) {
            builder.append(evidence.title()).append(" ");
        }
        if (evidence.pageNo() != null) {
            builder.append("《").append(evidence.pageNo()).append("》");
        }
        builder.append("score=").append(evidence.score() == null ? 0.0D : evidence.score()).append("\n");
        builder.append(truncate(evidence.content(), maxContentChars));
        return builder.toString();
    }

    /** 证据去重键，与 ChatGenerationOptions 引用编号共用同一口径（TEXT:chunkId / IMAGE:imageId）。 */
    private String evidenceKey(RagEvidence evidence) {
        if (evidence == null) {
            return "";
        }
        return (evidence.evidenceType() == RagEvidenceType.IMAGE ? "IMAGE:" : "TEXT:")
                + (evidence.evidenceType() == RagEvidenceType.IMAGE
                ? nullToText(evidence.imageId())
                : nullToText(evidence.chunkId()));
    }

    private boolean hasEvidence(HybridRetrievalResponse retrieval) {
        return retrieval != null && retrieval.hasEvidence();
    }

    private List<RagEvidence> withoutKnowledgeGraphEvidence(List<RagEvidence> evidences) {
        if (evidences == null || evidences.isEmpty()) {
            return List.of();
        }
        return evidences.stream()
                .filter(evidence -> evidence != null && !isSupplementalGraphEvidence(evidence))
                .toList();
    }

    private boolean isSupplementalGraphEvidence(RagEvidence evidence) {
        return evidence != null
                && evidence.metadata() != null
                && "knowledge_graph".equalsIgnoreCase(String.valueOf(evidence.metadata().get("source")));
    }

    private void logTurn(String phase, String conversationId,
                         IntentClassificationService.Intent intent,
                         boolean retrievalHit, long startedNanos) {
        String model = languageModelService == null ? "none" : languageModelService.selectedModel();
        log.info("chat turn: phase={}, conversationId={}, intent={}, model={}, retrievalHit={}, latencyMs={}",
                phase,
                conversationId == null ? "" : conversationId,
                intent == null ? "UNKNOWN" : intent.name(),
                model == null || model.isBlank() ? "unknown" : model,
                retrievalHit,
                (System.nanoTime() - startedNanos) / 1_000_000L);
    }

    private String noEvidenceDegradedAnswer() {
        return NO_EVIDENCE_DEGRADED_ANSWER.strip();
    }

    private SseEmitter streamNoEvidenceDegradation(IntentClassificationService.Intent intent) {
        SseEmitter emitter = new SseEmitter(chatStreamTimeoutMillis);
        String answer = noEvidenceDegradedAnswer();
        CompletableFuture.runAsync(() -> {
            try {
                emitter.send(SseEmitter.event().name("message").data(Map.of("content", answer)));
                emitter.send(SseEmitter.event().name("done").data(Map.of(
                        "answer", answer,
                        "references", List.of(),
                        "images", List.of(),
                        "intent", intent == null ? "DEVICE" : intent.name()
                )));
                emitter.complete();
            } catch (Exception exception) {
                emitter.completeWithError(exception);
            }
        }, chatStreamExecutor);
        return emitter;
    }

    private SseEmitter streamPureRagAnswer(HybridRetrievalResponse retrieval, IntentClassificationService.Intent intent) {
        SseEmitter emitter = new SseEmitter(chatStreamTimeoutMillis);
        String answer = buildPureRagAnswer(retrieval);
        CompletableFuture.runAsync(() -> {
            try {
                emitter.send(SseEmitter.event().name("message").data(Map.of("content", answer)));
                emitter.send(SseEmitter.event().name("done").data(Map.of(
                        "answer", answer,
                        "references", withoutKnowledgeGraphEvidence(retrieval == null ? null : retrieval.mergedEvidences()),
                        "images", withoutKnowledgeGraphEvidence(retrieval == null ? null : retrieval.imageEvidences()),
                        "intent", intent == null ? "DEVICE" : intent.name()
                )));
                emitter.complete();
            } catch (Exception exception) {
                emitter.completeWithError(exception);
            }
        }, chatStreamExecutor);
        return emitter;
    }

    private String buildPureRagAnswer(HybridRetrievalResponse retrieval) {
        List<RagEvidence> evidences = withoutKnowledgeGraphEvidence(
                retrieval == null ? null : retrieval.mergedEvidences());
        if (evidences.isEmpty()) {
            return noEvidenceDegradedAnswer();
        }
        RagEvidence first = evidences.get(0);
        String title = first.title() == null || first.title().isBlank() ? "知识库资料" : first.title();
        String page = first.pageNo() == null ? "" : "第" + first.pageNo() + "页";
        return "纯检索模式：请以《" + title + "》" + page + "中的原文为准。首条相关依据："
                + truncate(first.content(), 500);
    }

    private SseEmitter withHeartbeat(SseEmitter emitter) {
        if (emitter == null || heartbeatScheduler == null) return emitter;
        ScheduledFuture<?> heartbeat = heartbeatScheduler.scheduleAtFixedRate(() -> {
            try {
                emitter.send(SseEmitter.event().name("heartbeat").data(Map.of("timestamp", System.currentTimeMillis())));
            } catch (Exception exception) {
                emitter.complete();
            }
        }, heartbeatIntervalSeconds, heartbeatIntervalSeconds, TimeUnit.SECONDS);
        Runnable cancel = () -> heartbeat.cancel(false);
        emitter.onCompletion(cancel);
        emitter.onTimeout(cancel);
        emitter.onError(error -> cancel.run());
        return emitter;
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

    private String safeError(Exception exception) {
        String message = exception == null ? "" : exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message.replaceAll("(?i)(api[-_ ]?key|authorization|bearer|password|secret)\\s*[:=]\\s*[^\\s,;]+", "$1=***");
    }

    private String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }

    private String nullToText(Object value) {
        return value == null ? "NA" : String.valueOf(value);
    }

    private DeviceContext resolveDeviceContext(Long deviceId) {
        if (deviceId == null || deviceMapper == null) {
            return DeviceContext.empty();
        }
        try {
            Device device = deviceMapper.selectById(deviceId);
            if (device == null || Integer.valueOf(1).equals(device.getDeleted())) {
                return DeviceContext.empty();
            }
            return new DeviceContext(device.getDeviceModel(), device.getDeviceName());
        } catch (Exception exception) {
            log.warn("设备上下文加载失败，已降级不追加设备型号: deviceId={}, error={}", deviceId, safeError(exception));
            return DeviceContext.empty();
        }
    }

    private boolean containsIgnoreCase(String text, String needle) {
        if (!hasText(text) || !hasText(needle)) {
            return false;
        }
        return text.toLowerCase(java.util.Locale.ROOT).contains(needle.toLowerCase(java.util.Locale.ROOT));
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private record DeviceContext(String model, String name) {
        static DeviceContext empty() {
            return new DeviceContext("", "");
        }

        boolean isEmpty() {
            return (model == null || model.isBlank()) && (name == null || name.isBlank());
        }
    }

    private record WorkOrderContext(String orderNo, String problem) {

        /** 工单文本进入召回/重排 query 的截断长度：防止长故障现象撑爆本地 rerank 物理 batch，也避免稀释相关性打分。 */
        private static final int WORK_ORDER_CONTEXT_MAX_CHARS = 400;

        static WorkOrderContext empty() {
            return new WorkOrderContext("", "");
        }

        boolean isBlank() {
            return (orderNo == null || orderNo.isBlank()) && (problem == null || problem.isBlank());
        }

        String text() {
            String orderText = orderNo == null || orderNo.isBlank() ? "" : orderNo;
            String problemText = problem == null || problem.isBlank() ? "" : problem;
            if (problemText.length() > WORK_ORDER_CONTEXT_MAX_CHARS) {
                problemText = problemText.substring(0, WORK_ORDER_CONTEXT_MAX_CHARS);
            }
            if (orderText.isBlank()) {
                return problemText;
            }
            if (problemText.isBlank()) {
                return orderText;
            }
            return orderText + "，故障现象：" + problemText;
        }
    }
}
