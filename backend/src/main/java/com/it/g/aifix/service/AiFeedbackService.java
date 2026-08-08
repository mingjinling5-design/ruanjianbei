package com.it.g.aifix.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.AiFeedbackSeverity;
import com.it.g.aifix.domain.AiFeedbackStatus;
import com.it.g.aifix.domain.AiFeedbackType;
import com.it.g.aifix.dto.AiFeedbackSubmitRequest;
import com.it.g.aifix.dto.AuditFeedbackRequest;
import com.it.g.aifix.entity.AiFeedback;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.mapper.AiFeedbackMapper;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * AI 反馈业务服务。
 */
@Service
public class AiFeedbackService {

    private final AiFeedbackMapper aiFeedbackMapper;
    private final KnowledgeDocumentService knowledgeDocumentService;
    private final ObjectMapper objectMapper;

    public AiFeedbackService(AiFeedbackMapper aiFeedbackMapper,
                             KnowledgeDocumentService knowledgeDocumentService,
                             ObjectMapper objectMapper) {
        this.aiFeedbackMapper = aiFeedbackMapper;
        this.knowledgeDocumentService = knowledgeDocumentService;
        this.objectMapper = objectMapper;
    }

    /**
     * 提交一条 AI 反馈。
     *
     * @param request 反馈请求
     * @return 已落库的反馈实体
     */
    @Transactional
    public AiFeedback submit(AiFeedbackSubmitRequest request) {
        AiFeedback feedback = new AiFeedback();
        feedback.setConversationId(blankToNull(request.conversationId()));
        feedback.setMessageId(blankToNull(request.messageId()));
        feedback.setSubmitterId(UserContextHolder.get().userId());
        feedback.setDeviceId(request.deviceId());
        feedback.setQuestionText(request.questionText().strip());
        feedback.setOriginalAnswer(blankToNull(request.originalAnswer()));
        feedback.setCorrectedAnswer(request.correctedAnswer().strip());
        feedback.setFeedbackType(AiFeedbackType.normalize(request.feedbackType()));
        feedback.setSeverity(AiFeedbackSeverity.normalize(request.severity()));
        feedback.setTagsJson(toJsonArray(request.tags()));
        feedback.setExpectedSourcesJson(toJsonArray(request.expectedSources()));
        feedback.setFeedbackStatus(AiFeedbackStatus.PENDING);
        feedback.setDeleted(0);
        aiFeedbackMapper.insert(feedback);
        return feedback;
    }

    /**
     * 查询待审核反馈列表。
     *
     * @return 待审核反馈实体列表
     */
    public List<AiFeedback> listPending() {
        return aiFeedbackMapper.selectList(new LambdaQueryWrapper<AiFeedback>()
                .eq(AiFeedback::getDeleted, 0)
                .eq(AiFeedback::getFeedbackStatus, AiFeedbackStatus.PENDING)
                .orderByAsc(AiFeedback::getCreatedAt));
    }

    /**
     * 审核指定反馈。
     *
     * @param id 反馈ID
     * @param request 审核请求
     * @return 审核后的反馈实体
     */
    @Transactional
    public AiFeedback audit(Long id, AuditFeedbackRequest request) {
        AiFeedback feedback = getFeedback(id);
        if (!Integer.valueOf(AiFeedbackStatus.PENDING).equals(feedback.getFeedbackStatus())) {
            throw BusinessException.badRequest("该反馈已审核，不能重复处理");
        }

        if (Boolean.TRUE.equals(request.approved())) {
            approve(feedback, request.reviewRemark());
        } else {
            reject(feedback, request.rejectReason(), request.reviewRemark());
        }
        aiFeedbackMapper.updateById(feedback);
        return feedback;
    }

    private void approve(AiFeedback feedback, String reviewRemark) {
        validateCorrectionQuality(feedback);
        // 审核通过后把修正问答写成已审核TXT文档，再复用文档索引服务完成分块和向量化标记。
        KnowledgeDocument document = knowledgeDocumentService.createApprovedTextDocument(
                buildDocumentTitle(feedback.getQuestionText()),
                "AI_FEEDBACK",
                feedback.getSubmitterId(),
                feedback.getDeviceId(),
                buildKnowledgeText(feedback),
                "ai-feedback-" + feedback.getId() + ".txt"
        );
        feedback.setFeedbackStatus(AiFeedbackStatus.APPROVED);
        feedback.setReviewerId(UserContextHolder.get().userId());
        feedback.setReviewRemark(blankToNull(reviewRemark));
        feedback.setRejectReason(null);
        feedback.setReviewedAt(LocalDateTime.now());
        feedback.setIndexedDocumentId(document.getId());
    }

