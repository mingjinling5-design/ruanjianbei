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
import org.springframework.jdbc.core.JdbcTemplate;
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
    private final JdbcTemplate jdbcTemplate;

    public NotificationService(
            TaskAlertMapper taskAlertMapper,
            SystemAnnouncementMapper announcementMapper,
            AnnouncementReceiptMapper receiptMapper,
            JdbcTemplate jdbcTemplate
    ) {
        this.taskAlertMapper = taskAlertMapper;
        this.announcementMapper = announcementMapper;
        this.receiptMapper = receiptMapper;
        this.jdbcTemplate = jdbcTemplate;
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

        rows.addAll(listMaintenancePlanNotifications(principal.userId(), requestedStatus));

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
        if (notificationId != null && notificationId.startsWith(MAINTENANCE_PLAN_PREFIX)) {
            return markMaintenancePlanNotificationRead(notificationId);
        }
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

    private static final String MAINTENANCE_PLAN_PREFIX = "maintenance-plan-";

    @Transactional
    public void syncMaintenancePlanNotifications(Long planId) {
        Map<String, Object> plan;
        try {
            plan = jdbcTemplate.queryForMap("""
                    SELECT p.id, p.plan_name, p.inspection_level, p.cycle_days, p.next_run_at,
                           p.priority, p.instructions, p.assignment_type, p.assignee_user_id,
                           p.assignee_team_id, d.device_name AS device_name,
                           u.real_name AS assignee_name, t.team_name AS team_name
                    FROM preventive_maintenance_plans p
                    JOIN devices d ON d.id=p.device_id
                    LEFT JOIN users u ON u.id=p.assignee_user_id
                    LEFT JOIN maintenance_teams t ON t.id=p.assignee_team_id
                    WHERE p.id=? AND p.deleted=0
                    """, planId);
        } catch (Exception exception) {
            return;
        }

        String assignmentType = normalizeAssignmentType(plan.get("assignment_type"), plan.get("assignee_user_id"), plan.get("assignee_team_id"));
        List<Long> recipients = maintenancePlanRecipients(assignmentType,
                nullableLong(plan.get("assignee_user_id")), nullableLong(plan.get("assignee_team_id")));
        archivePlanNotificationsForOtherRecipients(planId, recipients);
        if (recipients.isEmpty()) return;

        String targetLabel = "USER".equals(assignmentType)
                ? "个人：" + text(plan.get("assignee_name"), "责任人")
                : "班组：" + text(plan.get("team_name"), "维护班组");
        String message = "设备「" + text(plan.get("device_name"), "未命名设备") + "」的维护计划「"
                + text(plan.get("plan_name"), "未命名计划") + "」已分配给" + targetLabel + "。"
                + "执行时间：" + formatDateTime(plan.get("next_run_at")) + "；"
                + "周期：每" + text(plan.get("cycle_days"), "--") + "天；"
                + "工作内容：" + text(plan.get("instructions"), "按计划完成设备检查与保养") + "。";
        for (Long recipientId : recipients) {
            String dedupeKey = "PM_ASSIGNMENT:" + planId + ":" + recipientId;
            jdbcTemplate.update("""
                    INSERT INTO maintenance_plan_notifications
                    (plan_id, user_id, dedupe_key, notification_type, assignment_type, title, message, severity, status)
                    VALUES (?, ?, ?, 'PLAN_ASSIGNMENT', ?, ?, ?, ?, 'OPEN')
                    ON DUPLICATE KEY UPDATE
                      title=VALUES(title), message=VALUES(message), assignment_type=VALUES(assignment_type),
                      severity=VALUES(severity), status='OPEN', read_at=NULL, deleted=0
                    """, planId, recipientId, dedupeKey, assignmentType,
                    "维护计划已分配：" + text(plan.get("plan_name"), "未命名计划"), message,
                    prioritySeverity(plan.get("priority")));
        }
    }

    @Transactional
    public void notifyMaintenancePlanWorkOrder(Long planId, Long workOrderId, String workOrderNo,
                                                LocalDateTime scheduledFor) {
        Map<String, Object> plan;
        try {
            plan = jdbcTemplate.queryForMap("""
                    SELECT p.plan_name, p.assignment_type, p.assignee_user_id, p.assignee_team_id,
                           d.device_name AS device_name, u.real_name AS assignee_name, t.team_name AS team_name
                    FROM preventive_maintenance_plans p
                    JOIN devices d ON d.id=p.device_id
                    LEFT JOIN users u ON u.id=p.assignee_user_id
                    LEFT JOIN maintenance_teams t ON t.id=p.assignee_team_id
                    WHERE p.id=? AND p.deleted=0
                    """, planId);
        } catch (Exception exception) {
            return;
        }
        String assignmentType = normalizeAssignmentType(plan.get("assignment_type"), plan.get("assignee_user_id"), plan.get("assignee_team_id"));
        List<Long> recipients = maintenancePlanRecipients(assignmentType,
                nullableLong(plan.get("assignee_user_id")), nullableLong(plan.get("assignee_team_id")));
        String message = "设备「" + text(plan.get("device_name"), "未命名设备") + "」维护计划「"
                + text(plan.get("plan_name"), "未命名计划") + "」已生成工单 " + text(workOrderNo, "--")
                + "，计划执行时间：" + formatDateTime(scheduledFor) + "。请按通知进入工作台处理。";
        for (Long recipientId : recipients) {
            String dedupeKey = "PM_RUN:" + planId + ":" + recipientId + ":" + workOrderId;
            jdbcTemplate.update("""
                    INSERT INTO maintenance_plan_notifications
                    (plan_id, user_id, dedupe_key, notification_type, assignment_type, work_order_id, title, message, severity, status)
                    VALUES (?, ?, ?, 'WORK_ORDER', ?, ?, ?, ?, 'HIGH', 'OPEN')
                    ON DUPLICATE KEY UPDATE
                      title=VALUES(title), message=VALUES(message), assignment_type=VALUES(assignment_type),
                      work_order_id=VALUES(work_order_id), severity=VALUES(severity), status='OPEN', read_at=NULL, deleted=0
                    """, planId, recipientId, dedupeKey, assignmentType, workOrderId,
                    "维护工单待处理：" + text(plan.get("plan_name"), "预防性维护"), message);
        }
    }

    /**
     * Rebuild open work-order notifications after a maintenance plan edit. The
     * generated order remains the same, but its recipients and message may change.
     */
    @Transactional
    public void syncMaintenancePlanWorkOrderNotifications(Long planId) {
        List<Map<String, Object>> openOrders = jdbcTemplate.queryForList("""
                SELECT r.work_order_id AS work_order_id, w.work_order_no AS work_order_no,
                       COALESCE(w.planned_start_at, r.scheduled_for) AS scheduled_for
                FROM preventive_maintenance_runs r
                JOIN work_order w ON w.id=r.work_order_id
                WHERE r.plan_id=? AND r.run_status='COMPLETED' AND w.deleted=0
                  AND w.status NOT IN ('待确认', '已完成', '已关闭')
                ORDER BY w.id DESC
                """, planId);
        if (openOrders.isEmpty()) return;

        String placeholders = String.join(",", openOrders.stream().map(item -> "?").toList());
        List<Object> args = new ArrayList<>();
        args.add(planId);
        openOrders.forEach(item -> args.add(item.get("work_order_id")));
        jdbcTemplate.update("""
                UPDATE maintenance_plan_notifications
                SET deleted=1
                WHERE plan_id=? AND notification_type='WORK_ORDER' AND deleted=0
                  AND work_order_id IN (""" + placeholders + ")", args.toArray());

        for (Map<String, Object> order : openOrders) {
            notifyMaintenancePlanWorkOrder(
                    planId,
                    nullableLong(order.get("work_order_id")),
                    text(order.get("work_order_no"), "--"),
                    notificationDateTime(order.get("scheduled_for")));
        }
    }

    @Transactional
    public void archiveMaintenancePlanNotifications(Long planId) {
        jdbcTemplate.update("UPDATE maintenance_plan_notifications SET deleted=1 WHERE plan_id=?", planId);
    }

    private List<Map<String, Object>> listMaintenancePlanNotifications(Long userId, String requestedStatus) {
        String statusClause = requestedStatus == null ? "" : "READ".equals(requestedStatus)
                ? " AND n.status IN ('READ','HANDLED')" : " AND n.status NOT IN ('READ','HANDLED')";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT n.*, p.plan_name, d.device_name
                FROM maintenance_plan_notifications n
                JOIN preventive_maintenance_plans p ON p.id=n.plan_id
                JOIN devices d ON d.id=p.device_id
                WHERE n.user_id=? AND n.deleted=0
                """ + statusClause + " ORDER BY n.created_at DESC LIMIT 100", userId);
        return rows.stream().map(this::maintenancePlanNotificationRow).toList();
    }

    private Map<String, Object> markMaintenancePlanNotificationRead(String notificationId) {
        Long notificationIdValue = parseId(notificationId.substring(MAINTENANCE_PLAN_PREFIX.length()), "通知不存在");
        AuthPrincipal principal = UserContextHolder.get();
        int updated = jdbcTemplate.update("""
                UPDATE maintenance_plan_notifications
                SET status='READ', read_at=NOW()
                WHERE id=? AND user_id=? AND deleted=0
                """, notificationIdValue, principal.userId());
        if (updated == 0) throw new BusinessException("通知不存在");
        return maintenancePlanNotificationRow(jdbcTemplate.queryForMap("""
                SELECT n.*, p.plan_name, d.device_name
                FROM maintenance_plan_notifications n
                JOIN preventive_maintenance_plans p ON p.id=n.plan_id
                JOIN devices d ON d.id=p.device_id
                WHERE n.id=? AND n.user_id=? AND n.deleted=0
                """, notificationIdValue, principal.userId()));
    }

    private Map<String, Object> maintenancePlanNotificationRow(Map<String, Object> item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", MAINTENANCE_PLAN_PREFIX + item.get("id"));
        row.put("maintenancePlanNotificationId", item.get("id"));
        row.put("planId", item.get("plan_id"));
        row.put("workOrderId", item.get("work_order_id"));
        row.put("planName", item.get("plan_name"));
        row.put("deviceName", item.get("device_name"));
        row.put("type", "MAINTENANCE_PLAN");
        row.put("category", "MAINTENANCE");
        row.put("notificationType", item.get("notification_type"));
        row.put("assignmentType", item.get("assignment_type"));
        row.put("title", item.get("title"));
        row.put("message", item.get("message"));
        row.put("severity", item.get("severity"));
        row.put("status", item.get("status"));
        row.put("createdAt", item.get("created_at"));
        row.put("updatedAt", item.get("updated_at"));
        row.put("readAt", item.get("read_at"));
        Object workOrderId = item.get("work_order_id");
        row.put("actionPath", workOrderId == null ? "/user/tasks" : "/user/workorder-detail?id=" + workOrderId);
        return row;
    }

    private List<Long> maintenancePlanRecipients(String assignmentType, Long assigneeUserId, Long assigneeTeamId) {
        if ("USER".equals(assignmentType) && assigneeUserId != null) {
            return jdbcTemplate.query("""
                    SELECT id FROM users WHERE id=? AND status=1 AND deleted=0
                    """, (rs, rowNum) -> rs.getLong(1), assigneeUserId);
        }
        if ("TEAM".equals(assignmentType) && assigneeTeamId != null) {
            return jdbcTemplate.query("""
                    SELECT id FROM users WHERE team_id=? AND status=1 AND deleted=0 ORDER BY id
                    """, (rs, rowNum) -> rs.getLong(1), assigneeTeamId);
        }
        return List.of();
    }

    private void archivePlanNotificationsForOtherRecipients(Long planId, List<Long> recipients) {
        if (recipients.isEmpty()) {
            jdbcTemplate.update("UPDATE maintenance_plan_notifications SET deleted=1 WHERE plan_id=? AND deleted=0", planId);
            return;
        }
        String placeholders = String.join(",", recipients.stream().map(item -> "?").toList());
        List<Object> args = new ArrayList<>();
        args.add(planId);
        args.addAll(recipients);
        jdbcTemplate.update("UPDATE maintenance_plan_notifications SET deleted=1 WHERE plan_id=? AND user_id NOT IN (" + placeholders + ") AND deleted=0", args.toArray());
    }

    private String normalizeAssignmentType(Object raw, Object assigneeUserId, Object assigneeTeamId) {
        String value = text(raw).toUpperCase(Locale.ROOT);
        if (Set.of("USER", "TEAM", "NONE").contains(value)) return value;
        if (nullableLong(assigneeUserId) != null) return "USER";
        if (nullableLong(assigneeTeamId) != null) return "TEAM";
        return "NONE";
    }

    private String prioritySeverity(Object value) {
        String priority = text(value).toUpperCase(Locale.ROOT);
        if (priority.contains("URGENT") || priority.contains("HIGH") || priority.contains("高") || priority.contains("紧")) return "HIGH";
        if (priority.contains("LOW") || priority.contains("低")) return "LOW";
        return "MEDIUM";
    }

    private String formatDateTime(Object value) {
        if (value == null) return "待定";
        return String.valueOf(value).replace('T', ' ');
    }

    private Long nullableLong(Object value) {
        if (value == null || String.valueOf(value).isBlank()) return null;
        if (value instanceof Number number) return number.longValue();
        try {
            return Long.valueOf(String.valueOf(value).strip());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private LocalDateTime notificationDateTime(Object value) {
        if (value instanceof LocalDateTime localDateTime) return localDateTime;
        String raw = text(value).replace(' ', 'T');
        if (raw.isBlank()) return null;
        try {
            return LocalDateTime.parse(raw);
        } catch (DateTimeParseException ignored) {
            return null;
        }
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
        return principal.roles().contains(RoleCodes.ADMINISTRATOR);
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

    private String text(Object value, String fallback) {
        String result = text(value);
        return result.isBlank() ? fallback : result;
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
