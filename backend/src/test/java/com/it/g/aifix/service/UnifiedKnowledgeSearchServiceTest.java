package com.it.g.aifix.service;

import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.RagEvidence;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.dto.RagSourceLocation;
import com.it.g.aifix.dto.UnifiedKnowledgeSearchRequest;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class UnifiedKnowledgeSearchServiceTest {

    @Test
    void searchMapsHybridEvidenceToFrontendResultContract() {
        DeviceMapper deviceMapper = mock(DeviceMapper.class);

        RagEvidence evidence = new RagEvidence(
                RagEvidenceType.TEXT,
                1L,
                345L,
                null,
                "Engine manual",
                "The spark plug gap must be adjusted to 0.8mm before installation.",
                null,
                23,
                0.91D,
                new RagSourceLocation(
                        1L,
                        345L,
                        7,
                        null,
                        "manual.pdf",
                        "PDF",
                        "PDF_NATIVE_TEXT",
                        23,
                        "Spark plug",
                        100L,
                        160L,
                        Map.of("x", 10, "y", 20, "w", 120, "h", 30),
                        "/files/manual.pdf",
                        "/files/manual.pdf#page-23:text-0-60"
                ),
                Map.of("retrievalScore", 0.82D, "rerankScore", 0.97D)
        );
        CapturingHybridRetrievalService hybridRetrievalService = new CapturingHybridRetrievalService(
                new HybridRetrievalResponse("spark plug gap 0.8mm", List.of(evidence), List.of(), List.of(evidence))
        );
        UnifiedKnowledgeSearchService service = new UnifiedKnowledgeSearchService(hybridRetrievalService, deviceMapper);

        UnifiedKnowledgeSearchRequest request = new UnifiedKnowledgeSearchRequest(
                "spark plug gap 0.8mm",
                "hybrid",
                List.of("vector", "keyword", "exact"),
                null,
                List.of(1L),
                null,
                List.of("pdf"),
                null,
                null,
                null,
                10,
                null,
                true
        );

        var response = service.search(request);

        assertThat(response.mode()).isEqualTo("hybrid");
        assertThat(response.searchTypes()).containsExactly("vector", "keyword", "exact");
        assertThat(response.results()).hasSize(1);
        var result = response.results().get(0);
        assertThat(result.documentId()).isEqualTo(1L);
        assertThat(result.chunkId()).isEqualTo(345L);
        assertThat(result.chunkIndex()).isEqualTo(7);
        assertThat(result.pageNumber()).isEqualTo(23);
        assertThat(result.sourceType()).isEqualTo("PDF_NATIVE_TEXT");
        assertThat(result.sourceUrl()).isEqualTo("/files/manual.pdf");
        assertThat(result.viewerUrl()).isEqualTo("/knowledge/viewer?documentId=1&page=23&chunkId=345&sourceType=PDF_NATIVE_TEXT");
        assertThat(result.retrievalScore()).isEqualTo(0.82D);
        assertThat(result.rerankScore()).isEqualTo(0.97D);
        assertThat(result.highlights()).anyMatch(highlight -> "0.8mm".equals(highlight.keyword()));

        assertThat(hybridRetrievalService.queryText).isEqualTo("spark plug gap 0.8mm");
        assertThat(hybridRetrievalService.filter.effectiveDocumentIds()).containsExactly(1L);
        assertThat(hybridRetrievalService.filter.effectiveFileTypes()).containsExactly("PDF");
        assertThat(hybridRetrievalService.textTopK).isEqualTo(10);
        assertThat(hybridRetrievalService.imageTopK).isEqualTo(10);
        assertThat(hybridRetrievalService.options.vector()).isTrue();
        assertThat(hybridRetrievalService.options.keyword()).isTrue();
        assertThat(hybridRetrievalService.options.exact()).isTrue();
    }

    @Test
    void exactModeOnlyEnablesExactRecall() {
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        CapturingHybridRetrievalService hybridRetrievalService = new CapturingHybridRetrievalService(
                new HybridRetrievalResponse("M6 30N.m", List.of(), List.of(), List.of())
        );
        UnifiedKnowledgeSearchService service = new UnifiedKnowledgeSearchService(hybridRetrievalService, deviceMapper);

        service.search(new UnifiedKnowledgeSearchRequest(
                "M6 30N.m",
                "exact",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                5,
                null,
                false
        ));

        assertThat(hybridRetrievalService.options.vector()).isFalse();
        assertThat(hybridRetrievalService.options.keyword()).isFalse();
        assertThat(hybridRetrievalService.options.exact()).isTrue();
    }

    @Test
    void deviceModelIsResolvedToDeviceIdFilter() {
        DeviceMapper deviceMapper = mock(DeviceMapper.class);
        Device device = new Device();
        device.setId(42L);
        device.setDeviceModel("DX-2025");
        when(deviceMapper.selectList(any())).thenReturn(List.of(device));
        CapturingHybridRetrievalService hybridRetrievalService = new CapturingHybridRetrievalService(
                new HybridRetrievalResponse("轴承温升", List.of(), List.of(), List.of())
        );
        UnifiedKnowledgeSearchService service = new UnifiedKnowledgeSearchService(hybridRetrievalService, deviceMapper);

        service.search(new UnifiedKnowledgeSearchRequest(
                "轴承温升", "hybrid", null, "DX-2025",
                null, null, null, null, null, null, 10, null, false
        ));

        assertThat(hybridRetrievalService.filter.deviceId()).isEqualTo(42L);
    }

    private static class CapturingHybridRetrievalService extends HybridRetrievalService {

        private final HybridRetrievalResponse response;
        private String queryText;
        private VectorSearchFilter filter;
        private Integer textTopK;
        private Integer imageTopK;
        private RetrievalSearchOptions options;

        CapturingHybridRetrievalService(HybridRetrievalResponse response) {
            super(null, null, null, null, null, null, null, null, null, null);
            this.response = response;
        }

        @Override
        public HybridRetrievalResponse retrieve(
                String queryText,
                VectorSearchFilter filter,
                Integer textTopK,
                Integer imageTopK,
                RetrievalSearchOptions options
        ) {
            this.queryText = queryText;
            this.filter = filter;
            this.textTopK = textTopK;
            this.imageTopK = imageTopK;
            this.options = options;
            return response;
        }
    }
}
