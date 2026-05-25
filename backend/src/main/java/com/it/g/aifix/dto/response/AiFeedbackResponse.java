package com.it.g.aifix.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.it.g.aifix.domain.AiFeedbackStatus;
import com.it.g.aifix.entity.AiFeedback;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 反馈统一出参。
 *
 * @param id 反馈ID
 * @param conversationId 会话ID
 * @param messageId 消息ID
 * @param submitterId 提交人ID
 * @param deviceId 设备ID
 * @param questionText 用户问题原文
 * @param originalAnswer AI 原始回答
 * @param correctedAnswer 人工修正答案
 * @param feedbackType 反馈分类
 * @param severity 严重级别
 * @param tags 反馈标签
 * @param expectedSources 期望引用来源
 * @param feedbackStatus 反馈状态码
 * @param feedbackStatusLabel 反馈状态中文
 * @param reviewerId 审核人ID
 * @param reviewRemark 审核备注
 * @param rejectReason 驳回原因
 * @param indexedDocumentId 审核通过后关联的知识文档ID
 * @param reviewedAt 审核时间
 * @param createdAt 提交时间
 * @param updatedAt 更新时间
 */
@Schema(name = "AiFeedbackResponse", description = "AI 反馈统一返回结构")
public record AiFeedbackResponse(
        @Schema(description = "反馈ID", example = "101")
        Long id,
        @Schema(description = "会话ID", example = "conv-20260521-001")
        String conversationId,
        @Schema(description = "消息ID", example = "msg-20260521-001")
        String messageId,
        @Schema(description = "提交人用户ID", example = "12")
        Long submitterId,
        @Schema(description = "设备ID", example = "1")
        Long deviceId,
        @Schema(description = "用户问题原文", example = "变频器过流报警如何处理？")
        String questionText,
        @Schema(description = "AI 原始回答", example = "原AI回答")
        String originalAnswer,
        @Schema(description = "人工修正后的标准答案", example = "应先检查负载、输出侧短路和加减速时间参数，再按规程复位。")
        String correctedAnswer,
        @Schema(description = "反馈分类：FACT_ERROR、SOURCE_ERROR、STEP_MISSING、SAFETY_RISK、FORMAT_ISSUE、RETRIEVAL_MISS、OTHER", example = "SOURCE_ERROR")
        String feedbackType,
        @Schema(description = "严重级别：LOW、MEDIUM、HIGH、CRITICAL", example = "HIGH")
        String severity,
        @Schema(description = "反馈标签", example = "[\"变频器\",\"引用缺失\"]")
        List<String> tags,
        @Schema(description = "用户期望引用的文档、章节、URL或来源说明", example = "[\"DX-2025维修手册 第3章\"]")
        List<String> expectedSources,
        @Schema(description = "反馈状态码：0待审核，1已通过，2已驳回", example = "0")
        Integer feedbackStatus,
        @Schema(description = "反馈状态中文", example = "待审核")
        String feedbackStatusLabel,
        @Schema(description = "审核人用户ID", example = "3")
        Long reviewerId,
        @Schema(description = "审核备注", example = "修正内容可入库")
        String reviewRemark,
        @Schema(description = "驳回原因", example = "修正内容缺少检修依据")
        String rejectReason,
        @Schema(description = "审核通过后关联的知识文档ID", example = "501")
        Long indexedDocumentId,
        @Schema(description = "审核时间", example = "2026-05-21 14:30:00")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime reviewedAt,
        @Schema(description = "提交时间", example = "2026-05-21 14:20:00")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime createdAt,
        @Schema(description = "更新时间", example = "2026-05-21 14:30:00")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime updatedAt
) {
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    public static AiFeedbackResponse from(AiFeedback feedback) {
        return new AiFeedbackResponse(
                feedback.getId(),
                feedback.getConversationId(),
                feedback.getMessageId(),
                feedback.getSubmitterId(),
                feedback.getDeviceId(),
                feedback.getQuestionText(),
                feedback.getOriginalAnswer(),
                feedback.getCorrectedAnswer(),
                feedback.getFeedbackType(),
                feedback.getSeverity(),
                parseStringArray(feedback.getTagsJson()),
                parseStringArray(feedback.getExpectedSourcesJson()),
                feedback.getFeedbackStatus(),
                AiFeedbackStatus.labelOf(feedback.getFeedbackStatus()),
                feedback.getReviewerId(),
                feedback.getReviewRemark(),
                feedback.getRejectReason(),
                feedback.getIndexedDocumentId(),
                feedback.getReviewedAt(),
                feedback.getCreatedAt(),
                feedback.getUpdatedAt()
        );
    }

    private static List<String> parseStringArray(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            JsonNode node = JSON_MAPPER.readTree(json);
            if (!node.isArray()) {
                return List.of();
            }
            List<String> values = new ArrayList<>();
            for (JsonNode item : node) {
                String value = item.asText(null);
                if (value != null && !value.isBlank()) {
                    values.add(value);
                }
            }
            return List.copyOf(values);
        } catch (Exception e) {
            return List.of();
        }
    }
}
