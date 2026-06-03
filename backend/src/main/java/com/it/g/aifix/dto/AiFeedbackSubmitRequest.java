package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * AI 反馈提交请求。
 *
 * @param conversationId 可选的会话 ID
 * @param messageId 可选的消息 ID
 * @param deviceId 可选的设备 ID
 * @param questionText 用户提问原文
 * @param originalAnswer AI 原始回答
 * @param correctedAnswer 用户修正后的标准答案
 * @param feedbackType 反馈分类
 * @param severity 严重级别
 * @param tags 反馈标签
 * @param expectedSources 期望引用来源
 */
@Schema(name = "AiFeedbackSubmitRequest", description = "AI 反馈提交请求")
public record AiFeedbackSubmitRequest(
        @Schema(description = "会话ID，可为空", example = "conv-20260521-001")
        @Size(max = 64, message = "conversationId 长度不能超过64个字符")
        String conversationId,
        @Schema(description = "消息ID，可为空", example = "msg-20260521-001")
        @Size(max = 64, message = "messageId 长度不能超过64个字符")
        String messageId,
        @Schema(description = "设备ID，可为空", example = "1")
        @Positive(message = "deviceId 必须为正整数")
        Long deviceId,
        @Schema(description = "用户问题原文", example = "变频器过流报警如何处理？")
        @NotBlank(message = "questionText 不能为空")
        @Size(max = 1000, message = "questionText 长度不能超过1000个字符")
        String questionText,
        @Schema(description = "AI 原始回答", example = "原AI回答")
        @Size(max = 5000, message = "originalAnswer 长度不能超过5000个字符")
        String originalAnswer,
        @Schema(description = "人工修正后的标准答案", example = "应先检查负载、输出侧短路和加减速时间参数，再按规程复位。")
        @NotBlank(message = "correctedAnswer 不能为空")
        @Size(max = 5000, message = "correctedAnswer 长度不能超过5000个字符")
        String correctedAnswer,
        @Schema(description = "反馈分类，不传默认 OTHER。可选：FACT_ERROR、SOURCE_ERROR、STEP_MISSING、SAFETY_RISK、FORMAT_ISSUE、RETRIEVAL_MISS、OTHER", example = "SOURCE_ERROR")
        @Size(max = 30, message = "feedbackType 长度不能超过30个字符")
        String feedbackType,
        @Schema(description = "严重级别，不传默认 MEDIUM。可选：LOW、MEDIUM、HIGH、CRITICAL", example = "HIGH")
        @Size(max = 20, message = "severity 长度不能超过20个字符")
        String severity,
        @Schema(description = "反馈标签，用于后续评测筛选", example = "[\"变频器\",\"引用缺失\"]")
        @Size(max = 20, message = "tags 最多支持20个")
        List<@Size(max = 64, message = "tags 单项长度不能超过64个字符") String> tags,
        @Schema(description = "用户期望引用的文档、章节、URL或来源说明", example = "[\"DX-2025维修手册 第3章\"]")
        @Size(max = 20, message = "expectedSources 最多支持20个")
        List<@Size(max = 500, message = "expectedSources 单项长度不能超过500个字符") String> expectedSources
) {
}