    /**
     * 审核入库质量校验：避免把“原答案+通用反馈话术”直接作为 correctedAnswer 入库。
     * 覆盖两类低质量修正：修正答案过短，或与原文案高度相似且只追加了通用审核话术。
     */
    private void validateCorrectionQuality(AiFeedback feedback) {
        String corrected = feedback.getCorrectedAnswer();
        String original = feedback.getOriginalAnswer();
        if (corrected == null || corrected.isBlank()) {
            throw BusinessException.badRequest("修正答案不能为空，不能把原答案或通用反馈话术直接入库");
        }
        if (corrected.strip().length() < 10) {
            throw BusinessException.badRequest("修正答案过短，请补充可执行的完整结论后再审核入库");
        }
        if (original != null && !original.isBlank()) {
            String core = stripGenericFeedbackPhrases(corrected);
            String normalizedCore = compact(core);
            String normalizedOriginal = compact(original);
            if (!normalizedCore.isEmpty()
                    && (normalizedOriginal.contains(normalizedCore)
                    || normalizedCore.contains(normalizedOriginal)
                    || overlapRatio(normalizedCore, normalizedOriginal) > 0.8D)) {
                throw BusinessException.badRequest(
                        "修正答案与原文案高度相似且只追加了通用反馈话术，不能直接入库；请改写为可执行的检修结论");
            }
        }
    }

    private String stripGenericFeedbackPhrases(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String stripped = text;
        for (String phrase : GENERIC_FEEDBACK_PHRASES) {
            stripped = stripped.replace(phrase, " ").replace(compact(phrase), " ");
        }
        return stripped.replaceAll("\\s+", " ").strip();
    }

    private static final java.util.List<String> GENERIC_FEEDBACK_PHRASES = java.util.List.of(
            "当前知识库无直接证据",
            "可沉淀为知识库经验",
            "请审核该回答",
            "是否生成作业指导",
            "请补充设备型号",
            "建议以现场手册复核",
            "以现场手册和具备资质人员复核",
            "系统已进入保守降级模式",
            "请在反馈中补充",
            "原文片段不足以直接给出",
            "请打开下方引用原文复核",
            "仅检索到",
            "打开下方引用原文复核"
    );

    private String compact(String text) {        if (text == null) {
            return "";
        }
        return text.replaceAll("\\s+", "").toLowerCase();
    }

    private double overlapRatio(String left, String right) {
        if (left.isEmpty() || right.isEmpty()) {
            return 0.0D;
        }
        int[] dp = new int[right.length() + 1];
        int best = 0;
        for (int i = 1; i <= left.length(); i++) {
            int[] next = new int[right.length() + 1];
            for (int j = 1; j <= right.length(); j++) {
                if (left.charAt(i - 1) == right.charAt(j - 1)) {
                    next[j] = dp[j - 1] + 1;
                    best = Math.max(best, next[j]);
                }
            }
            dp = next;
        }
        return (double) best / Math.max(left.length(), right.length());
    }

    private void reject(AiFeedback feedback, String rejectReason, String reviewRemark) {
        if (rejectReason == null || rejectReason.isBlank()) {
            throw BusinessException.badRequest("驳回原因不能为空");
        }
        feedback.setFeedbackStatus(AiFeedbackStatus.REJECTED);
        feedback.setReviewerId(UserContextHolder.get().userId());
        feedback.setReviewRemark(blankToNull(reviewRemark));
        feedback.setRejectReason(rejectReason.strip());
        feedback.setReviewedAt(LocalDateTime.now());
    }

    private AiFeedback getFeedback(Long id) {
        AiFeedback feedback = aiFeedbackMapper.selectById(id);
        if (feedback == null || Integer.valueOf(1).equals(feedback.getDeleted())) {
            throw BusinessException.badRequest("AI反馈不存在");
        }
        return feedback;
    }

    /**
     * 更新反馈状态（兼容旧审核入口）。
     *
     * @param feedbackId 反馈ID
     * @param body 请求体，可含 status（"已处理"/"已驳回"）、remark
     * @return 更新后的反馈实体
     */
    @Transactional
    public AiFeedback updateFeedback(Long feedbackId, Map<String, Object> body) {
        AiFeedback feedback = getFeedback(feedbackId);
        String statusStr = body == null ? null : String.valueOf(body.getOrDefault("status", ""));
        if (statusStr != null && !statusStr.isBlank()) {
            switch (statusStr) {
                case "已处理", "已通过", "已解决" -> {
                    feedback.setFeedbackStatus(AiFeedbackStatus.APPROVED);
                    feedback.setReviewedAt(LocalDateTime.now());
                }
                case "已驳回", "已拒绝" -> {
                    feedback.setFeedbackStatus(AiFeedbackStatus.REJECTED);
                    feedback.setReviewedAt(LocalDateTime.now());
                }
                default -> { /* keep current status */ }
            }
        }
        String remark = body == null ? null : String.valueOf(body.getOrDefault("remark", ""));
        if (remark != null && !remark.isBlank() && !"null".equals(remark)) {
            feedback.setReviewRemark(remark.strip());
        }
        aiFeedbackMapper.updateById(feedback);
        return feedback;
    }

    private String buildKnowledgeText(AiFeedback feedback) {
        return "问题：" + feedback.getQuestionText()
                + "\n修正答案：" + feedback.getCorrectedAnswer();
    }

    private String buildDocumentTitle(String questionText) {
        String normalized = questionText == null || questionText.isBlank() ? "AI修正知识" : questionText.strip();
        String prefix = normalized.length() <= 80 ? normalized : normalized.substring(0, 80);
        return "AI修正知识：" + prefix;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String toJsonArray(List<String> values) {
        List<String> normalized = normalizeList(values);
        try {
            return objectMapper.writeValueAsString(normalized);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("AI feedback JSON serialization failed", e);
        }
    }

    private List<String> normalizeList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream()
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(value -> !value.isBlank())
                .distinct()
                .toList();
    }
}
