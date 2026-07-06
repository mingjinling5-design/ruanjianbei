package com.it.g.aifix.service;

import com.it.g.aifix.config.MilvusProperties;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.mapper.AuditRecordMapper;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
    void frontendUploadRemainsPendingUntilAudit() {
        Fixture fixture = new Fixture(uploadDir);
        fixture.assignInsertedId(88L);
        UserContextHolder.set(new AuthPrincipal(7L, "frontend-user", List.of("USER")));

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
        verify(fixture.documentIndexTaskService, never()).createDocumentParseTask(88L);

        ArgumentCaptor<KnowledgeDocument> documentCaptor = ArgumentCaptor.forClass(KnowledgeDocument.class);
        verify(fixture.documentMapper).insert(documentCaptor.capture());
        assertThat(documentCaptor.getValue().getSourceType()).isEqualTo("FRONTEND_UPLOAD");
    }

    @Test
    void adminUploadRemainsPendingUntilAudit() {
        Fixture fixture = new Fixture(uploadDir);
        fixture.assignInsertedId(99L);
        UserContextHolder.set(new AuthPrincipal(8L, "admin-user", List.of("ADMINISTRATOR")));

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
    void ordinaryUserUploadIgnoresUnreadablePendingDuplicate() {
        Fixture fixture = new Fixture(uploadDir);
        fixture.assignInsertedId(101L);
        KnowledgeDocument pending = document(55L, ReviewStatus.PENDING);
        when(fixture.documentMapper.selectList(any())).thenReturn(List.of(pending));
        UserContextHolder.set(new AuthPrincipal(7L, "frontend-user", List.of("USER")));

        KnowledgeDocument document = fixture.service.upload(
                "duplicate manual",
                "FRONTEND_UPLOAD",
                3L,
                file()
        );

        assertThat(document).isNotSameAs(pending);
        assertThat(document.getId()).isEqualTo(101L);
        assertThat(document.getReviewStatus()).isEqualTo(ReviewStatus.PENDING);
        verify(fixture.documentMapper).insert(any(KnowledgeDocument.class));
    }

    @Test
    void ordinaryUserUploadReusesReadableApprovedDuplicate() {
        Fixture fixture = new Fixture(uploadDir);
        KnowledgeDocument pending = document(55L, ReviewStatus.PENDING);
        KnowledgeDocument approved = document(56L, ReviewStatus.APPROVED);
        when(fixture.documentMapper.selectList(any())).thenReturn(List.of(pending, approved));
        UserContextHolder.set(new AuthPrincipal(7L, "frontend-user", List.of("USER")));

        KnowledgeDocument document = fixture.service.upload(
                "duplicate manual",
                "FRONTEND_UPLOAD",
                3L,
                file()
        );

        assertThat(document).isSameAs(approved);
        verify(fixture.documentMapper, never()).insert(any(KnowledgeDocument.class));
    }

    @Test
    void ordinaryUserCannotListPendingDocuments() {
        Fixture fixture = new Fixture(uploadDir);
        UserContextHolder.set(new AuthPrincipal(7L, "frontend-user", List.of("USER")));

        assertThatThrownBy(() -> fixture.service.list(ReviewStatus.PENDING))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo(403));
    }

    @Test
    void ordinaryUserCannotReadPendingDocumentDetail() {
        Fixture fixture = new Fixture(uploadDir);
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(77L);
        document.setReviewStatus(ReviewStatus.PENDING);
        document.setDeleted(0);
        when(fixture.documentMapper.selectById(77L)).thenReturn(document);
        UserContextHolder.set(new AuthPrincipal(7L, "frontend-user", List.of("USER")));

        assertThatThrownBy(() -> fixture.service.detail(77L))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo(403));
    }

    @Test
    void adminCanReadPendingDocumentDetail() {
        Fixture fixture = new Fixture(uploadDir);
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(77L);
        document.setReviewStatus(ReviewStatus.PENDING);
        document.setDeleted(0);
        when(fixture.documentMapper.selectById(77L)).thenReturn(document);
        UserContextHolder.set(new AuthPrincipal(1L, "admin", List.of("ADMINISTRATOR")));

        assertThat(fixture.service.detail(77L)).isSameAs(document);
    }

    @Test
    void approveRejectRequirePendingDocument() {
        Fixture fixture = new Fixture(uploadDir);
        UserContextHolder.set(new AuthPrincipal(1L, "admin", List.of("ADMINISTRATOR")));
        KnowledgeDocument approved = document(10L, ReviewStatus.APPROVED);
        when(fixture.documentMapper.selectById(10L)).thenReturn(approved);
        KnowledgeDocument rejected = document(11L, ReviewStatus.REJECTED);
        when(fixture.documentMapper.selectById(11L)).thenReturn(rejected);

        assertThatThrownBy(() -> fixture.service.approve(10L, "again"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo(400));
        assertThatThrownBy(() -> fixture.service.reject(11L, "again", "again"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo(400));
        verify(fixture.documentMapper, never()).updateById(any(KnowledgeDocument.class));
    }

    private MockMultipartFile file() {
        return new MockMultipartFile(
                "file",
                "manual.txt",
                "text/plain",
                "chapter one spark plug replacement".getBytes()
        );
    }

    private KnowledgeDocument document(Long id, String reviewStatus) {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(id);
        document.setReviewStatus(reviewStatus);
        document.setDeleted(0);
        return document;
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
                    documentIndexTaskService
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
