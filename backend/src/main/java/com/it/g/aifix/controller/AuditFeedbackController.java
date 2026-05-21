package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.AuditFeedbackRequest;
import com.it.g.aifix.dto.response.AiFeedbackResponse;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.AiFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI 反馈审核接口。
 */
@RestController
@RequestMapping("/api/audit")
@RequireRoles({RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
@Tag(name = "审核反馈", description = "AI 反馈审核与处理接口")
@Validated
public class AuditFeedbackController {

    private final AiFeedbackService aiFeedbackService;

    public AuditFeedbackController(AiFeedbackService aiFeedbackService) {
        this.aiFeedbackService = aiFeedbackService;
    }

    /**
     * 查询待审核反馈列表。
     *
     * @return 待审核反馈列表
     */
    @GetMapping("/feedbacks")
    @Operation(
            summary = "查询待审核反馈",
            description = "查询当前所有待审核的 AI 反馈记录，供审核台列表联调使用。",
            security = @SecurityRequirement(name = "Authorization")
    )
    public ApiResponse<List<AiFeedbackResponse>> listPending() {
        return ApiResponse.success(
                "查询待审核反馈成功",
                aiFeedbackService.listPending().stream().map(AiFeedbackResponse::from).toList()
        );
    }

    /**
     * 审核指定反馈。
     *
     * @param id 反馈ID
     * @param request 审核请求
     * @return 审核后的反馈详情
     */
    @PostMapping("/feedback/{id}")
    @Operation(
            summary = "审核 AI 反馈",
            description = "对指定 AI 反馈执行通过或驳回处理，审核通过后会关联知识文档入库链路。",
            security = @SecurityRequirement(name = "Authorization")
    )
    public ApiResponse<AiFeedbackResponse> audit(
            @Parameter(description = "反馈ID", example = "101")
            @PathVariable @Positive(message = "id 必须为正整数") Long id,
            @Valid @RequestBody AuditFeedbackRequest request
    ) {
        return ApiResponse.success("AI反馈审核处理成功", AiFeedbackResponse.from(aiFeedbackService.audit(id, request)));
    }
}
