package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KnowledgeViewerServiceTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        setUser();
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void viewerReturnsSourceAndFrontendViewerUrls() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KnowledgeDocument document = document();
        KnowledgeDocumentChunk chunk = chunk(100L, 0, 8);
        chunk.setBboxJson("{\"x\":0.1,\"y\":0.2,\"w\":0.3,\"h\":0.4}");

        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectList(any())).thenReturn(List.of(chunk));

        KnowledgeViewerService service = service(documentMapper, chunkMapper, imageMapper);

        var response = service.viewer(10L);

        assertThat(response.sourceUrl()).isEqualTo("/api/knowledge/documents/10/file");
        assertThat(response.viewerUrl()).isEqualTo("/knowledge/viewer?documentId=10&page=8&chunkId=100&anchor=page-8%3Atext-20-80");
        assertThat(response.defaultPageNumber()).isEqualTo(8);
        assertThat(response.capabilities()).containsEntry("pdfPreview", true);
        assertThat(response.capabilities()).containsEntry("bboxHighlight", true);
    }

    @Test
    void documentFileResolvesStoredFileInsideUploadDirectory() throws Exception {
        Files.writeString(tempDir.resolve("manual.pdf"), "pdf-content", StandardCharsets.UTF_8);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocument document = document();
        when(documentMapper.selectById(10L)).thenReturn(document);

        KnowledgeViewerService service = service(
                documentMapper,
                mock(KnowledgeDocumentChunkMapper.class),
                mock(KnowledgeDocumentImageMapper.class)
        );

        var payload = service.documentFile(10L);

        assertThat(payload.fileName()).isEqualTo("manual.pdf");
        assertThat(payload.contentType()).isEqualTo("application/pdf");
        assertThat(payload.resource().exists()).isTrue();
    }

    @Test
    void chunkContextReturnsTargetNeighborsAndRelatedImages() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KnowledgeDocument document = document();
        KnowledgeDocumentChunk previous = chunk(99L, 0, 8);
        KnowledgeDocumentChunk target = chunk(100L, 1, 8);
        KnowledgeDocumentChunk next = chunk(101L, 2, 9);
        KnowledgeDocumentImage image = image(200L, 100L, 8);

        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectById(100L)).thenReturn(target);
        when(chunkMapper.selectList(any())).thenReturn(List.of(previous, target, next));
        when(imageMapper.selectList(any())).thenReturn(List.of(image));

        KnowledgeViewerService service = service(documentMapper, chunkMapper, imageMapper);

        var response = service.chunkContext(10L, 100L, 1, 1);

        assertThat(response.target().chunkId()).isEqualTo(100L);
        assertThat(response.target().sourceUrl()).isEqualTo("/api/knowledge/documents/10/file");
        assertThat(response.target().viewerUrl()).contains("/knowledge/viewer?documentId=10&page=8&chunkId=100");
        assertThat(response.contextChunks()).extracting(item -> item.chunkId()).containsExactly(99L, 100L, 101L);
        assertThat(response.relatedImages()).hasSize(1);
        assertThat(response.relatedImages().get(0).id()).isEqualTo(200L);
    }

    @Test
    void pageOcrReturnsTextBlocksHighlightsAndImages() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KnowledgeDocument document = document();
        KnowledgeDocumentChunk chunk = chunk(100L, 0, 8);
        chunk.setBboxJson("{\"coordinate\":\"normalized\",\"boxes\":[{\"x\":0.1,\"y\":0.2,\"w\":0.3,\"h\":0.4}]}");
        chunk.setOcrProvider("mock-ocr");
        chunk.setOcrConfidence(new BigDecimal("0.9800"));
        KnowledgeDocumentImage image = image(200L, 100L, 8);

        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectList(any())).thenReturn(List.of(chunk));
        when(imageMapper.selectList(any())).thenReturn(List.of(image));

        KnowledgeViewerService service = service(documentMapper, chunkMapper, imageMapper);

        var response = service.pageOcr(10L, 8);

        assertThat(response.sourceUrl()).isEqualTo("/api/knowledge/documents/10/file");
        assertThat(response.viewerUrl()).isEqualTo("/knowledge/viewer?documentId=10&page=8&anchor=page-8");
        assertThat(response.textBlocks()).hasSize(1);
        assertThat(response.highlights()).hasSize(1);
        assertThat(response.highlights().get(0).ocrProvider()).isEqualTo("mock-ocr");
        assertThat(response.images()).hasSize(1);
    }

    @Test
    void outlineUsesSectionTitleThenPageAnchor() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KnowledgeDocument document = document();
        KnowledgeDocumentChunk section = chunk(100L, 0, 8);
        section.setSectionTitle("1. 火花塞检查");
        KnowledgeDocumentChunk page = chunk(101L, 1, 9);

        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectList(any())).thenReturn(List.of(section, page));

        KnowledgeViewerService service = service(documentMapper, chunkMapper, imageMapper);

        var response = service.outline(10L);

        assertThat(response.items()).hasSize(2);
        assertThat(response.items().get(0).type()).isEqualTo("SECTION");
        assertThat(response.items().get(0).title()).isEqualTo("1. 火花塞检查");
        assertThat(response.items().get(1).type()).isEqualTo("PAGE");
        assertThat(response.items().get(1).viewerUrl()).contains("page=9");
    }

    @Test
    void pendingDocumentIsHiddenFromOrdinaryUser() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocument document = document();
        document.setReviewStatus(ReviewStatus.PENDING);
        when(documentMapper.selectById(10L)).thenReturn(document);

        KnowledgeViewerService service = service(
                documentMapper,
                mock(KnowledgeDocumentChunkMapper.class),
                mock(KnowledgeDocumentImageMapper.class)
        );

        assertThatThrownBy(() -> service.viewer(10L))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo(403));
    }

    @Test
    void adminCanOpenPendingDocument() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        KnowledgeDocument document = document();
        document.setReviewStatus(ReviewStatus.PENDING);
        when(documentMapper.selectById(10L)).thenReturn(document);
        when(chunkMapper.selectList(any())).thenReturn(List.of());
        when(imageMapper.selectList(any())).thenReturn(List.of());
        setAdmin();

        KnowledgeViewerService service = service(documentMapper, chunkMapper, imageMapper);

        var response = service.viewer(10L);

        assertThat(response.documentId()).isEqualTo(10L);
    }

    private KnowledgeViewerService service(
            KnowledgeDocumentMapper documentMapper,
            KnowledgeDocumentChunkMapper chunkMapper,
            KnowledgeDocumentImageMapper imageMapper
    ) {
        return new KnowledgeViewerService(
                documentMapper,
                chunkMapper,
                imageMapper,
                new StorageProperties(tempDir.toString(), "/files"),
                new RagSourceLocationFactory(new ObjectMapper()),
                new ObjectMapper()
        );
    }

    private KnowledgeDocument document() {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle("维修手册");
        document.setFileName("manual.pdf");
        document.setFileType("PDF");
        document.setFileUrl("/files/manual.pdf");
        document.setParseStatus("PARSED");
        document.setVectorStatus("INDEXED");
        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setDeleted(0);
        return document;
    }

    private KnowledgeDocumentChunk chunk(Long id, int chunkIndex, int pageNumber) {
        KnowledgeDocumentChunk chunk = new KnowledgeDocumentChunk();
        chunk.setId(id);
        chunk.setDocumentId(10L);
        chunk.setChunkIndex(chunkIndex);
        chunk.setChunkText("chunk " + id + " 火花塞间隙 0.8mm");
        chunk.setSourceType("PDF_NATIVE_TEXT");
        chunk.setPageNumber(pageNumber);
        chunk.setPageTextStartOffset(20L);
        chunk.setPageTextEndOffset(80L);
        chunk.setTextStartOffset(120L);
        chunk.setTextEndOffset(180L);
        chunk.setSourceUrl("/files/manual.pdf");
        chunk.setAnchor("page-" + pageNumber + ":text-20-80");
        return chunk;
    }

    private KnowledgeDocumentImage image(Long imageId, Long chunkId, int pageNumber) {
        KnowledgeDocumentImage image = new KnowledgeDocumentImage();
        image.setId(imageId);
        image.setDocumentId(10L);
        image.setChunkId(chunkId);
        image.setImageKey("doc-10-page-" + pageNumber + "-img-1");
        image.setImageUrl("/files/document-images/doc-10/page-" + pageNumber + "-img-1.png");
        image.setFileName("page-" + pageNumber + "-img-1.png");
        image.setPageNo(pageNumber);
        image.setImageIndex(1);
        image.setDescription("火花塞间隙示意图");
        image.setSearchableText("火花塞间隙 0.8mm");
        return image;
    }

    private void setUser() {
        UserContextHolder.set(new AuthPrincipal(7L, "viewer-user", List.of("USER")));
    }

    private void setAdmin() {
        UserContextHolder.set(new AuthPrincipal(1L, "admin", List.of("ADMINISTRATOR")));
    }
}
