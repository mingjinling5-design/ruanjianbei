package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.entity.AdminOperationLog;
import com.it.g.aifix.entity.AttachmentRecord;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeLibrary;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.AdminOperationLogMapper;
import com.it.g.aifix.mapper.AttachmentRecordMapper;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.KnowledgeLibraryMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FrontendIntegrationServiceTest {

    @Mock private KnowledgeLibraryMapper libraryMapper;
    @Mock private KnowledgeDocumentMapper documentMapper;
    @Mock private AttachmentRecordMapper attachmentMapper;
    @Mock private AdminOperationLogMapper logMapper;
    @Mock private UserMapper userMapper;
    @Mock private DeviceMapper deviceMapper;
    @Mock private WorkOrderMapper workOrderMapper;
    @Mock private TaskAlertMapper alertMapper;
    @Mock private KnowledgeDocumentService knowledgeDocumentService;
    @Mock private FileStorageService fileStorageService;
    @Mock private AuthService authService;
    @Mock private UserService userService;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private FrontendIntegrationService service;

    @AfterEach
    void cleanup() {
        UserContextHolder.clear();
    }

    @Test
    void createKnowledgeItemRejectsUnknownDeviceBeforeDatabaseInsert() {
        BusinessException exception = assertThrows(BusinessException.class, () -> service.createKnowledgeItem(Map.of(
                "title", "测试知识",
                "content", "测试内容",
                "deviceId", "999999"
        )));

        assertEquals("关联设备不存在，请选择设备台账中的有效设备或留空", exception.getMessage());
        verifyNoInteractions(knowledgeDocumentService);
    }

    @Test
    void maintenanceUserCannotModifyAnotherUsersPendingKnowledge() {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(8L);
        document.setUploaderId(9L);
        document.setReviewStatus(ReviewStatus.PENDING);
        document.setDeleted(0);
        when(documentMapper.selectById(8L)).thenReturn(document);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.updateKnowledgeItem(8L, Map.of("title", "越权修改")));

        assertEquals("只能修改或删除本人提交的知识内容", exception.getMessage());
    }

    @Test
    void maintenanceUserCannotDeleteApprovedKnowledgeDirectly() {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(8L);
        document.setUploaderId(7L);
        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setDeleted(0);
        when(documentMapper.selectById(8L)).thenReturn(document);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.deleteKnowledgeItem(8L));

        assertEquals("已审核入库的知识不能直接修改或删除，请提交修正反馈重新审核", exception.getMessage());
    }

    @Test
    void maintenanceUserCannotReadAnotherUsersAttachment() {
        AttachmentRecord record = new AttachmentRecord();
        record.setId(5L);
        record.setUploaderId(9L);
        record.setDeleted(0);
        when(attachmentMapper.selectById(5L)).thenReturn(record);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.getAttachment(5L));

        assertEquals("只能查看或删除本人上传的附件", exception.getMessage());
    }

    @Test
    void experienceSubmissionRequiresAcceptedRelatedWorkOrder() {
        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(11L);
        workOrder.setWorkOrderNo("WO-11");
        workOrder.setDeleted(0);
        workOrder.setStatus("待接单");
        when(workOrderMapper.selectById(11L)).thenReturn(workOrder);
        UserContextHolder.set(new AuthPrincipal(7L, "worker", List.of("USER")));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.submitExperience(Map.of(
                        "title", "未接单工单复盘",
                        "relatedOrder", 11L
                )));

        assertEquals("工单必须先接单后才能提交经验审核", exception.getMessage());
        verifyNoInteractions(knowledgeDocumentService);
    }

    @Test
    void deleteLibrarySoftDeletesEmptyLibrary() {
        KnowledgeLibrary library = library(12L, "临时知识库");
        when(libraryMapper.selectById(12L)).thenReturn(library);
        when(documentMapper.selectCount(any())).thenReturn(0L);
        UserContextHolder.set(new AuthPrincipal(1L, "admin", List.of("ADMINISTRATOR")));

        Map<String, Object> result = service.deleteLibrary(12L);

        assertEquals(true, result.get("deleted"));
        assertEquals(1, library.getDeleted());
        assertEquals("ARCHIVED", library.getStatus());
        verify(libraryMapper).updateById(library);
        verify(logMapper).insert(any(AdminOperationLog.class));
    }

    @Test
    void deleteLibraryRejectsLibraryWithActiveDocuments() {
        KnowledgeLibrary library = library(12L, "在用知识库");
        when(libraryMapper.selectById(12L)).thenReturn(library);
        when(documentMapper.selectCount(any())).thenReturn(3L);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.deleteLibrary(12L));

        assertEquals("知识库中仍有 3 条有效知识，请先迁移或删除知识条目", exception.getMessage());
        verify(libraryMapper, org.mockito.Mockito.never()).updateById(any(KnowledgeLibrary.class));
        verifyNoInteractions(logMapper);
    }

    private KnowledgeLibrary library(Long id, String name) {
        KnowledgeLibrary library = new KnowledgeLibrary();
        library.setId(id);
        library.setName(name);
        library.setStatus("ACTIVE");
        library.setDeleted(0);
        return library;
    }
}
