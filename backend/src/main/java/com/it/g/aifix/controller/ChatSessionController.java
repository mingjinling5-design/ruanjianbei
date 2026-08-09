package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.dto.ChatSessionCreateRequest;
import com.it.g.aifix.dto.ChatSessionDetailResponse;
import com.it.g.aifix.dto.ChatSessionRenameRequest;
import com.it.g.aifix.dto.ChatSessionSummaryResponse;
import com.it.g.aifix.service.ChatSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/chat/sessions")
@Tag(name = "Chat Sessions", description = "会话列表、恢复、重命名和删除")
public class ChatSessionController {

    private final ChatSessionService chatSessionService;

    public ChatSessionController(ChatSessionService chatSessionService) {
        this.chatSessionService = chatSessionService;
    }

    @GetMapping
    @Operation(summary = "列出当前用户会话")
    public ApiResponse<List<ChatSessionSummaryResponse>> list() {
        return ApiResponse.success(chatSessionService.listMine());
    }

    @PostMapping
    @Operation(summary = "新建会话")
    public ApiResponse<ChatSessionSummaryResponse> create(@RequestBody(required = false) ChatSessionCreateRequest request) {
        return ApiResponse.success(chatSessionService.create(request));
    }

    @GetMapping("/{conversationId}")
    @Operation(summary = "读取会话及消息")
    public ApiResponse<ChatSessionDetailResponse> get(@PathVariable String conversationId) {
        return ApiResponse.success(chatSessionService.get(conversationId));
    }

    @PatchMapping("/{conversationId}")
    @Operation(summary = "重命名会话")
    public ApiResponse<ChatSessionSummaryResponse> rename(
            @PathVariable String conversationId,
            @RequestBody ChatSessionRenameRequest request
    ) {
        return ApiResponse.success(chatSessionService.rename(conversationId, request));
    }

    @DeleteMapping("/{conversationId}")
    @Operation(summary = "删除会话")
    public ApiResponse<Void> delete(@PathVariable String conversationId) {
        chatSessionService.delete(conversationId);
        return ApiResponse.success();
    }
}
