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
     * 更新反馈状态（来自 MvpFacadeController.submitFeedback）。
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
