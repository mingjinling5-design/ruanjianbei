package com.it.g.aifix.service;

import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.VectorStatus;
import com.it.g.aifix.entity.AuditRecord;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.mapper.AuditRecordMapper;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import com.it.g.aifix.service.document.TxtDocumentTextExtractor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeDocumentServiceTest {

    @TempDir
    Path uploadDir;

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void frontendUploadFromRegularUserRemainsPendingForReview() {
        Fixture fixture = new Fixture(uploadDir);
        fixture.assignInsertedId(88L);
        UserContextHolder.set(new AuthPrincipal(7L, "frontend-user", List.of(RoleCodes.USER)));

        KnowledgeDocument document = fixture.service.upload(
                "spark plug manual",
                "FRONTEND_UPLOAD",
                3L,
                file()
        );

        assertThat(document.getReviewStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(document.getApprovedAt()).isNull();
        assertThat(document.getUploaderId()).isEqualTo(7L);
        assertThat(document.getDeviceId()).isEqualTo(3L);
        assertThat(document.getVectorCollection()).isEqualTo("test_chunks");
        verify(fixture.documentIndexTaskService, never()).createDocumentParseTask(any());

        ArgumentCaptor<KnowledgeDocument> documentCaptor = ArgumentCaptor.forClass(KnowledgeDocument.class);
        verify(fixture.documentMapper).insert(documentCaptor.capture());
        assertThat(documentCaptor.getValue().getSourceType()).isEqualTo("FRONTEND_UPLOAD");
    }

    @Test
    void contestChain_fieldMaterialMustBeReviewedBeforeItIsQueuedForIndexing() {
        Fixture fixture = new Fixture(uploadDir);
        fixture.assignInsertedId(90L);
        UserContextHolder.set(new AuthPrincipal(7L, "field-worker", List.of(RoleCodes.USER)));

        KnowledgeDocument uploaded = fixture.service.upload(
                "field temperature-rise record",
                "FRONTEND_UPLOAD",
                3L,
                file()
        );

        assertThat(uploaded.getReviewStatus()).isEqualTo(ReviewStatus.PENDING);
        verify(fixture.documentIndexTaskService, never()).createDocumentParseTask(any());

        when(fixture.documentMapper.selectById(90L)).thenReturn(uploaded);
        UserContextHolder.set(new AuthPrincipal(8L, "reviewer", List.of(RoleCodes.ADMINISTRATOR)));
        KnowledgeDocument approved = fixture.service.approve(90L, "现场资料审核通过");

        assertThat(approved.getReviewStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(approved.getApprovedAt()).isNotNull();
        assertThat(approved.getVectorStatus()).isEqualTo(VectorStatus.NOT_INDEXED);
        verify(fixture.documentIndexTaskService).createDocumentParseTask(90L);
        verify(fixture.auditRecordMapper).insert(any(AuditRecord.class));
    }

    @Test
    void frontendUploadFromAdministratorIsApprovedAndQueuedForIndexing() {
        Fixture fixture = new Fixture(uploadDir);
        fixture.assignInsertedId(89L);
        UserContextHolder.set(new AuthPrincipal(8L, "admin-user", List.of(RoleCodes.ADMINISTRATOR)));

        KnowledgeDocument document = fixture.service.upload(
                "approved manual",
                "FRONTEND_UPLOAD",
                null,
                file()
        );

        assertThat(document.getReviewStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(document.getApprovedAt()).isNotNull();
        verify(fixture.documentIndexTaskService).createDocumentParseTask(89L);
    }

    @Test
    void adminUploadRemainsPendingUntilAudit() {
        Fixture fixture = new Fixture(uploadDir);
        fixture.assignInsertedId(99L);
        UserContextHolder.set(new AuthPrincipal(8L, "admin-user", List.of("ADMIN")));

        KnowledgeDocument document = fixture.service.upload(
                "audit manual",
                "ADMIN_UPLOAD",
                null,
                file()
        );

        assertThat(document.getReviewStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(document.getApprovedAt()).isNull();
        verify(fixture.documentIndexTaskService, never()).createDocumentParseTask(any());
    }

    @Test
    void localMarkdownUploadIsParsedAndSavedAsPendingKnowledge() {
        Fixture fixture = new Fixture(uploadDir);
        fixture.assignInsertedId(123L);
        UserContextHolder.set(new AuthPrincipal(9L, "worker", List.of("USER")));

        KnowledgeDocument document = fixture.service.uploadLocalFile(
                new MockMultipartFile(
                        "file",
                        "pump-check.md",
                        "text/markdown",
                        "# Pump check\n\nRecord bearing temperature and vibration."
                                .getBytes()
                ),
                "",
                null
        );

        assertThat(document.getTitle()).isEqualTo("pump-check");
        assertThat(document.getSourceType()).isEqualTo("local_file");
        assertThat(document.getFileName()).isEqualTo("pump-check.md");
        assertThat(document.getReviewStatus()).isEqualTo(ReviewStatus.PENDING);
        verify(fixture.documentIndexTaskService, never()).createDocumentParseTask(any());
    }

    @Test
    void reindexParsedApprovedDocumentCreatesFreshTextIndexTask() {
        Fixture fixture = new Fixture(uploadDir);
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(77L);
        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setParseStatus("PARSED");
        document.setVectorStatus(VectorStatus.FAILED);
        document.setChunkCount(2);
        document.setDeleted(0);
        when(fixture.documentMapper.selectById(77L)).thenReturn(document);

        KnowledgeDocument result = fixture.service.reindex(77L);

        assertThat(result.getVectorStatus()).isEqualTo(VectorStatus.NOT_INDEXED);
        assertThat(result.getVectorCollection()).isEqualTo("test_chunks");
        verify(fixture.documentIndexTaskService).createTask(
                77L,
                null,
                DocumentIndexTaskService.TYPE_TEXT_CHUNK_INDEX
        );
        verify(fixture.documentIndexTaskService, never()).createDocumentParseTask(any());
    }

    @Test
    void batchDeleteRemovesCloudIndexesBeforeSoftDeletingDocument() {
        Fixture fixture = new Fixture(uploadDir);
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(77L);
        document.setDeleted(0);
        document.setVectorStatus(VectorStatus.INDEXED);
        document.setChunkCount(3);
        when(fixture.documentMapper.selectById(77L)).thenReturn(document);

        Map<String, Object> result = fixture.service.batch(Map.of("action", "delete", "ids", List.of(77L)));

        assertThat(result).containsEntry("affected", 1);
        assertThat(document.getDeleted()).isEqualTo(1);
        assertThat(document.getVectorStatus()).isEqualTo(VectorStatus.NOT_INDEXED);
        assertThat(document.getChunkCount()).isZero();
        verify(fixture.documentIndexingService).deleteDocumentIndexes(77L);
        verify(fixture.documentMapper).updateById(document);
    }

    private MockMultipartFile file() {
        return new MockMultipartFile(
                "file",
                "manual.txt",
                "text/plain",
                "chapter one spark plug replacement".getBytes()
        );
    }

    private static class Fixture {
        private final KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        private final AuditRecordMapper auditRecordMapper = mock(AuditRecordMapper.class);
        private final DocumentIndexTaskService documentIndexTaskService = mock(DocumentIndexTaskService.class);
        private final DocumentIndexingService documentIndexingService = mock(DocumentIndexingService.class);
        private final KnowledgeDocumentService service;

        private Fixture(Path uploadDir) {
            service = new KnowledgeDocumentService(
                    documentMapper,
                    auditRecordMapper,
                    mock(DeviceMapper.class),
                    mock(UserMapper.class),
                    new StorageProperties(uploadDir.toString(), "/uploads"),
                    new MilvusProperties(
                            null,
                            "localhost",
                            19530,
                            null,
                            "default",
                            "test_chunks",
                            "test_images",
                            "aifix_knowledge_images_visual_1024",
                            false,
                            1_000L,
                            1_000L
                    ),
                    documentIndexTaskService,
                    documentIndexingService,
                    List.of(new TxtDocumentTextExtractor())
            );
        }

        private void assignInsertedId(Long id) {
            when(documentMapper.insert(any(KnowledgeDocument.class))).thenAnswer(invocation -> {
                KnowledgeDocument document = invocation.getArgument(0);
                document.setId(id);
                return 1;
            });
        }
    }
}



