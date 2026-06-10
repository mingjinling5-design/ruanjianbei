package com.it.g.aifix.service;

import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.dto.RagEvidence;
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
        chunk.setChunkIndex(2);
        chunk.setChunkText("EX-M model: M14\u00d71.5 thread, M6 bolt tightening torque is 30N\u00b7m.");
        chunk.setPageNumber(3);
        chunk.setTextStartOffset(40L);
        chunk.setTextEndOffset(105L);
        chunk.setPageTextStartOffset(10L);
        chunk.setPageTextEndOffset(75L);
        chunk.setSourceUrl("/files/ex-m.pdf");
        chunk.setAnchor("page-3:text-10-75");
        chunk.setSourceType("PDF_NATIVE_TEXT");
        chunk.setBboxJson("{\"x\":1,\"y\":2,\"w\":3,\"h\":4}");

        when(documentMapper.selectList(any())).thenReturn(List.of(document));
        when(chunkMapper.selectList(any())).thenReturn(List.of(chunk));

        KeywordSearchService service = new KeywordSearchService(documentMapper, chunkMapper, imageMapper);

        var results = service.searchTextChunks("M6 螺栓扭矩", (Long) null, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).evidenceType()).isEqualTo(RagEvidenceType.TEXT);
        assertThat(results.get(0).pageNo()).isEqualTo(3);
        assertThat(results.get(0).score()).isGreaterThan(0);
        assertThat(String.valueOf(results.get(0).metadata().get("matchedKeywords"))).contains("M6");
        assertThat(String.valueOf(results.get(0).metadata().get("locator"))).contains("page-3:text-10-75");
        assertThat(results.get(0).sourceLocation().sourceUrl()).isEqualTo("/api/knowledge/documents/10/file");
        assertThat(results.get(0).sourceLocation().viewerUrl()).isEqualTo("/knowledge/viewer?documentId=10&page=3&chunkId=100&anchor=page-3%3Atext-10-75");
        assertThat(results.get(0).sourceLocation().fileName()).isEqualTo("ex-m.pdf");
        assertThat(results.get(0).sourceLocation().fileType()).isEqualTo("PDF");
        assertThat(String.valueOf(results.get(0).sourceLocation().bbox())).contains("x=1");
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
        image.setFileName("ex-m-mark.png");
        image.setPageNo(6);
        image.setChapterTitle("EX-M adjustment");
        image.setSectionTitle("Alignment mark");
        image.setDescription("Diagram showing EX-M alignment mark and M14\u00d71.5 connector.");
        image.setSearchableText("EX-M mark, M14\u00d71.5");
        image.setDeleted(0);

        when(documentMapper.selectList(any())).thenReturn(List.of(document));
        when(imageMapper.selectList(any())).thenReturn(List.of(image));

        KeywordSearchService service = new KeywordSearchService(documentMapper, chunkMapper, imageMapper);

        var results = service.searchImageDescriptions("EX-M", (Long) null, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).evidenceType()).isEqualTo(RagEvidenceType.IMAGE);
        assertThat(results.get(0).score()).isGreaterThan(0);
        assertThat(results.get(0).sourceLocation().sourceType()).isEqualTo("IMAGE_DESCRIPTION");
        assertThat(results.get(0).sourceLocation().sourceUrl()).isEqualTo("/uploads/ex-m-mark.png");
        assertThat(results.get(0).sourceLocation().viewerUrl()).isEqualTo("/knowledge/viewer?documentId=10&page=6&imageId=200");
    }

    @Test
    void searchExactTextChunksMatchesSectionTitlesAndNumericUnits() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument document = document();
        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(101L);
        chunk.setDocumentId(10L);
        chunk.setChunkIndex(3);
        chunk.setSectionTitle("Spark plug specification");
        chunk.setChunkText("The service gap is 0.8mm before installation.");
        chunk.setSourceType("PDF_NATIVE_TEXT");
        chunk.setPageNumber(9);
        chunk.setSourceUrl("/files/ex-m.pdf");
        chunk.setAnchor("page-9:text-0-46");

        when(documentMapper.selectList(any())).thenReturn(List.of(document));
        when(chunkMapper.selectList(any())).thenReturn(List.of(chunk));

        KeywordSearchService service = new KeywordSearchService(documentMapper, chunkMapper, imageMapper);

        var results = service.searchExactTextChunks("Spark plug 0.8mm", (Long) null, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).score()).isGreaterThanOrEqualTo(0.5D);
        assertThat(results.get(0).metadata()).containsEntry("source", "exact_text");
        assertThat(results.get(0).metadata()).containsEntry("exactMatch", true);
        assertThat(results.get(0).sourceLocation().viewerUrl()).isEqualTo("/knowledge/viewer?documentId=10&page=9&chunkId=101&anchor=page-9%3Atext-0-46");
    }

    @Test
    void searchExactTextChunksPrefersDocumentTitleMatch() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);

        KnowledgeDocument titleMatchedDocument = document();
        titleMatchedDocument.setId(10L);
        titleMatchedDocument.setTitle("VF-800 inverter safety review");
        KnowledgeDocument bodyMatchedDocument = document();
        bodyMatchedDocument.setId(20L);
        bodyMatchedDocument.setTitle("General inverter notes");

        KnowledgeDocumentChunk bodyMatchedChunk = new KnowledgeDocumentChunk();
        bodyMatchedChunk.setId(201L);
        bodyMatchedChunk.setDocumentId(20L);
        bodyMatchedChunk.setChunkText("VF-800 inverter safety review is mentioned only as a cross reference.");
        bodyMatchedChunk.setSourceType("PDF_NATIVE_TEXT");

        KnowledgeDocumentChunk titleMatchedChunk = new KnowledgeDocumentChunk();
        titleMatchedChunk.setId(101L);
        titleMatchedChunk.setDocumentId(10L);
        titleMatchedChunk.setChunkText("Stop the machine, isolate power, wait for cooling, then inspect the fan bearing.");
        titleMatchedChunk.setSourceType("PDF_NATIVE_TEXT");

        when(documentMapper.selectList(any())).thenReturn(List.of(titleMatchedDocument, bodyMatchedDocument));
        when(chunkMapper.selectList(any())).thenReturn(List.of(bodyMatchedChunk), List.of(titleMatchedChunk));

        KeywordSearchService service = new KeywordSearchService(documentMapper, chunkMapper, imageMapper);

        var results = service.searchExactTextChunks("VF-800 inverter safety review", (Long) null, 5);

        assertThat(results).extracting(RagEvidence::documentId).containsExactly(10L, 20L);
        assertThat(results.get(0).metadata()).containsEntry("exactMatch", true);
        assertThat((Double) results.get(0).metadata().get("rawExactScore"))
                .isGreaterThan((Double) results.get(1).metadata().get("rawExactScore"));
    }

    private KnowledgeDocument document() {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("EX-M maintenance manual");
        document.setFileName("ex-m.pdf");
        document.setFileType("PDF");
        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setDeleted(0);
        return document;
    }
}
