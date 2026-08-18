package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.RegisterRequest;
import com.it.g.aifix.entity.AdminOperationLog;
import com.it.g.aifix.entity.AttachmentRecord;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeLibrary;
import com.it.g.aifix.entity.TaskAlert;
import com.it.g.aifix.entity.User;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class FrontendIntegrationService {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter CODE_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final KnowledgeLibraryMapper libraryMapper;
    private final KnowledgeDocumentMapper documentMapper;
    private final AttachmentRecordMapper attachmentMapper;
    private final AdminOperationLogMapper logMapper;
    private final UserMapper userMapper;
    private final DeviceMapper deviceMapper;
    private final WorkOrderMapper workOrderMapper;
    private final TaskAlertMapper alertMapper;
    private final KnowledgeDocumentService knowledgeDocumentService;
    private final FileStorageService fileStorageService;
    private final AuthService authService;
    private final UserService userService;
    private final ObjectMapper objectMapper;

    public FrontendIntegrationService(
            KnowledgeLibraryMapper libraryMapper,
            KnowledgeDocumentMapper documentMapper,
            AttachmentRecordMapper attachmentMapper,
            AdminOperationLogMapper logMapper,
            UserMapper userMapper,
            DeviceMapper deviceMapper,
            WorkOrderMapper workOrderMapper,
            TaskAlertMapper alertMapper,
            KnowledgeDocumentService knowledgeDocumentService,
            FileStorageService fileStorageService,
            AuthService authService,
            UserService userService,
            ObjectMapper objectMapper
    ) {
        this.libraryMapper = libraryMapper;
        this.documentMapper = documentMapper;
        this.attachmentMapper = attachmentMapper;
        this.logMapper = logMapper;
        this.userMapper = userMapper;
        this.deviceMapper = deviceMapper;
        this.workOrderMapper = workOrderMapper;
        this.alertMapper = alertMapper;
        this.knowledgeDocumentService = knowledgeDocumentService;
        this.fileStorageService = fileStorageService;
        this.authService = authService;
        this.userService = userService;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> adminOverview() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("users", countUsers());
        result.put("devices", countDevices());
        result.put("knowledge", countDocuments());
        result.put("workOrders", countWorkOrders());
        result.put("pendingAudit", documentMapper.selectCount(new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getReviewStatus, ReviewStatus.PENDING)));
        result.put("openAlerts", alertMapper.selectCount(new LambdaQueryWrapper<TaskAlert>()
                .eq(TaskAlert::getDeleted, 0)
                .eq(TaskAlert::getStatus, "OPEN")));
        result.put("recentLogs", listAdminLogs(null));
        return result;
    }

    public List<Map<String, Object>> listLibraries() {
        return libraryMapper.selectList(new LambdaQueryWrapper<KnowledgeLibrary>()
                        .eq(KnowledgeLibrary::getDeleted, 0)
                        .orderByAsc(KnowledgeLibrary::getId))
                .stream()
                .map(this::libraryRow)
                .toList();
    }

    @Transactional
    public Map<String, Object> createLibrary(Map<String, Object> body) {
        String name = requiredText(body, "name", "知识库名称不能为空");
        KnowledgeLibrary existing = libraryMapper.selectOne(new LambdaQueryWrapper<KnowledgeLibrary>()
                .eq(KnowledgeLibrary::getName, name)
                .eq(KnowledgeLibrary::getDeleted, 0));
        if (existing != null) {
            throw new BusinessException("知识库名称已存在");
        }
        KnowledgeLibrary library = new KnowledgeLibrary();
        library.setName(name);
        library.setDescription(text(body, "description", text(body, "desc", "")));
        library.setDeviceType(text(body, "deviceType", "通用设备"));
        library.setCategory(text(body, "category", "文本"));
        library.setStatus("ACTIVE");
        library.setCategory(knowledgeTypeLabel(text(body, "knowledgeType", text(body, "category", "文本"))));
        library.setCreatedBy(UserContextHolder.get().userId());
        library.setDeleted(0);
        libraryMapper.insert(library);
        createLog("创建知识库", name);
        return libraryRow(library);
    }

    @Transactional
    public Map<String, Object> updateLibrary(Long id, Map<String, Object> body) {
        KnowledgeLibrary library = requireLibrary(id);
        if (body.containsKey("name")) library.setName(requiredText(body, "name", "知识库名称不能为空"));
        if (body.containsKey("description") || body.containsKey("desc")) {
            library.setDescription(text(body, "description", text(body, "desc", "")));
        }
        if (body.containsKey("deviceType")) library.setDeviceType(text(body, "deviceType", "通用设备"));
        if (body.containsKey("category")) library.setCategory(text(body, "category", "通用"));
        if (body.containsKey("status")) library.setStatus(text(body, "status", "ACTIVE"));
        if (body.containsKey("category") || body.containsKey("knowledgeType")) {
            library.setCategory(knowledgeTypeLabel(text(body, "knowledgeType", text(body, "category", "文本"))));
        }
        libraryMapper.updateById(library);
        createLog("更新知识库", String.valueOf(id));
        return libraryRow(library);
    }

    @Transactional
    public Map<String, Object> deleteLibrary(Long id) {
        KnowledgeLibrary library = requireLibrary(id);
        long activeDocumentCount = documentMapper.selectCount(new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getSourceType, "LIBRARY:" + id));
        if (activeDocumentCount > 0) {
            throw BusinessException.badRequest("知识库中仍有 " + activeDocumentCount + " 条有效知识，请先迁移或删除知识条目");
        }
        library.setStatus("ARCHIVED");
        library.setDeleted(1);
        library.setUpdatedAt(LocalDateTime.now());
        libraryMapper.updateById(library);
        createLog("删除知识库", library.getName());
        return Map.of("id", id, "deleted", true);
    }

    public Map<String, Object> knowledgeDetail(Long id) {
        KnowledgeDocument document = requireDocument(id);
        ensureCanViewDocument(document);
        return documentRow(document);
    }

    @Transactional
    public Map<String, Object> createKnowledgeItem(Map<String, Object> body) {
        String title = requiredText(body, "title", "知识标题不能为空");
        String content = text(body, "content", text(body, "summary", ""));
        Long libraryId = longValue(body.get("libraryId"));
        Long deviceId = activeDeviceId(body.get("deviceId"));
        String knowledgeType = resolveKnowledgeType(body, libraryId);
        String sourceType = libraryId == null ? knowledgeType : "LIBRARY:" + libraryId;
        KnowledgeDocument document = knowledgeDocumentService.createPendingTextDocument(
                title, sourceType, UserContextHolder.get().userId(), deviceId, content, title + ".txt");
        document.setMetadataJson(writeMetadata(withKnowledgeCode(body, document.getId(), knowledgeType)));
        documentMapper.updateById(document);
        createLog("新增知识条目", title);
        return documentRow(document);
    }

    @Transactional
    public Map<String, Object> updateKnowledgeItem(Long id, Map<String, Object> body) {
        KnowledgeDocument document = requireDocument(id);
        ensureCanModifyDocument(document);
        if (body.containsKey("title")) document.setTitle(requiredText(body, "title", "知识标题不能为空"));
        if (body.containsKey("deviceId")) document.setDeviceId(activeDeviceId(body.get("deviceId")));
        Long libraryId = body.containsKey("libraryId")
                ? longValue(body.get("libraryId"))
                : sourceLibraryId(document.getSourceType());
        String knowledgeType = (body.containsKey("knowledgeType") || body.containsKey("category") || body.containsKey("libraryId"))
                ? resolveKnowledgeType(body, libraryId)
                : normalizeKnowledgeType(text(readMetadata(document.getMetadataJson()), "knowledgeType", document.getSourceType()));
        if (body.containsKey("libraryId") || body.containsKey("knowledgeType") || body.containsKey("category")) {
            document.setSourceType(libraryId == null ? knowledgeType : "LIBRARY:" + libraryId);
        }

        Map<String, Object> metadata = new LinkedHashMap<>(readMetadata(document.getMetadataJson()));
        metadata.put("title", document.getTitle());
        metadata.put("knowledgeType", knowledgeTypeLabel(knowledgeType));
        if (libraryId == null) metadata.remove("libraryId");
        else metadata.put("libraryId", libraryId);
        if (document.getDeviceId() == null) metadata.remove("deviceId");
        else metadata.put("deviceId", document.getDeviceId());
        if (body.containsKey("summary")) {
            metadata.put("summary", text(body, "summary", ""));
        }
        if (body.containsKey("content")) {
            String content = requiredText(body, "content", "知识正文不能为空");
            knowledgeDocumentService.replaceTextContent(document, content, document.getTitle() + ".txt");
            metadata.put("content", content);
            metadata.putIfAbsent("summary", content.length() > 180 ? content.substring(0, 180) : content);
        }
        if (body.containsKey("keywords")) {
            metadata.put("keywords", keywordList(body.get("keywords")));
        }
        if (body.containsKey("riskLevel") || body.containsKey("risk")) {
            metadata.put("riskLevel", text(body, "riskLevel", text(body, "risk", "")));
        }
        if (text(metadata, "knowledgeCode", "").isBlank()) {
            metadata.put("knowledgeCode", buildKnowledgeCode(knowledgeType, id));
            metadata.put("knowledgeCodeGenerated", true);
        }
        document.setMetadataJson(writeMetadata(metadata));
        documentMapper.updateById(document);
        createLog("更新知识条目", String.valueOf(id));
        return documentRow(document);
    }

    @Transactional
    public Map<String, Object> deleteKnowledgeItem(Long id) {
        KnowledgeDocument document = requireDocument(id);
        ensureCanModifyDocument(document);
        document.setDeleted(1);
        documentMapper.updateById(document);
        createLog("删除知识条目", String.valueOf(id));
        return Map.of("id", id, "deleted", true);
    }

    @Transactional
    public Map<String, Object> createAttachment(Map<String, Object> body) {
        AttachmentRecord record = new AttachmentRecord();
        record.setFileName(requiredText(body, "name", "附件名称不能为空"));
        record.setContentType(text(body, "type", "application/octet-stream"));
        record.setFileSize(longValue(body.get("size")) == null ? 0L : longValue(body.get("size")));
        record.setStatus("CREATED");
        record.setUploaderId(UserContextHolder.get().userId());
        record.setDeleted(0);
        attachmentMapper.insert(record);
        return attachmentRow(record);
    }

    @Transactional
    public Map<String, Object> uploadAttachment(MultipartFile file) {
        String fileUrl = fileStorageService.store(file);
        AttachmentRecord record = new AttachmentRecord();
        record.setFileName(file.getOriginalFilename() == null ? "attachment" : file.getOriginalFilename());
        record.setContentType(file.getContentType());
        record.setFileSize(file.getSize());
        record.setFileUrl(fileUrl);
        record.setStatus("UPLOADED");
        record.setUploaderId(UserContextHolder.get().userId());
        record.setDeleted(0);
        attachmentMapper.insert(record);
        return attachmentRow(record);
    }

    public Map<String, Object> getAttachment(Long id) {
        AttachmentRecord record = attachmentMapper.selectById(id);
        if (record == null || Integer.valueOf(1).equals(record.getDeleted())) {
            throw new BusinessException("附件不存在");
        }
        ensureAttachmentOwnerOrManager(record);
        return attachmentRow(record);
    }

    public FileStorageService.StoredFile downloadAttachment(Long id) {
        AttachmentRecord record = attachmentMapper.selectById(id);
        if (record == null || Integer.valueOf(1).equals(record.getDeleted())) {
            throw new BusinessException("闄勪欢涓嶅瓨鍦?");
        }
        ensureAttachmentOwnerOrManager(record);
        return fileStorageService.load(record.getFileUrl());
    }

    @Transactional
    public Map<String, Object> deleteAttachment(Long id) {
        AttachmentRecord record = attachmentMapper.selectById(id);
        if (record == null || Integer.valueOf(1).equals(record.getDeleted())) {
            throw new BusinessException("附件不存在");
        }
        ensureAttachmentOwnerOrManager(record);
        record.setStatus("DELETED");
        record.setDeleted(1);
        attachmentMapper.updateById(record);
        return Map.of("id", id, "deleted", true);
    }

    @Transactional
    public Map<String, Object> submitExperience(Map<String, Object> body) {
        String title = requiredText(body, "title", "经验标题不能为空");
        validateRelatedWorkOrder(body);
        String content = experienceContent(body);
        KnowledgeDocument document = knowledgeDocumentService.createPendingTextDocument(
                title, "CASE", UserContextHolder.get().userId(), activeDeviceId(body.get("deviceId")), content, title + ".txt");
        document.setMetadataJson(writeMetadata(withKnowledgeCode(body, document.getId(), "CASE")));
        documentMapper.updateById(document);
        return experienceRow(document);
    }

    public List<Map<String, Object>> listExperiences(String status, String keyword) {
        LambdaQueryWrapper<KnowledgeDocument> query = new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getSourceType, "CASE")
                .orderByDesc(KnowledgeDocument::getId);
        AuthPrincipal principal = UserContextHolder.get();
        if (!isAdministratorOrReviewer(principal)) query.eq(KnowledgeDocument::getUploaderId, principal.userId());
        if (status != null && !status.isBlank() && !"全部".equals(status)) query.eq(KnowledgeDocument::getReviewStatus, status);
        if (keyword != null && !keyword.isBlank()) {
            query.and(wrapper -> wrapper
                    .like(KnowledgeDocument::getTitle, keyword)
                    .or()
                    .like(KnowledgeDocument::getMetadataJson, keyword));
        }
        return documentMapper.selectList(query).stream().map(this::experienceRow).toList();
    }

    @Transactional
    public Map<String, Object> reviewExperience(Long id, boolean approved, String reason) {
        KnowledgeDocument candidate = requireDocument(id);
        if (!"CASE".equals(candidate.getSourceType())) {
            throw BusinessException.badRequest("只能审核维修经验记录");
        }
        KnowledgeDocument document = approved
                ? knowledgeDocumentService.approve(id, "经验审核通过")
                : knowledgeDocumentService.reject(id, reason == null || reason.isBlank() ? "经验审核未通过" : reason, "经验审核驳回");
        createLog(approved ? "通过经验审核" : "驳回经验审核", String.valueOf(id));
        return experienceRow(document);
    }

    @Transactional
    public Map<String, Object> deleteExperience(Long id) {
        KnowledgeDocument document = requireDocument(id);
        if (!"CASE".equals(document.getSourceType())) {
            throw new BusinessException("只能删除经验审核记录");
        }
        document.setDeleted(1);
        documentMapper.updateById(document);
        createLog("删除经验审核", String.valueOf(id));
        return Map.of("id", id, "deleted", true);
    }

    @Transactional
    public Map<String, Object> updateUserStatus(Long id, String status) {
        boolean enabled = "启用".equals(status) || "ACTIVE".equalsIgnoreCase(status) || "1".equals(status);
        Map<String, Object> updated = userService.updateUser(id, Map.of("status", enabled ? "启用" : "停用"));
        createLog("更新用户状态", id + " -> " + (enabled ? "启用" : "停用"));
        return updated;
    }

    public List<Map<String, Object>> listAdminLogs(String keyword) {
        LambdaQueryWrapper<AdminOperationLog> query = new LambdaQueryWrapper<AdminOperationLog>()
                .eq(AdminOperationLog::getDeleted, 0)
                .orderByDesc(AdminOperationLog::getId)
                .last("LIMIT 100");
        if (keyword != null && !keyword.isBlank()) {
            query.and(item -> item.like(AdminOperationLog::getAction, keyword).or().like(AdminOperationLog::getDetail, keyword));
        }
        return logMapper.selectList(query).stream().map(this::logRow).toList();
    }

    @Transactional
    public Map<String, Object> createUser(RegisterRequest request) {
        User user = authService.createUser(request);
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("groupName", request.groupName());
        if (request.teamId() != null) profile.put("teamId", request.teamId());
        profile.put("roleCode", request.roleCode() == null || request.roleCode().isBlank() ? RoleCodes.USER : request.roleCode());
        Map<String, Object> row = userService.updateUser(user.getId(), profile);
        createLog("新增用户", user.getUsername());
        return row;
    }

    @Transactional
    public Map<String, Object> updateUser(Long id, Map<String, Object> body) {
        Map<String, Object> row = userService.updateUser(id, body == null ? Map.of() : body);
        createLog("更新用户权限", String.valueOf(row.getOrDefault("username", id)));
        return row;
    }

    @Transactional
    public void resetUserPassword(Long id, String newPassword) {
        authService.resetUserPassword(id, newPassword);
        User user = userMapper.selectById(id);
        createLog("重置用户密码", user == null ? String.valueOf(id) : user.getUsername());
    }

    @Transactional
    public Map<String, Object> createLog(String action, String detail) {
        AuthPrincipal principal = UserContextHolder.get();
        AdminOperationLog log = new AdminOperationLog();
        log.setOperatorId(principal.userId());
        log.setOperatorName(principal.username());
        log.setAction(action == null || action.isBlank() ? "未命名操作" : action.strip());
        log.setDetail(detail == null ? "" : detail.strip());
        log.setDeleted(0);
        logMapper.insert(log);
        return logRow(log);
    }

    public Map<String, Object> exportData(Map<String, Object> body) {
        createLog("导出数据", text(body, "scope", "current-view"));
        return Map.of(
                "generatedAt", LocalDateTime.now().format(DATE_TIME),
                "scope", text(body, "scope", "current-view"),
                "counts", Map.of("users", countUsers(), "devices", countDevices(), "knowledge", countDocuments(), "workOrders", countWorkOrders()));
    }

    public List<Map<String, Object>> listNotifications(String status) {
        LambdaQueryWrapper<TaskAlert> query = new LambdaQueryWrapper<TaskAlert>()
                .eq(TaskAlert::getDeleted, 0)
                .orderByDesc(TaskAlert::getId);
        if (status != null && !status.isBlank()) query.eq(TaskAlert::getStatus, status);
        return alertMapper.selectList(query).stream().map(this::notificationRow).toList();
    }

    @Transactional
    public Map<String, Object> markNotificationRead(Long id) {
        TaskAlert alert = alertMapper.selectById(id);
        if (alert == null || Integer.valueOf(1).equals(alert.getDeleted())) throw new BusinessException("通知不存在");
        alert.setStatus("HANDLED");
        alert.setHandledAt(LocalDateTime.now());
        alertMapper.updateById(alert);
        return notificationRow(alert);
    }

    private long countUsers() { return userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getDeleted, 0)); }
    private long countDevices() { return deviceMapper.selectCount(new LambdaQueryWrapper<Device>().eq(Device::getDeleted, 0)); }
    private long countDocuments() { return documentMapper.selectCount(new LambdaQueryWrapper<KnowledgeDocument>().eq(KnowledgeDocument::getDeleted, 0)); }
    private long countWorkOrders() { return workOrderMapper.selectCount(new LambdaQueryWrapper<WorkOrder>().eq(WorkOrder::getDeleted, 0)); }

    private KnowledgeLibrary requireLibrary(Long id) {
        KnowledgeLibrary library = libraryMapper.selectById(id);
        if (library == null || Integer.valueOf(1).equals(library.getDeleted())) throw new BusinessException("知识库不存在");
        return library;
    }

    private KnowledgeDocument requireDocument(Long id) {
        KnowledgeDocument document = documentMapper.selectById(id);
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) throw new BusinessException("知识条目不存在");
        return document;
    }

    private Map<String, Object> libraryRow(KnowledgeLibrary item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", item.getId());
        row.put("name", item.getName());
        row.put("desc", item.getDescription());
        row.put("description", item.getDescription());
        row.put("deviceType", item.getDeviceType());
        row.put("category", item.getCategory());
        row.put("knowledgeType", knowledgeTypeLabel(item.getCategory()));
        row.put("codePrefix", codePrefix(item.getCategory()));
        row.put("status", item.getStatus());
        row.put("itemCount", documentMapper.selectCount(new LambdaQueryWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getDeleted, 0)
                .eq(KnowledgeDocument::getSourceType, "LIBRARY:" + item.getId())));
        return row;
    }

    private Map<String, Object> documentRow(KnowledgeDocument item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", item.getId());
        row.put("title", item.getTitle());
        row.put("sourceType", item.getSourceType());
        row.put("type", item.getFileType());
        row.put("status", item.getReviewStatus());
        row.put("parseStatus", item.getParseStatus());
        row.put("vectorStatus", item.getVectorStatus());
        row.put("fileName", item.getFileName());
        row.put("fileUrl", "/api/knowledge/documents/" + item.getId() + "/file");
        row.put("deviceId", item.getDeviceId());
        Map<String, Object> metadata = readMetadata(item.getMetadataJson());
        row.put("metadata", metadata);
        row.put("knowledgeCode", text(metadata, "knowledgeCode", ""));
        row.put("businessId", text(metadata, "knowledgeCode", ""));
        row.put("knowledgeType", knowledgeTypeLabel(text(metadata, "knowledgeType", item.getSourceType())));
        row.put("libraryId", sourceLibraryId(item.getSourceType()));
        row.put("summary", text(metadata, "summary", ""));
        row.put("content", text(metadata, "content", text(metadata, "summary", "")));
        row.put("keywords", metadata.getOrDefault("keywords", List.of()));
        row.put("riskLevel", text(metadata, "riskLevel", text(metadata, "risk", "")));
        row.put("createdAt", item.getCreatedAt());
        row.put("updatedAt", item.getUpdatedAt());
        return row;
    }

    private void ensureCanViewDocument(KnowledgeDocument document) {
        AuthPrincipal principal = UserContextHolder.get();
        if (isAdministratorOrReviewer(principal) || ReviewStatus.APPROVED.equals(document.getReviewStatus())
                || principal.userId().equals(document.getUploaderId())) return;
        throw BusinessException.forbidden("只能查看已审核知识或本人提交的待审核内容");
    }

    private void ensureCanModifyDocument(KnowledgeDocument document) {
        AuthPrincipal principal = UserContextHolder.get();
        if (isAdministratorOrReviewer(principal)) return;
        if (!principal.userId().equals(document.getUploaderId())) {
            throw BusinessException.forbidden("只能修改或删除本人提交的知识内容");
        }
        if (ReviewStatus.APPROVED.equals(document.getReviewStatus())) {
            throw BusinessException.badRequest("已审核入库的知识不能直接修改或删除，请提交修正反馈重新审核");
        }
    }

    private void ensureAttachmentOwnerOrManager(AttachmentRecord record) {
        AuthPrincipal principal = UserContextHolder.get();
        if (isAdministratorOrReviewer(principal) || principal.userId().equals(record.getUploaderId())) return;
        throw BusinessException.forbidden("只能查看或删除本人上传的附件");
    }

    private boolean isAdministratorOrReviewer(AuthPrincipal principal) {
        return principal.roles().contains(RoleCodes.ADMINISTRATOR);
    }

    private Map<String, Object> attachmentRow(AttachmentRecord item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", item.getId());
        row.put("name", item.getFileName());
        row.put("type", item.getContentType());
        row.put("size", item.getFileSize());
        // 展示/内联加载用公共 /files 路径（<img> 无法携带 JWT），下载端点保留在 downloadUrl。
        String publicUrl = item.getFileUrl();
        row.put("url", publicUrl == null || publicUrl.isBlank()
                ? "/api/attachments/" + item.getId() + "/file"
                : publicUrl);
        row.put("downloadUrl", "/api/attachments/" + item.getId() + "/file");
        row.put("status", item.getStatus());
        row.put("createdAt", item.getCreatedAt());
        return row;
    }

    private Map<String, Object> experienceRow(KnowledgeDocument item) {
        Map<String, Object> row = documentRow(item);
        Map<String, Object> metadata = readMetadata(item.getMetadataJson());
        row.put("deviceName", text(metadata, "deviceName", "通用设备"));
        row.put("deviceModel", text(metadata, "deviceModel", ""));
        row.put("faultPhenomenon", text(metadata, "faultPhenomenon", ""));
        row.put("process", text(metadata, "process", ""));
        row.put("summary", text(metadata, "summary", ""));
        row.put("aiOriginal", text(metadata, "aiOriginal", ""));
        row.put("manualCorrection", text(metadata, "manualCorrection", ""));
        row.put("relatedOrder", text(metadata, "relatedOrder", ""));
        row.put("source", text(metadata, "source", text(metadata, "relatedOrder", "").isBlank() ? "知识" : "工单"));
        row.put("submitter", uploaderName(item.getUploaderId()));
        row.put("submitTime", item.getCreatedAt() == null ? "" : item.getCreatedAt().format(DATE_TIME));
        row.put("status", resolveExperienceStatus(item.getReviewStatus()));
        row.put("createdAt", item.getCreatedAt());
        return row;
    }

    private String experienceContent(Map<String, Object> body) {
        List<String> sections = new ArrayList<>();
        appendSection(sections, "设备", text(body, "deviceName", ""));
        appendSection(sections, "型号", text(body, "deviceModel", ""));
        appendSection(sections, "故障现象", text(body, "faultPhenomenon", ""));
        appendSection(sections, "处理过程", text(body, "process", ""));
        appendSection(sections, "经验总结", text(body, "summary", ""));
        appendSection(sections, "AI辅助判断", text(body, "aiOriginal", ""));
        appendSection(sections, "人工修正", text(body, "manualCorrection", ""));
        appendSection(sections, "关联工单", text(body, "relatedOrder", ""));
        return String.join("\n\n", sections);
    }

    private void validateRelatedWorkOrder(Map<String, Object> body) {
        String relatedOrder = text(body, "relatedOrder", "").trim();
        if (relatedOrder.isBlank()) return;

        WorkOrder workOrder = findWorkOrder(relatedOrder);
        if (workOrder == null || Integer.valueOf(1).equals(workOrder.getDeleted())) {
            throw BusinessException.badRequest("关联工单不存在");
        }
        if (workOrder.getAcceptedAt() == null) {
            throw BusinessException.badRequest("工单必须先接单后才能提交经验审核");
        }

        AuthPrincipal principal = UserContextHolder.get();
        if (!isAdministratorOrReviewer(principal)
                && !Objects.equals(workOrder.getAssignedUserId(), principal.userId())) {
            throw BusinessException.forbidden("只能提交本人已接单工单的经验审核");
        }
    }

    private WorkOrder findWorkOrder(String value) {
        try {
            WorkOrder byId = workOrderMapper.selectById(Long.valueOf(value));
            if (byId != null) return byId;
        } catch (NumberFormatException ignored) {
            // 允许前端使用工单编号关联经验记录。
        }
        return workOrderMapper.selectOne(new LambdaQueryWrapper<WorkOrder>()
                .eq(WorkOrder::getWorkOrderNo, value)
                .last("LIMIT 1"));
    }

    private void appendSection(List<String> sections, String label, String value) {
        if (value != null && !value.isBlank()) sections.add(label + "：" + value);
    }

    private String writeMetadata(Map<String, Object> body) {
        try {
            return objectMapper.writeValueAsString(body == null ? Map.of() : body);
        } catch (Exception exception) {
            throw new BusinessException("提交内容格式不正确");
        }
    }

    private Map<String, Object> withKnowledgeCode(Map<String, Object> body, Long documentId, String knowledgeType) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        if (body != null) metadata.putAll(body);
        String normalizedType = normalizeKnowledgeType(knowledgeType);
        metadata.put("knowledgeType", knowledgeTypeLabel(normalizedType));
        metadata.put("knowledgeCode", buildKnowledgeCode(normalizedType, documentId));
        metadata.put("knowledgeCodeGenerated", true);
        return metadata;
    }

    private String buildKnowledgeCode(String knowledgeType, Long documentId) {
        String prefix = switch (normalizeKnowledgeType(knowledgeType)) {
            case "CASE" -> "CASE";
            case "SOP" -> "SOP";
            case "FAQ" -> "FAQ";
            case "FAULT" -> "FLT";
            case "DEVICE" -> "DEV";
            case "SAFETY" -> "SAFE";
            case "UPLOAD", "DOCUMENT" -> "DOC";
            default -> "TXT";
        };
        long idValue = documentId == null ? 0L : documentId;
        return "%s-%s-%06d".formatted(prefix, LocalDateTime.now().format(CODE_DATE), idValue);
    }

    private String resolveKnowledgeType(Map<String, Object> body, Long libraryId) {
        String submittedType = text(body, "knowledgeType", text(body, "category", ""));
        if (libraryId != null) {
            KnowledgeLibrary library = requireLibrary(libraryId);
            String normalizedSubmitted = normalizeKnowledgeType(submittedType);
            if (submittedType.isBlank() || "TEXT".equals(normalizedSubmitted)) {
                return normalizeKnowledgeType(library.getCategory());
            }
            return normalizedSubmitted;
        }
        if (!submittedType.isBlank()) return normalizeKnowledgeType(submittedType);
        return "TEXT";
    }

    private String codePrefix(String knowledgeType) {
        return switch (normalizeKnowledgeType(knowledgeType)) {
            case "CASE" -> "CASE";
            case "SOP" -> "SOP";
            case "FAQ" -> "FAQ";
            case "FAULT" -> "FLT";
            case "DEVICE" -> "DEV";
            case "SAFETY" -> "SAFE";
            case "UPLOAD", "DOCUMENT" -> "DOC";
            default -> "TXT";
        };
    }

    private String knowledgeTypeLabel(String value) {
        return switch (normalizeKnowledgeType(value)) {
            case "CASE" -> "案例";
            case "SOP" -> "规程";
            case "FAQ" -> "问答";
            case "FAULT" -> "故障";
            case "DEVICE" -> "设备";
            case "SAFETY" -> "安全";
            case "UPLOAD", "DOCUMENT" -> "文档";
            default -> "文本";
        };
    }

    private String normalizeKnowledgeType(String value) {
        if (value == null || value.isBlank()) return "TEXT";
        String normalized = value.strip().toUpperCase();
        return switch (normalized) {
            case "案例", "CASE" -> "CASE";
            case "SOP", "流程", "规程", "标准作业" -> "SOP";
            case "FAQ", "问答", "常见问题" -> "FAQ";
            case "故障", "FAULT" -> "FAULT";
            case "设备", "DEVICE" -> "DEVICE";
            case "安全", "SAFETY" -> "SAFETY";
            case "文档", "DOCUMENT", "UPLOAD" -> "DOCUMENT";
            default -> "TEXT";
        };
    }

    private Long sourceLibraryId(String sourceType) {
        if (sourceType == null || !sourceType.startsWith("LIBRARY:")) return null;
        try {
            return Long.valueOf(sourceType.substring("LIBRARY:".length()));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private List<String> keywordList(Object value) {
        if (value == null) return List.of();
        List<String> result = new ArrayList<>();
        if (value instanceof Iterable<?> items) {
            for (Object item : items) {
                String keyword = item == null ? "" : String.valueOf(item).strip();
                if (!keyword.isBlank()) result.add(keyword);
            }
            return result;
        }
        for (String item : String.valueOf(value).split("[,，;；\\n]+")) {
            String keyword = item.strip();
            if (!keyword.isBlank()) result.add(keyword);
        }
        return result;
    }

    private Map<String, Object> readMetadata(String value) {
        if (value == null || value.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(value, new TypeReference<>() {});
        } catch (Exception exception) {
            return Map.of();
        }
    }

    private String uploaderName(Long uploaderId) {
        User user = uploaderId == null ? null : userMapper.selectById(uploaderId);
        if (user == null) return "未知用户";
        return user.getRealName() == null || user.getRealName().isBlank() ? user.getUsername() : user.getRealName();
    }

    private String resolveExperienceStatus(String status) {
        if (ReviewStatus.APPROVED.equals(status)) return "已通过";
        if (ReviewStatus.REJECTED.equals(status)) return "已驳回";
        return "待审核";
    }

    private Map<String, Object> logRow(AdminOperationLog item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", item.getId());
        row.put("operator", item.getOperatorName());
        row.put("action", item.getAction());
        row.put("detail", item.getDetail());
        row.put("createdAt", item.getCreatedAt());
        return row;
    }

    private Map<String, Object> notificationRow(TaskAlert item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", item.getId());
        row.put("taskId", item.getTaskId());
        row.put("taskStatus", item.getTaskStatus());
        row.put("title", item.getAlertType());
        row.put("message", item.getMessage());
        row.put("severity", item.getSeverity());
        row.put("status", item.getStatus());
        row.put("createdAt", item.getCreatedAt());
        row.put("handledAt", item.getHandledAt());
        row.put("updatedAt", item.getUpdatedAt());
        return row;
    }

    private String requiredText(Map<String, Object> body, String key, String message) {
        String value = text(body, key, "");
        if (value.isBlank()) throw new BusinessException(message);
        return value;
    }

    private String text(Map<String, Object> body, String key, String fallback) {
        if (body == null || body.get(key) == null) return fallback;
        String value = String.valueOf(body.get(key)).strip();
        return value.isBlank() ? fallback : value;
    }

    private Long longValue(Object value) {
        if (value == null || String.valueOf(value).isBlank()) return null;
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException exception) {
            throw new BusinessException("ID 格式不正确");
        }
    }

    private Long activeDeviceId(Object value) {
        Long deviceId = longValue(value);
        if (deviceId == null) return null;
        Device device = deviceMapper.selectById(deviceId);
        if (device == null || Integer.valueOf(1).equals(device.getDeleted())) {
            throw new BusinessException("关联设备不存在，请选择设备台账中的有效设备或留空");
        }
        return deviceId;
    }
}
