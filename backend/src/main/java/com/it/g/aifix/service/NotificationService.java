package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.entity.AnnouncementReceipt;
import com.it.g.aifix.entity.SystemAnnouncement;
import com.it.g.aifix.entity.TaskAlert;
import com.it.g.aifix.mapper.AnnouncementReceiptMapper;
import com.it.g.aifix.mapper.SystemAnnouncementMapper;
import com.it.g.aifix.mapper.TaskAlertMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class NotificationService {

    private static final String ANNOUNCEMENT_PREFIX = "announcement-";
    private static final Set<String> CATEGORIES = Set.of("NOTICE", "MAINTENANCE", "POLICY", "SECURITY");
    private static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH", "URGENT");
    private static final Set<String> AUDIENCES = Set.of("ALL", "USER", "ADMIN");

    private final TaskAlertMapper taskAlertMapper;
    private final SystemAnnouncementMapper announcementMapper;
    private final AnnouncementReceiptMapper receiptMapper;

    public NotificationService(
            TaskAlertMapper taskAlertMapper,
            SystemAnnouncementMapper announcementMapper,
            AnnouncementReceiptMapper receiptMapper
    ) {
        this.taskAlertMapper = taskAlertMapper;
        this.announcementMapper = announcementMapper;
        this.receiptMapper = receiptMapper;
    }

    public List<Map<String, Object>> listNotifications(String status) {
        AuthPrincipal principal = UserContextHolder.get();
        boolean admin = isAdmin(principal);
        String requestedStatus = normalizeStatusFilter(status);
        LocalDateTime now = LocalDateTime.now();

        List<SystemAnnouncement> announcements = announcementMapper.selectList(
                new LambdaQueryWrapper<SystemAnnouncement>()
                        .eq(SystemAnnouncement::getDeleted, 0)
                        .eq(SystemAnnouncement::getStatus, "PUBLISHED")
                        .le(SystemAnnouncement::getPublishedAt, now)
                        .and(query -> query.eq(SystemAnnouncement::getAudience, "ALL")
                                .or()
                                .eq(SystemAnnouncement::getAudience, admin ? "ADMIN" : "USER"))
                        .and(query -> query.isNull(SystemAnnouncement::getExpiresAt)
                                .or()
                                .gt(SystemAnnouncement::getExpiresAt, now))
                        .orderByDesc(SystemAnnouncement::getPublishedAt)
                        .last("LIMIT 100"));

        Set<Long> readAnnouncementIds = new HashSet<>();
        if (!announcements.isEmpty()) {
            List<Long> ids = announcements.stream().map(SystemAnnouncement::getId).toList();
            receiptMapper.selectList(new LambdaQueryWrapper<AnnouncementReceipt>()
                            .eq(AnnouncementReceipt::getUserId, principal.userId())
                            .in(AnnouncementReceipt::getAnnouncementId, ids))
                    .forEach(receipt -> readAnnouncementIds.add(receipt.getAnnouncementId()));
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (SystemAnnouncement announcement : announcements) {
            boolean read = readAnnouncementIds.contains(announcement.getId());
            if (matchesStatus(requestedStatus, read)) rows.add(announcementNotificationRow(announcement, read));
        }

        if (admin) {
            List<TaskAlert> alerts = taskAlertMapper.selectList(new LambdaQueryWrapper<TaskAlert>()
                    .eq(TaskAlert::getDeleted, 0)
                    .orderByDesc(TaskAlert::getCreatedAt)
                    .last("LIMIT 100"));
            for (TaskAlert alert : alerts) {
                boolean read = "HANDLED".equalsIgnoreCase(alert.getStatus());
                if (matchesStatus(requestedStatus, read)) rows.add(taskAlertNotificationRow(alert));
            }
        }

        rows.sort((left, right) -> String.valueOf(right.get("createdAt")).compareTo(String.valueOf(left.get("createdAt"))));
        return rows.size() > 100 ? new ArrayList<>(rows.subList(0, 100)) : rows;
    }

    @Transactional
    public Map<String, Object> markNotificationRead(String notificationId) {
        if (notificationId != null && notificationId.startsWith(ANNOUNCEMENT_PREFIX)) {
            Long announcementId = parseId(notificationId.substring(ANNOUNCEMENT_PREFIX.length()), "公告不存在");
            SystemAnnouncement announcement = requireAnnouncement(announcementId);
            AuthPrincipal principal = UserContextHolder.get();
            AnnouncementReceipt receipt = receiptMapper.selectOne(new LambdaQueryWrapper<AnnouncementReceipt>()
                    .eq(AnnouncementReceipt::getAnnouncementId, announcementId)
                    .eq(AnnouncementReceipt::getUserId, principal.userId())
                    .last("LIMIT 1"));
            if (receipt == null) {
                receipt = new AnnouncementReceipt();
                receipt.setAnnouncementId(announcementId);
                receipt.setUserId(principal.userId());
                receipt.setReadAt(LocalDateTime.now());
                receiptMapper.insert(receipt);
            }
            return announcementNotificationRow(announcement, true);
        }

        AuthPrincipal principal = UserContextHolder.get();
        if (!isAdmin(principal)) throw new BusinessException(403, "无权处理系统告警");
        Long alertId = parseId(notificationId, "通知不存在");
        TaskAlert alert = taskAlertMapper.selectById(alertId);
        if (alert == null || Integer.valueOf(1).equals(alert.getDeleted())) throw new BusinessException("通知不存在");
        alert.setStatus("HANDLED");
        alert.setHandledAt(LocalDateTime.now());
        taskAlertMapper.updateById(alert);
        return taskAlertNotificationRow(alert);
    }

    public List<Map<String, Object>> listAdminAnnouncements(String status) {
        LambdaQueryWrapper<SystemAnnouncement> query = new LambdaQueryWrapper<SystemAnnouncement>()
                .eq(SystemAnnouncement::getDeleted, 0)
                .orderByDesc(SystemAnnouncement::getUpdatedAt);
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            query.eq(SystemAnnouncement::getStatus, status.strip().toUpperCase(Locale.ROOT));
        }
        return announcementMapper.selectList(query).stream().map(this::announcementAdminRow).toList();
    }

    @Transactional
    public Map<String, Object> createAnnouncement(Map<String, Object> body) {
        AuthPrincipal principal = UserContextHolder.get();
        SystemAnnouncement announcement = new SystemAnnouncement();
        applyAnnouncementFields(announcement, body);
        announcement.setPublisherId(principal.userId());
        announcement.setPublisherName(principal.username());
        announcement.setStatus(booleanValue(body.get("publishNow")) ? "PUBLISHED" : "DRAFT");
        if ("PUBLISHED".equals(announcement.getStatus())) announcement.setPublishedAt(LocalDateTime.now());
        announcement.setDeleted(0);
        validateAnnouncement(announcement);
        announcementMapper.insert(announcement);
        return announcementAdminRow(announcement);
    }

    @Transactional
    public Map<String, Object> updateAnnouncement(Long id, Map<String, Object> body) {
        SystemAnnouncement announcement = requireAnnouncement(id);
        applyAnnouncementFields(announcement, body);
        validateAnnouncement(announcement);
        announcementMapper.updateById(announcement);
        return announcementAdminRow(announcement);
    }

    @Transactional
    public Map<String, Object> publishAnnouncement(Long id) {
        SystemAnnouncement announcement = requireAnnouncement(id);
        validateAnnouncement(announcement);
        if (announcement.getExpiresAt() != null && !announcement.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new BusinessException("公告有效期必须晚于当前时间");
        }
        AuthPrincipal principal = UserContextHolder.get();
        announcement.setStatus("PUBLISHED");
        announcement.setPublishedAt(LocalDateTime.now());
        announcement.setPublisherId(principal.userId());
        announcement.setPublisherName(principal.username());
        announcementMapper.updateById(announcement);
        return announcementAdminRow(announcement);
    }

    @Transactional
    public Map<String, Object> withdrawAnnouncement(Long id) {
        SystemAnnouncement announcement = requireAnnouncement(id);
        announcement.setStatus("WITHDRAWN");
        announcementMapper.updateById(announcement);
        return announcementAdminRow(announcement);
    }

    @Transactional
    public void deleteAnnouncement(Long id) {
        SystemAnnouncement announcement = requireAnnouncement(id);
        announcement.setDeleted(1);
        announcementMapper.updateById(announcement);
    }

    private void applyAnnouncementFields(SystemAnnouncement announcement, Map<String, Object> body) {
        announcement.setTitle(text(body.get("title")));
        announcement.setContent(text(body.get("content")));
        announcement.setCategory(enumValue(body.get("category"), CATEGORIES, "NOTICE"));
        announcement.setPriority(enumValue(body.get("priority"), PRIORITIES, "MEDIUM"));
        announcement.setAudience(enumValue(body.get("audience"), AUDIENCES, "ALL"));
        announcement.setExpiresAt(parseDateTime(body.get("expiresAt")));
    }

    private void validateAnnouncement(SystemAnnouncement announcement) {
        if (announcement.getTitle() == null || announcement.getTitle().isBlank()) throw new BusinessException("公告标题不能为空");
        if (announcement.getTitle().length() > 120) throw new BusinessException("公告标题不能超过 120 个字符");
        if (announcement.getContent() == null || announcement.getContent().isBlank()) throw new BusinessException("公告内容不能为空");
        if (announcement.getContent().length() > 4000) throw new BusinessException("公告内容不能超过 4000 个字符");
    }

    private SystemAnnouncement requireAnnouncement(Long id) {
        SystemAnnouncement announcement = announcementMapper.selectById(id);
        if (announcement == null || Integer.valueOf(1).equals(announcement.getDeleted())) throw new BusinessException("公告不存在");
        return announcement;
    }

    private Map<String, Object> announcementNotificationRow(SystemAnnouncement item, boolean read) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", ANNOUNCEMENT_PREFIX + item.getId());
        row.put("announcementId", item.getId());
        row.put("type", "ANNOUNCEMENT");
        row.put("title", item.getTitle());
        row.put("message", item.getContent());
        row.put("category", item.getCategory());
        row.put("severity", item.getPriority());
        row.put("audience", item.getAudience());
        row.put("publisherName", item.getPublisherName());
        row.put("status", read ? "HANDLED" : "OPEN");
        row.put("createdAt", item.getPublishedAt());
        row.put("updatedAt", item.getUpdatedAt());
        row.put("expiresAt", item.getExpiresAt());
        return row;
    }

    private Map<String, Object> taskAlertNotificationRow(TaskAlert item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", item.getId());
        row.put("taskId", item.getTaskId());
        row.put("taskStatus", item.getTaskStatus());
        row.put("type", "SYSTEM_ALERT");
        row.put("title", item.getAlertType());
        row.put("message", item.getMessage());
        row.put("severity", item.getSeverity());
        row.put("status", item.getStatus());
        row.put("createdAt", item.getCreatedAt());
        row.put("handledAt", item.getHandledAt());
        row.put("updatedAt", item.getUpdatedAt());
        return row;
    }

    private Map<String, Object> announcementAdminRow(SystemAnnouncement item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", item.getId());
        row.put("title", item.getTitle());
        row.put("content", item.getContent());
        row.put("category", item.getCategory());
        row.put("priority", item.getPriority());
        row.put("audience", item.getAudience());
        row.put("status", item.getStatus());
        row.put("publisherId", item.getPublisherId());
        row.put("publisherName", item.getPublisherName());
        row.put("publishedAt", item.getPublishedAt());
        row.put("expiresAt", item.getExpiresAt());
        row.put("createdAt", item.getCreatedAt());
        row.put("updatedAt", item.getUpdatedAt());
        return row;
    }

    private boolean isAdmin(AuthPrincipal principal) {
        return principal.roles().contains(RoleCodes.ADMINISTRATOR) || principal.roles().contains(RoleCodes.REVIEWER);
    }

    private boolean matchesStatus(String requestedStatus, boolean read) {
        return requestedStatus == null || ("READ".equals(requestedStatus) ? read : !read);
    }

    private String normalizeStatusFilter(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value)) return null;
        String normalized = value.strip().toUpperCase(Locale.ROOT);
        return Set.of("READ", "HANDLED", "DONE", "CLOSED").contains(normalized) ? "READ" : "UNREAD";
    }

    private String enumValue(Object value, Set<String> allowed, String fallback) {
        String normalized = text(value).toUpperCase(Locale.ROOT);
        return allowed.contains(normalized) ? normalized : fallback;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).strip();
    }

    private boolean booleanValue(Object value) {
        return value instanceof Boolean bool ? bool : "true".equalsIgnoreCase(text(value));
    }

    private LocalDateTime parseDateTime(Object value) {
        String raw = text(value);
        if (raw.isBlank()) return null;
        try {
            return LocalDateTime.parse(raw);
        } catch (DateTimeParseException exception) {
            throw new BusinessException("公告有效期格式不正确");
        }
    }

    private Long parseId(String value, String message) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException exception) {
            throw new BusinessException(message);
        }
    }
}
