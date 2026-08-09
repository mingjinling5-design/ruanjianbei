package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.LegacyChatRequest;
import com.it.g.aifix.dto.RagChatResult;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.service.RagOrchestratorService;
import com.it.g.aifix.service.AiTrustService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "Chat Compatibility", description = "Synchronous chat endpoint for legacy pages and smoke scripts")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final RagOrchestratorService ragOrchestratorService;
    private final AiTrustService aiTrustService;

    @Autowired
    public ChatController(RagOrchestratorService ragOrchestratorService, AiTrustService aiTrustService) {
        this.ragOrchestratorService = ragOrchestratorService;
        this.aiTrustService = aiTrustService;
    }

    ChatController(RagOrchestratorService ragOrchestratorService) {
        this(ragOrchestratorService, new AiTrustService());
    }

    @PostMapping("/chat")
    @Operation(summary = "Synchronous RAG chat", description = "Compatibility JSON endpoint that returns answer and knowledge evidences.")
    public ApiResponse<Map<String, Object>> chat(@RequestBody LegacyChatRequest request) {
        if (request == null || request.normalizedPrompt().isBlank()) {
            throw BusinessException.badRequest("question must not be blank");
        }
        String prompt = request.normalizedPrompt();
        try {
            RagChatResult result = ragOrchestratorService.chat(
                    request.getConversationId(),
                    prompt,
                    request.getDeviceId(),
                    request.getUseKnowledge(),
                    request.getTopK(),
                    request.getImageTopK(),
                    request.allImageUrls()
            );
            return ApiResponse.success(toResponse(prompt, result, false));
        } catch (Exception exception) {
            if (exception instanceof BusinessException businessException
                    && businessException.getCode() != null
                    && businessException.getCode() < 500) {
                throw businessException;
            }
            RagChatResult fallback = ragOrchestratorService.retrieveOnly(
                    prompt,
                    request.getDeviceId(),
                    request.getUseKnowledge(),
                    request.getTopK(),
                    request.getImageTopK()
            );
            boolean hasEvidence = fallback.retrieval() != null && fallback.retrieval().hasEvidence();
            log.warn(
                    "Synchronous chat model path degraded; returning {}: {}",
                    hasEvidence ? "retrieval evidence only" : "explicit no-evidence safety response",
                    safeError(exception)
            );
            return ApiResponse.success(toResponse(prompt, fallback, true));
        }
    }

    private Map<String, Object> toResponse(String prompt, RagChatResult result, boolean degraded) {
        HybridRetrievalResponse retrieval = result.retrieval();
        List<RagEvidence> textEvidences = retrieval == null || retrieval.textEvidences() == null
                ? List.of()
                : retrieval.textEvidences();
        List<RagEvidence> imageEvidences = retrieval == null || retrieval.imageEvidences() == null
                ? List.of()
                : retrieval.imageEvidences();
        List<RagEvidence> mergedEvidences = retrieval == null || retrieval.mergedEvidences() == null
                ? List.of()
                : retrieval.mergedEvidences();
        List<RagEvidence> images = result.images() == null ? imageEvidences : result.images();
        List<RagEvidence> finalTextReferences = textEvidences.stream()
                .filter(evidence -> !isSupplementalGraphEvidence(evidence))
                .toList();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("answer", degraded ? buildDegradedAnswer(prompt, finalTextReferences) : result.answer());
        body.put("reply", body.get("answer"));
        body.put("references", finalTextReferences);
        body.put("textEvidences", textEvidences);
        body.put("images", images);
        body.put("imageEvidences", imageEvidences);
        body.put("mergedEvidences", mergedEvidences);
        body.put("retrieval", retrieval);
        body.put("degraded", degraded);
        body.put("trust", aiTrustService.evaluate(prompt, String.valueOf(body.get("answer")), mergedEvidences, degraded));
        return body;
    }

    private boolean isSupplementalGraphEvidence(RagEvidence evidence) {
        return evidence != null
                && evidence.metadata() != null
                && "knowledge_graph".equalsIgnoreCase(String.valueOf(evidence.metadata().get("source")));
    }

    private String safeError(Exception exception) {
        String message = exception == null ? "" : exception.getMessage();
        if (message == null || message.isBlank()) {
            return exception == null ? "unknown error" : exception.getClass().getSimpleName();
        }
        return message.replaceAll(
                "(?i)(api[-_ ]?key|access[-_ ]?token|authorization|bearer|password|secret)\\s*[:=]\\s*[^\\s,;]+",
                "$1=***"
        );
    }

    private String buildDegradedAnswer(String prompt, List<RagEvidence> evidences) {
        if (evidences.isEmpty()) {
            return "当前外部模型服务暂时不可用，且知识库未检索到可核验依据。"
                    + "系统已进入保守降级模式，未生成维修结论。"
                    + "请补充设备型号、故障现象、铭牌或现场图片；涉及危险操作时，先完成停机、断电和安全许可，再以现场手册及具备资质人员复核为准。";
        }
        StringBuilder answer = new StringBuilder();
        answer.append("当前外部模型服务暂时不可用，系统已保守降级为知识库证据模式。");
        answer.append("请优先依据下方引用原文复核，现场操作前先停机、断电并防误启动。");
        if (!evidences.isEmpty()) {
            RagEvidence first = evidences.get(0);
            answer.append("检索到的首要资料为：");
            if (first.title() != null && !first.title().isBlank()) {
                answer.append(first.title());
            } else {
                answer.append("知识库文档");
            }
            if (first.pageNo() != null) {
                answer.append("第").append(first.pageNo()).append("页");
            }
            answer.append("。");
        }
        if (prompt != null && !prompt.isBlank()) {
            answer.append("本次问题已保留为：").append(prompt);
        }
        return answer.toString();
    }
}
