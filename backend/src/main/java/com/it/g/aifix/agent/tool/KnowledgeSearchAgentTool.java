package com.it.g.aifix.agent.tool;

import com.it.g.aifix.common.ApiErrorCode;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.dto.RagSourceLocation;
import com.it.g.aifix.service.HybridRetrievalService;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class KnowledgeSearchAgentTool implements AgentTool {

    public static final String TOOL_NAME = "knowledge_search";

    private final HybridRetrievalService hybridRetrievalService;

    public KnowledgeSearchAgentTool(HybridRetrievalService hybridRetrievalService) {
        this.hybridRetrievalService = hybridRetrievalService;
    }

    @Override
    public String name() {
        return TOOL_NAME;
    }

    @Override
    public String description() {
        return "检索维修知识库中的文本片段和图片描述证据";
    }

    @Override
    public boolean requiresConfirmation() {
        return false;
    }

    @Override
    public AgentToolResult execute(AgentToolContext context, Map<String, Object> input) {
        try {
            String query = AgentToolInputs.requiredString(input, "query", "query 不能为空");
            Long deviceId = AgentToolInputs.longValue(input, "deviceId");
            Integer textTopK = AgentToolInputs.intValue(input, "textTopK", 5, 1, 20);
            Integer imageTopK = AgentToolInputs.intValue(input, "imageTopK", 3, 1, 20);
            // 约束查询只应用于用户实际提问（纯故障描述），避免工单编号/设备前缀等
            // 运行时字段进入技术约束词，导致知识库证据被误过滤为空。
            String constraintQuery = AgentToolInputs.string(input, "constraintQuery");
            HybridRetrievalResponse response = constraintQuery == null || constraintQuery.isBlank()
                    ? hybridRetrievalService.retrieve(query, deviceId, textTopK, imageTopK)
                    : hybridRetrievalService.retrieve(query, constraintQuery, deviceId, textTopK, imageTopK);
            return AgentToolResult.success(name(), new KnowledgeSearchToolOutput(
                    response.queryText(),
                    safeSize(response.textEvidences()),
                    safeSize(response.imageEvidences()),
                    toEvidenceOutputs(response.mergedEvidences()),
                    response.hasEvidence()
            ));
        } catch (BusinessException exception) {
            return AgentToolResult.failure(name(), exception.getCode(), exception.getMessage());
        } catch (Exception exception) {
            return AgentToolResult.failure(name(), ApiErrorCode.INTERNAL_SERVER_ERROR, "知识检索工具执行失败");
        }
    }

    private List<KnowledgeEvidenceOutput> toEvidenceOutputs(List<RagEvidence> evidences) {
        if (evidences == null) {
            return List.of();
        }
        return evidences.stream()
                .map(this::toEvidenceOutput)
                .toList();
    }

    private KnowledgeEvidenceOutput toEvidenceOutput(RagEvidence evidence) {
        return new KnowledgeEvidenceOutput(
                evidence.evidenceType(),
                evidence.documentId(),
                evidence.chunkId(),
                evidence.imageId(),
                evidence.title(),
                snippet(evidence.content()),
                evidence.imageUrl(),
                evidence.pageNo(),
                evidence.score(),
                evidence.sourceLocation(),
                evidence.metadata()
        );
    }

    private int safeSize(List<?> values) {
        return values == null ? 0 : values.size();
    }

    private String snippet(String content) {
        if (content == null) {
            return null;
        }
        String text = content.strip();
        return text.length() <= 800 ? text : text.substring(0, 800);
    }

    public record KnowledgeSearchToolOutput(
            String queryText,
            int textEvidenceCount,
            int imageEvidenceCount,
            List<KnowledgeEvidenceOutput> evidences,
            boolean hasEvidence
    ) {
    }

    public record KnowledgeEvidenceOutput(
            RagEvidenceType evidenceType,
            Long documentId,
            Long chunkId,
            Long imageId,
            String title,
            String content,
            String imageUrl,
            Integer pageNo,
            Double score,
            RagSourceLocation sourceLocation,
            Map<String, Object> metadata
    ) {
        public KnowledgeEvidenceOutput {
            metadata = metadata == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
        }
    }
}
