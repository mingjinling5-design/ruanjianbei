package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * AI 反馈提交请求。
 *
 * @param conversationId 可选的会话 ID
 * @param messageId 可选的消息 ID
 * @param deviceId 可选的设备 ID
 * @param questionText 用户提问原文
 * @param originalAnswer AI 原始回答
 * @param correctedAnswer 用户修正后的标准答案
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
        String correctedAnswer
) {
}
