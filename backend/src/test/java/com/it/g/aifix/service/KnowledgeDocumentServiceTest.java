package com.it.g.aifix.service;

import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.ReviewStatus;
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
    void frontendUploadIsApprovedAndQueuedForIndexing() {
        Fixture fixture = new Fixture(uploadDir);
        fixture.assignInsertedId(88L);
        UserContextHolder.set(new AuthPrincipal(7L, "frontend-user", List.of("USER")));

        KnowledgeDocument document = fixture.service.upload(
                "spark plug manual",
                "FRONTEND_UPLOAD",
                3L,
                file()
        );

        assertThat(document.getReviewStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(document.getApprovedAt()).isNotNull();
        assertThat(document.getUploaderId()).isEqualTo(7L);
        assertThat(document.getDeviceId()).isEqualTo(3L);
        assertThat(document.getVectorCollection()).isEqualTo("test_chunks");
        verify(fixture.documentIndexTaskService).createDocumentParseTask(88L);

        ArgumentCaptor<KnowledgeDocument> documentCaptor = ArgumentCaptor.forClass(KnowledgeDocument.class);
        verify(fixture.documentMapper).insert(documentCaptor.capture());
        assertThat(documentCaptor.getValue().getSourceType()).isEqualTo("FRONTEND_UPLOAD");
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
        private final DocumentIndexTaskService documentIndexTaskService = mock(DocumentIndexTaskService.class);
        private final KnowledgeDocumentService service;

        private Fixture(Path uploadDir) {
            service = new KnowledgeDocumentService(
                    documentMapper,
                    mock(AuditRecordMapper.class),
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
                            false,
                            1_000L,
                            1_000L
                    ),
                    documentIndexTaskService,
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
