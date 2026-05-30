package com.it.g.aifix.service;

import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagChatResult;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.service.ai.image.ImageDescriptionService;
import com.it.g.aifix.service.model.LanguageModelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class RagOrchestratorService {
    private static final Logger log = LoggerFactory.getLogger(RagOrchestratorService.class);

    private static final int DEFAULT_TEXT_TOP_K = 5;
    private static final int DEFAULT_IMAGE_TOP_K = 3;
    private static final int MAX_TEXT_CHARS = 1200;
    private static final int MAX_IMAGE_CHARS = 800;

    private static final String FALLBACK_DEFAULT_QUERY = "请给出设备维修建议。";
    private static final String FALLBACK_NO_EVIDENCE_PREFIX = "未命中知识库证据。请先明确说明该情况，然后仅基于通用设备维修原则给出保守建议。";
    private static final String FALLBACK_RAG_SYSTEM = """
            你是专业设备维修问答助手。请严格基于以下文本证据和图片证据回答用户问题。
            要求：
            1. 优先依据证据回答，不得编造手册中没有的参数。
            2. 涉及安装位置、对齐标记、拆装顺序、扭矩、间隙、接线等内容时，如有图片证据，必须引用图片。
            3. 如果证据不足，明确说明需要现场复核或补充手册页。
            4. 回答包含：
               一、结论
               二、依据
               三、操作步骤
               四、风险提示
               五、参考图片

            文本证据：
            %s

            图片证据：
            %s
            %s

            用户问题：
            %s
            """;

    // 简单问候和闲聊的模式
    private static final Pattern SIMPLE_GREETING_PATTERN = Pattern.compile(
            "^(你好|您好|嗨|hi|hello|hey|早上好|下午好|晚上好|在吗|在不在|你是谁|你是啥|你能做什么|你能干啥|帮助|help|谢谢|感谢|好的|明白|知道了|嗯|哦|ok|OK)$",
            Pattern.CASE_INSENSITIVE
    );

    // 设备相关问题的关键词
    private static final Pattern DEVICE_KEYWORD_PATTERN = Pattern.compile(
            "(故障|异常|报警|维修|检修|维护|保养|振动|温度|压力|泄漏|噪音|磨损|更换|拆装|安装|参数|设置|调整|检查|排查|处理|解决|诊断|原因|分析|步骤|流程|方案|工单|SOP|手册)",
            Pattern.CASE_INSENSITIVE
    );

    // 简单回复的prompt
    private static final String SIMPLE_CHAT_PROMPT = """
            【重要指令】你是一个友好的设备检修助手。用户刚刚发送了一条简单的问候或闲聊消息。

            【严格要求】
            1. 绝对禁止使用"一、二、三"等分章节格式
            2. 绝对禁止使用表格、列表等结构化格式
            3. 绝对禁止包含"结论"、"依据"、"操作步骤"、"风险提示"、"参考图片"等章节标题
            4. 用1-2句简短、自然的口语回复即可
            5. 如果是问候，简单回应，可以问用户需要什么帮助

            用户消息：%s
            """;

    // 无证据时的简洁prompt
    private static final String NO_EVIDENCE_CONCISE_PROMPT = """
            【重要指令】用户询问了设备问题，但知识库中没有找到相关证据。

            【严格要求】
            1. 用2-3句简洁的语言回复
            2. 简要说明未找到相关证据
            3. 建议用户提供更多细节
            4. 绝对禁止使用"一、二、三"等分章节格式
            5. 绝对禁止使用表格格式

            用户问题：%s
            """;

    private final HybridRetrievalService hybridRetrievalService;
    private final LanguageModelService languageModelService;
    private final ImageDescriptionService imageDescriptionService;
    private final PromptTemplateService promptTemplateService;

    public RagOrchestratorService(
            HybridRetrievalService hybridRetrievalService,
            LanguageModelService languageModelService,
            ImageDescriptionService imageDescriptionService,
            PromptTemplateService promptTemplateService
    ) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.languageModelService = languageModelService;
        this.imageDescriptionService = imageDescriptionService;
        this.promptTemplateService = promptTemplateService;
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK) {
        return streamChat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, List.of());
    }

    public SseEmitter streamChat(String conversationId, String query, Long deviceId,
                                 Boolean useKnowledge, Integer topK, Integer imageTopK,
                                 List<String> imageUrls) {
        List<String> safeImageUrls = sanitizeImageUrls(imageUrls);
        String imageInsight = extractImageInsights(safeImageUrls);

        // 判断是否为简单问题，如果是则跳过RAG检索
        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        if (isSimpleQuestion(normalizedQuery)) {
            log.info("检测到简单问题，跳过RAG检索: {}", normalizedQuery);
            String simplePrompt = String.format(SIMPLE_CHAT_PROMPT, normalizedQuery);
            return languageModelService.streamChat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(simplePrompt, List.of(), null, safeImageUrls)
            );
        }

        String retrievalQuery = buildRetrievalQuery(query, imageInsight);
        HybridRetrievalResponse retrieval = retrieve(retrievalQuery, deviceId, useKnowledge, topK, imageTopK);
        String modelPrompt = buildPrompt(query, imageInsight, retrieval);
        return languageModelService.streamChat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences(), retrieval, safeImageUrls)
        );
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK) {
        return chat(conversationId, query, deviceId, useKnowledge, topK, imageTopK, List.of());
    }

    public RagChatResult chat(String conversationId, String query, Long deviceId,
                              Boolean useKnowledge, Integer topK, Integer imageTopK,
                              List<String> imageUrls) {
        List<String> safeImageUrls = sanitizeImageUrls(imageUrls);
        String imageInsight = extractImageInsights(safeImageUrls);

        // 判断是否为简单问题，如果是则跳过RAG检索
        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        if (isSimpleQuestion(normalizedQuery)) {
            log.info("检测到简单问题，跳过RAG检索: {}", normalizedQuery);
            String simplePrompt = String.format(SIMPLE_CHAT_PROMPT, normalizedQuery);
            String answer = languageModelService.chat(
                    conversationId,
                    query,
                    new ChatGenerationOptions(simplePrompt, List.of(), null, safeImageUrls)
            );
            return new RagChatResult(answer, List.of(), null);
        }

        String retrievalQuery = buildRetrievalQuery(query, imageInsight);
        HybridRetrievalResponse retrieval = retrieve(retrievalQuery, deviceId, useKnowledge, topK, imageTopK);
        String modelPrompt = buildPrompt(query, imageInsight, retrieval);
        String answer = languageModelService.chat(
                conversationId,
                query,
                new ChatGenerationOptions(modelPrompt, retrieval.imageEvidences(), retrieval, safeImageUrls)
        );
        return new RagChatResult(answer, retrieval.imageEvidences(), retrieval);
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
        List<String> insights = new ArrayList<>();
        for (String imageUrl : imageUrls) {
            try {
                String insight = imageDescriptionService.describe(imageUrl, null);
                if (insight != null && !insight.isBlank()) {
                    insights.add(insight);
                }
            } catch (Exception exception) {
                log.warn("现场图片识别失败，已降级跳过: url={}, error={}", imageUrl, exception.getMessage());
            }
        }
        return String.join("\n---\n", insights);
    }

    /**
     * 将用户原始 query 与图片识别结果合并为检索 query。
     */
    private String buildRetrievalQuery(String query, String imageInsight) {
        String normalizedQuery = query == null || query.isBlank() ? "" : query.strip();
        if (imageInsight == null || imageInsight.isBlank()) {
            return normalizedQuery;
        }
        if (normalizedQuery.isBlank()) {
            return "现场图片信息：" + imageInsight;
        }
        return normalizedQuery + "\n现场图片信息：" + imageInsight;
    }

    private HybridRetrievalResponse retrieve(String query, Long deviceId, Boolean useKnowledge, Integer topK, Integer imageTopK) {
        if (Boolean.FALSE.equals(useKnowledge)) {
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
        try {
            return hybridRetrievalService.retrieve(
                    query,
                    deviceId,
                    topK == null ? DEFAULT_TEXT_TOP_K : topK,
                    imageTopK == null ? DEFAULT_IMAGE_TOP_K : imageTopK
            );
        } catch (Exception exception) {
            log.warn("RAG 混合检索失败，已降级返回空结果: {}", exception.getMessage());
            return new HybridRetrievalResponse(query, List.of(), List.of(), List.of());
        }
    }

    private String buildPrompt(String query, String imageInsight, HybridRetrievalResponse retrieval) {
        String normalizedQuery = query == null || query.isBlank()
                ? promptTemplateService.renderOrDefault("rag_default_query", null, FALLBACK_DEFAULT_QUERY)
                : query.strip();

        // 判断是否为简单问题
        if (isSimpleQuestion(normalizedQuery)) {
            log.info("检测到简单问题，使用简单回复prompt: {}", normalizedQuery);
            return String.format(SIMPLE_CHAT_PROMPT, normalizedQuery);
        }

        String imageInsightBlock = (imageInsight != null && !imageInsight.isBlank())
                ? "\n\n现场图片识别：\n" + imageInsight
                : "";
        if (retrieval == null || !retrieval.hasEvidence()) {
            // 没有找到证据时，使用简洁prompt
            return String.format(NO_EVIDENCE_CONCISE_PROMPT, normalizedQuery);
        }
        String textEvidence = formatEvidences(retrieval.textEvidences(), MAX_TEXT_CHARS);
        String imageEvidence = formatEvidences(retrieval.imageEvidences(), MAX_IMAGE_CHARS);
        String templateResult = promptTemplateService.render("rag_system", Map.of(
                "text_evidence", textEvidence,
                "image_evidence", imageEvidence,
                "image_insight_block", imageInsightBlock,
                "query", normalizedQuery
        ));
        if (templateResult != null) {
            return templateResult;
        }
        return FALLBACK_RAG_SYSTEM.formatted(textEvidence, imageEvidence, imageInsightBlock, normalizedQuery);
    }

    /**
     * 判断是否为简单问题（问候、闲聊等）
     */
    private boolean isSimpleQuestion(String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String trimmed = query.trim();
        // 短文本且匹配问候模式
        if (trimmed.length() <= 10 && SIMPLE_GREETING_PATTERN.matcher(trimmed).matches()) {
            return true;
        }
        // 不包含设备相关关键词的短文本（长度限制改为10个字符）
        if (trimmed.length() <= 10 && !DEVICE_KEYWORD_PATTERN.matcher(trimmed).find()) {
            return true;
        }
        return false;
    }

    private String formatEvidences(List<RagEvidence> evidences, int maxContentChars) {
        if (evidences == null || evidences.isEmpty()) {
            return "无";
        }
        return evidences.stream()
                .map(evidence -> formatEvidence(evidence, maxContentChars))
                .collect(Collectors.joining("\n\n"));
    }

    private String formatEvidence(RagEvidence evidence, int maxContentChars) {
        String label = evidence.evidenceType() == RagEvidenceType.IMAGE
                ? "IMG-" + nullToText(evidence.imageId())
                : "TXT-" + nullToText(evidence.chunkId());
        StringBuilder builder = new StringBuilder();
        builder.append("[").append(label).append("] ");
        if (evidence.title() != null && !evidence.title().isBlank()) {
            builder.append(evidence.title()).append(" ");
        }
        if (evidence.pageNo() != null) {
            builder.append("page=").append(evidence.pageNo()).append(" ");
        }
        if (evidence.imageUrl() != null && !evidence.imageUrl().isBlank()) {
            builder.append("imageUrl=").append(evidence.imageUrl()).append(" ");
        }
        builder.append("score=").append(evidence.score() == null ? 0.0D : evidence.score()).append("\n");
        builder.append(truncate(evidence.content(), maxContentChars));
        return builder.toString();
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
}
