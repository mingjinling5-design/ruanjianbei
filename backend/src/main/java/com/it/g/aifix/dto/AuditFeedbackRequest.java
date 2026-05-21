package com.it.g.aifix.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * AI 反馈审核请求。
 *
 * @param approved 是否审核通过
 * @param rejectReason 驳回原因
 * @param reviewRemark 审核备注
 */
@Schema(name = "AuditFeedbackRequest", description = "AI 反馈审核请求")
public record AuditFeedbackRequest(
        @Schema(description = "是否审核通过", example = "true")
        @NotNull(message = "approved 不能为空")
        Boolean approved,
        @Schema(description = "驳回原因，审核不通过时必填", example = "修正内容缺少检修依据")
        @Size(max = 500, message = "rejectReason 长度不能超过500个字符")
        String rejectReason,
        @Schema(description = "审核备注", example = "修正内容可入库")
        @Size(max = 500, message = "reviewRemark 长度不能超过500个字符")
        String reviewRemark
) {

    @AssertTrue(message = "审核驳回时必须填写 rejectReason")
    public boolean isRejectReasonValid() {
        return approved == null || Boolean.TRUE.equals(approved)
                || (rejectReason != null && !rejectReason.isBlank());
    }
}
