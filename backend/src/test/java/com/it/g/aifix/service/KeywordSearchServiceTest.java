package com.it.g.aifix.service;

import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.dto.RagEvidenceType;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KeywordSearchServiceTest {

    @Test
    void searchTextChunksScoresTechnicalTokensAndChinesePhrases() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument document = document();
        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(100L);
        chunk.setDocumentId(10L);
        chunk.setChunkText("EX-M model: M14\u00d71.5 thread, M6 bolt tightening torque is 30N\u00b7m.");

        when(documentMapper.selectList(any())).thenReturn(List.of(document));
        when(chunkMapper.selectList(any())).thenReturn(List.of(chunk));

        KeywordSearchService service = new KeywordSearchService(documentMapper, chunkMapper, imageMapper);

        var results = service.searchTextChunks("M6 螺栓扭矩", null, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).evidenceType()).isEqualTo(RagEvidenceType.TEXT);
        assertThat(results.get(0).score()).isGreaterThan(0);
        assertThat(String.valueOf(results.get(0).metadata().get("matchedKeywords"))).contains("M6");
    }

    @Test
    void searchImageDescriptionsMatchesModelMarks() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument document = document();
        KnowledgeDocumentImage image = new KnowledgeDocumentImage();
        image.setId(200L);
        image.setDocumentId(10L);
        image.setImageUrl("/uploads/ex-m-mark.png");
        image.setPageNo(6);
        image.setChapterTitle("EX-M adjustment");
        image.setSectionTitle("Alignment mark");
        image.setDescription("Diagram showing EX-M alignment mark and M14\u00d71.5 connector.");
        image.setSearchableText("EX-M mark, M14\u00d71.5");
        image.setDeleted(0);

        when(documentMapper.selectList(any())).thenReturn(List.of(document));
        when(imageMapper.selectList(any())).thenReturn(List.of(image));

        KeywordSearchService service = new KeywordSearchService(documentMapper, chunkMapper, imageMapper);

        var results = service.searchImageDescriptions("EX-M", null, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).evidenceType()).isEqualTo(RagEvidenceType.IMAGE);
        assertThat(results.get(0).score()).isGreaterThan(0);
    }

    private KnowledgeDocument document() {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("EX-M maintenance manual");
        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setDeleted(0);
        return document;
    }
}
