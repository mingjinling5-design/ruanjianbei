package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.AiFeedbackStatus;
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

/**
 * AI 反馈业务服务。
 */
@Service
public class AiFeedbackService {

    private final AiFeedbackMapper aiFeedbackMapper;
    private final KnowledgeDocumentService knowledgeDocumentService;

    public AiFeedbackService(AiFeedbackMapper aiFeedbackMapper, KnowledgeDocumentService knowledgeDocumentService) {
        this.aiFeedbackMapper = aiFeedbackMapper;
        this.knowledgeDocumentService = knowledgeDocumentService;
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
}
