package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.AiFeedbackSubmitRequest;
import com.it.g.aifix.dto.response.AiFeedbackResponse;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.AiFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 问答反馈接口。
 */
@RestController
@RequestMapping("/api/ai/feedback")
@Tag(name = "AI 反馈", description = "用户对 AI 回答进行纠错和反馈的接口")
@Validated
public class AiFeedbackController {

    private final AiFeedbackService aiFeedbackService;

    public AiFeedbackController(AiFeedbackService aiFeedbackService) {
        this.aiFeedbackService = aiFeedbackService;
    }

    /**
     * 提交 AI 反馈。
     *
     * @param request 反馈提交请求
     * @return 已落库的反馈详情
     */
    @PostMapping
    @RequireRoles({RoleCodes.USER, RoleCodes.REVIEWER, RoleCodes.ADMINISTRATOR})
    @Operation(
            summary = "提交 AI 反馈",
            description = "提交用户对 AI 回答的纠错建议，统一返回审核前的反馈详情。",
            security = @SecurityRequirement(name = "Authorization")
    )
    public ApiResponse<AiFeedbackResponse> submit(@Valid @RequestBody AiFeedbackSubmitRequest request) {
        return ApiResponse.success("AI反馈提交成功", AiFeedbackResponse.from(aiFeedbackService.submit(request)));
    }
}
