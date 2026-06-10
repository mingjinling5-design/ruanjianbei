package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.mapper.AdminOperationLogMapper;
import com.it.g.aifix.mapper.AttachmentRecordMapper;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.KnowledgeLibraryMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FrontendIntegrationServiceTest {

    @Test
    void deleteExperienceRejectsApprovedKnowledge() {
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(9L);
        document.setSourceType("CASE");
        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setDeleted(0);
        when(documentMapper.selectById(9L)).thenReturn(document);
        FrontendIntegrationService service = newService(documentMapper);

        assertThatThrownBy(() -> service.deleteExperience(9L))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo(400));
    }

    private FrontendIntegrationService newService(KnowledgeDocumentMapper documentMapper) {
        return new FrontendIntegrationService(
                mock(KnowledgeLibraryMapper.class),
                documentMapper,
                mock(AttachmentRecordMapper.class),
                mock(AdminOperationLogMapper.class),
                mock(UserMapper.class),
                mock(DeviceMapper.class),
                mock(WorkOrderMapper.class),
                mock(TaskAlertMapper.class),
                mock(KnowledgeDocumentService.class),
                mock(FileStorageService.class),
                mock(AuthService.class),
                new ObjectMapper()
        );
    }
}
