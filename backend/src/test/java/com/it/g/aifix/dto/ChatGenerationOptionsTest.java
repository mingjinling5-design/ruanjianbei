package com.it.g.aifix.dto;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ChatGenerationOptionsTest {

    @Test
    void safeTextEvidencesAndFinalReferencesUseMergedEvidencesFinalOrder() {
        RagEvidence preRerankText = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 1L, null, "t", "pre-rerank", null, 1, 0.9D, Map.of());
        RagEvidence mergedTextA = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 2L, null, "t", "merged-a", null, 8, 0.95D, Map.of());
        RagEvidence mergedImage = new RagEvidence(
                RagEvidenceType.IMAGE, 1L, null, 9L, "t", "merged-image", "http://i", 8, 0.8D, Map.of());
        RagEvidence mergedTextB = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 3L, null, "t", "merged-b", null, 3, 0.85D, Map.of());
        RagEvidence mergedTextC = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 4L, null, "t", "merged-c", null, 4, 0.7D, Map.of());

        HybridRetrievalResponse retrieval = new HybridRetrievalResponse(
                "q",
                List.of(preRerankText),
                List.of(mergedImage),
                List.of(mergedTextA, mergedImage, mergedTextB, mergedTextC)
        );
        ChatGenerationOptions options = new ChatGenerationOptions("p", List.of(mergedImage), retrieval);

        // 最终文本证据必须来自 mergedEvidences，不能使用重排前的 textEvidences。
        assertThat(options.safeTextEvidences())
                .extracting(RagEvidence::chunkId)
                .containsExactly(2L, 3L, 4L);
        // 最终引用：优先文本证据，最多 3 条。
        assertThat(options.finalReferences(3))
                .extracting(RagEvidence::chunkId)
                .containsExactly(2L, 3L, 4L);
        // 文本证据不足时才用图片补足，文本仍保持 mergedEvidences 最终顺序。
        assertThat(options.finalReferences(10))
                .hasSize(4)
                .extracting(evidence -> evidence.evidenceType() == RagEvidenceType.IMAGE
                        ? "image:" + evidence.imageId() : "text:" + evidence.chunkId())
                .containsExactly("text:2", "text:3", "text:4", "image:9");
    }

    @Test
    void finalReferencesFillWithImagesWhenTextEvidencesAreFew() {
        RagEvidence mergedImage = new RagEvidence(
                RagEvidenceType.IMAGE, 1L, null, 9L, "t", "merged-image", "http://i", 8, 0.8D, Map.of());
        RagEvidence mergedText = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 2L, null, "t", "merged-text", null, 8, 0.95D, Map.of());
        HybridRetrievalResponse retrieval = new HybridRetrievalResponse(
                "q", List.of(), List.of(mergedImage), List.of(mergedText, mergedImage));
        ChatGenerationOptions options = new ChatGenerationOptions("p", List.of(mergedImage), retrieval);

        assertThat(options.finalReferences(3))
                .extracting(evidence -> evidence.evidenceType() == RagEvidenceType.IMAGE
                        ? "image:" + evidence.imageId() : "text:" + evidence.chunkId())
                .containsExactly("text:2", "image:9");
    }

    @Test
    void finalReferencesExcludeSyntheticKnowledgeGraphEvidence() {
        RagEvidence graphEvidence = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 99L, null, "graph", "知识图谱关系：轴承 → 更换", null, null, 0.62D,
                Map.of("source", "knowledge_graph", "supplemental", true));
        RagEvidence actualEvidence = new RagEvidence(
                RagEvidenceType.TEXT, 1L, 2L, null, "manual", "原始维修手册证据", null, null, 0.92D, Map.of());
        HybridRetrievalResponse retrieval = new HybridRetrievalResponse(
                "q", List.of(), List.of(), List.of(graphEvidence, actualEvidence));
        ChatGenerationOptions options = new ChatGenerationOptions("p", List.of(), retrieval);

        assertThat(options.safeTextEvidences()).containsExactly(graphEvidence, actualEvidence);
        assertThat(options.finalReferences(3)).containsExactly(actualEvidence);
    }

    @Test
    void safeTextEvidencesReturnsEmptyWithoutRetrievalResponse() {
        ChatGenerationOptions options = ChatGenerationOptions.none();
        assertThat(options.safeTextEvidences()).isEmpty();
        assertThat(options.finalReferences(3)).isEmpty();
    }
}
