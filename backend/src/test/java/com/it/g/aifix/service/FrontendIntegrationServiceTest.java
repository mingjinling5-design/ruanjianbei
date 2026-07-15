package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.mapper.AdminOperationLogMapper;
import com.it.g.aifix.mapper.AttachmentRecordMapper;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.mapper.KnowledgeLibraryMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;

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
}
