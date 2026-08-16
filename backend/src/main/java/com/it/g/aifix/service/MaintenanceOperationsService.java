package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.domain.WorkOrderStatus;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.entity.User;
import com.it.g.aifix.entity.WorkOrder;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.mapper.UserMapper;
import com.it.g.aifix.mapper.WorkOrderMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class MaintenanceOperationsService {

    private static final DateTimeFormatter NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final JdbcTemplate jdbcTemplate;
    private final WorkOrderMapper workOrderMapper;
    private final DeviceMapper deviceMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    @Autowired
    public MaintenanceOperationsService(JdbcTemplate jdbcTemplate, WorkOrderMapper workOrderMapper,
                                         DeviceMapper deviceMapper, UserMapper userMapper, ObjectMapper objectMapper,
                                         NotificationService notificationService) {
        this.jdbcTemplate = jdbcTemplate;
        this.workOrderMapper = workOrderMapper;
        this.deviceMapper = deviceMapper;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
    }

    public MaintenanceOperationsService(JdbcTemplate jdbcTemplate, WorkOrderMapper workOrderMapper,
                                         DeviceMapper deviceMapper, UserMapper userMapper, ObjectMapper objectMapper) {
        this(jdbcTemplate, workOrderMapper, deviceMapper, userMapper, objectMapper, null);
    }

    @Transactional
    public Map<String, Object> createSafetyPermit(Map<String, Object> body) {
        WorkOrder order = requireOrder(required(body, "workOrderId", "工单不能为空"));
        ensureCanUseOrder(order, "只能为分派给自己的工单创建安全作业许可证");
        if (List.of("已关闭", "已完成").contains(order.getStatus())) {
            throw BusinessException.badRequest("已闭环工单不能创建安全作业许可证");
        }
        AuthPrincipal principal = UserContextHolder.get();
        Integer active = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM safety_permits
                WHERE work_order_id=? AND deleted=0 AND permit_status IN ('DRAFT','PENDING_REVIEW','APPROVED')
                """, Integer.class, order.getId());
        if (active != null && active > 0) {
            throw BusinessException.badRequest("该工单已有未关闭的安全作业许可证");
        }
        String permitNo = "SP-" + LocalDateTime.now().format(NO_TIME) + "-" + suffix();
        jdbcTemplate.update("""
                INSERT INTO safety_permits
                (permit_no, work_order_id, work_order_no, device_id, operator_id, permit_status, risk_level,
                 energy_isolated, lockout_tagout, zero_energy_verified, ppe_confirmed, isolation_point,
                 lock_tag_no, operator_signature, evidence_json, notes)
                VALUES (?, ?, ?, ?, ?, 'DRAFT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, permitNo, order.getId(), order.getWorkOrderNo(), order.getDeviceId(), principal.userId(),
                text(body.get("riskLevel"), "MEDIUM").toUpperCase(Locale.ROOT), bool(body.get("energyIsolated")),
                bool(body.get("lockoutTagout")), bool(body.get("zeroEnergyVerified")), bool(body.get("ppeConfirmed")),
                text(body.get("isolationPoint"), ""), text(body.get("lockTagNo"), ""),
                text(body.get("operatorSignature"), ""), json(body.get("evidences")), text(body.get("notes"), ""));
        return safetyPermitByNo(permitNo);
    }

    @Transactional
    public Map<String, Object> updateSafetyPermit(Long id, Map<String, Object> body) {
        Map<String, Object> permit = safetyPermit(id);
        ensurePermitOwnerOrAdmin(permit);
        String status = text(permit.get("permit_status"), "");
        if (!List.of("DRAFT", "REJECTED").contains(status)) {
            throw BusinessException.badRequest("只有草稿或已驳回许可证可以修改");
        }
        jdbcTemplate.update("""
                UPDATE safety_permits SET permit_status='DRAFT', risk_level=?, energy_isolated=?, lockout_tagout=?,
                zero_energy_verified=?, ppe_confirmed=?, isolation_point=?, lock_tag_no=?, operator_signature=?,
                evidence_json=?, notes=?, rejected_at=NULL, reject_reason=NULL WHERE id=? AND deleted=0
                """, text(first(body, "riskLevel", permit.get("risk_level")), "MEDIUM").toUpperCase(Locale.ROOT),
                bool(first(body, "energyIsolated", permit.get("energy_isolated"))),
                bool(first(body, "lockoutTagout", permit.get("lockout_tagout"))),
                bool(first(body, "zeroEnergyVerified", permit.get("zero_energy_verified"))),
                bool(first(body, "ppeConfirmed", permit.get("ppe_confirmed"))),
                text(first(body, "isolationPoint", permit.get("isolation_point")), ""),
                text(first(body, "lockTagNo", permit.get("lock_tag_no")), ""),
                text(first(body, "operatorSignature", permit.get("operator_signature")), ""),
                body != null && body.containsKey("evidences") ? json(body.get("evidences")) : text(permit.get("evidence_json"), "[]"),
                text(first(body, "notes", permit.get("notes")), ""), id);
        return safetyPermit(id);
    }

    public List<Map<String, Object>> safetyPermits(String status, String workOrderId) {
        StringBuilder sql = new StringBuilder("""
                SELECT p.*, u.real_name AS operatorName, r.real_name AS reviewerName,
                       w.title AS workOrderTitle, w.assigned_user_id, d.device_name AS deviceName
                FROM safety_permits p
                LEFT JOIN users u ON u.id = p.operator_id
                LEFT JOIN users r ON r.id = p.reviewer_id
                LEFT JOIN work_order w ON w.id = p.work_order_id
                LEFT JOIN devices d ON d.id = p.device_id
                WHERE p.deleted = 0
                """);
        List<Object> args = new ArrayList<>();
        AuthPrincipal principal = UserContextHolder.get();
        if (!isAdministratorOrReviewer(principal)) {
            sql.append(" AND (p.operator_id = ? OR w.assigned_user_id = ?)");
            args.add(principal.userId());
            args.add(principal.userId());
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND p.permit_status = ?");
            args.add(status.strip().toUpperCase(Locale.ROOT));
        }
        if (workOrderId != null && !workOrderId.isBlank()) {
            WorkOrder order = requireOrder(workOrderId);
            sql.append(" AND p.work_order_id = ?");
            args.add(order.getId());
        }
        sql.append(" ORDER BY p.created_at DESC");
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    public Map<String, Object> safetyPermit(Long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT p.*, u.real_name AS operatorName, r.real_name AS reviewerName,
                       w.title AS workOrderTitle, w.assigned_user_id, d.device_name AS deviceName
                FROM safety_permits p
                LEFT JOIN users u ON u.id = p.operator_id
                LEFT JOIN users r ON r.id = p.reviewer_id
                LEFT JOIN work_order w ON w.id = p.work_order_id
                LEFT JOIN devices d ON d.id = p.device_id
                WHERE p.id = ? AND p.deleted = 0
                """, id);
        if (rows.isEmpty()) throw new BusinessException(404, "安全作业许可证不存在");
        Map<String, Object> permit = rows.get(0);
        ensureCanViewPermit(permit);
        return permit;
    }

    @Transactional
    public Map<String, Object> submitSafetyPermit(Long id, Map<String, Object> body) {
        Map<String, Object> permit = safetyPermit(id);
        ensurePermitOwnerOrAdmin(permit);
        if (!"DRAFT".equals(text(permit.get("permit_status"), ""))) {
            throw BusinessException.badRequest("只有草稿许可证可以提交");
        }
        int energy = bool(first(body, "energyIsolated", permit.get("energy_isolated")));
        int loto = bool(first(body, "lockoutTagout", permit.get("lockout_tagout")));
        int zero = bool(first(body, "zeroEnergyVerified", permit.get("zero_energy_verified")));
        int ppe = bool(first(body, "ppeConfirmed", permit.get("ppe_confirmed")));
        String signature = text(first(body, "operatorSignature", permit.get("operator_signature")), "");
        String evidenceJson = body != null && body.containsKey("evidences") ? json(body.get("evidences")) : text(permit.get("evidence_json"), "[]");
        String riskLevel = text(first(body, "riskLevel", permit.get("risk_level")), "MEDIUM").toUpperCase(Locale.ROOT);
        String isolationPoint = text(first(body, "isolationPoint", permit.get("isolation_point")), "");
        String lockTagNo = text(first(body, "lockTagNo", permit.get("lock_tag_no")), "");
        if (energy == 0 || loto == 0 || zero == 0 || ppe == 0) {
            throw BusinessException.badRequest("停机断电、挂牌上锁、零能量验证和PPE确认必须全部完成");
        }
        if (signature.isBlank()) throw BusinessException.badRequest("提交许可证前必须填写操作人签名");
        if ("[]".equals(evidenceJson) || evidenceJson.isBlank()) throw BusinessException.badRequest("提交许可证前必须上传或登记现场证据");
        if ("HIGH".equals(riskLevel) && (isolationPoint.isBlank() || lockTagNo.isBlank())) {
            throw BusinessException.badRequest("高风险作业必须填写能源隔离点和挂牌锁具编号");
        }
        jdbcTemplate.update("""
                UPDATE safety_permits SET permit_status='PENDING_REVIEW', energy_isolated=?, lockout_tagout=?,
                zero_energy_verified=?, ppe_confirmed=?, isolation_point=?, lock_tag_no=?, operator_signature=?,
                evidence_json=?, notes=?, risk_level=?, submitted_at=NOW() WHERE id=? AND deleted=0
                """, energy, loto, zero, ppe, isolationPoint, lockTagNo, signature, evidenceJson,
                text(body == null ? null : body.get("notes"), text(permit.get("notes"), "")), riskLevel, id);
        return safetyPermit(id);
    }

    @Transactional
    public Map<String, Object> approveSafetyPermit(Long id, Map<String, Object> body) {
        Map<String, Object> permit = safetyPermit(id);
        if (!"PENDING_REVIEW".equals(text(permit.get("permit_status"), ""))) {
            throw BusinessException.badRequest("许可证当前不是待复核状态");
        }
        AuthPrincipal reviewer = UserContextHolder.get();
        if (reviewer.userId().equals(((Number) permit.get("operator_id")).longValue())) {
            throw BusinessException.badRequest("复核人不能与操作人相同");
        }
        String signature = required(body, "reviewerSignature", "复核人签名不能为空");
        jdbcTemplate.update("""
                UPDATE safety_permits SET permit_status='APPROVED', reviewer_id=?, reviewer_signature=?,
                approved_at=NOW(), notes=? WHERE id=? AND deleted=0
                """, reviewer.userId(), signature, text(body.get("notes"), text(permit.get("notes"), "")), id);
        return safetyPermit(id);
    }

    @Transactional
    public Map<String, Object> rejectSafetyPermit(Long id, Map<String, Object> body) {
        Map<String, Object> permit = safetyPermit(id);
        if (!"PENDING_REVIEW".equals(text(permit.get("permit_status"), ""))) {
            throw BusinessException.badRequest("许可证当前不是待复核状态");
        }
        AuthPrincipal reviewer = UserContextHolder.get();
        if (reviewer.userId().equals(((Number) permit.get("operator_id")).longValue())) {
            throw BusinessException.badRequest("复核人不能与操作人相同");
        }
        String reason = required(body, "reason", "驳回原因不能为空");
        jdbcTemplate.update("""
                UPDATE safety_permits SET permit_status='REJECTED', reviewer_id=?, rejected_at=NOW(),
                reject_reason=?, reviewer_signature=?, notes=? WHERE id=? AND deleted=0
                """, reviewer.userId(), reason, text(body.get("reviewerSignature"), ""),
                text(body.get("notes"), text(permit.get("notes"), "")), id);
        return safetyPermit(id);
    }

    @Transactional
    public Map<String, Object> closeSafetyPermit(Long id, Map<String, Object> body) {
        Map<String, Object> permit = safetyPermit(id);
        ensurePermitOwnerOrAdmin(permit);
        if (!"APPROVED".equals(text(permit.get("permit_status"), ""))) {
            throw BusinessException.badRequest("只有已批准许可证可以关闭");
        }
        jdbcTemplate.update("UPDATE safety_permits SET permit_status='CLOSED', closed_at=NOW(), notes=? WHERE id=?",
                text(body == null ? null : body.get("notes"), text(permit.get("notes"), "")), id);
        return safetyPermit(id);
    }

    @Transactional
    public Map<String, Object> assignWorkOrder(String id, Map<String, Object> body) {
        WorkOrder order = requireOrder(id);
        if (List.of("已关闭", "已完成").contains(order.getStatus())) {
            throw BusinessException.badRequest("已完成或已关闭工单不能再次分派");
        }
        Map<String, Object> request = body == null ? Map.of() : body;
        String assignmentType = text(request.get("assignmentType"), "").toUpperCase(Locale.ROOT);
        if (assignmentType.isBlank()) {
            assignmentType = nullableLong(request.get("assigneeUserId")) != null ? "USER"
                    : nullableLong(request.get("teamId")) != null ? "TEAM" : "";
        }
        if (!List.of("USER", "TEAM").contains(assignmentType)) {
            throw BusinessException.badRequest("请选择个人或整个班组作为责任对象");
        }

        Long previous = order.getAssignedUserId();
        boolean previouslyAssigned = previous != null || !text(order.getAssignedTeam(), "").isBlank();
        LocalDateTime plannedStartAt = dateTime(request.get("plannedStartAt"), order.getPlannedStartAt() == null ? LocalDateTime.now() : order.getPlannedStartAt());
        LocalDateTime dueAt = dateTime(request.get("dueAt"), defaultDue(order.getPriority()));
        if (dueAt != null && plannedStartAt != null && dueAt.isBefore(plannedStartAt)) {
            throw BusinessException.badRequest("SLA截止时间不能早于计划开始时间");
        }

        if ("TEAM".equals(assignmentType)) {
            Long teamId = nullableLong(request.get("teamId"));
            validateActiveTeam(teamId);
            validateTeamHasActiveMembers(teamId);
            String assignedTeam = text(request.get("assignedTeam"), teamNameById(teamId));
            if (assignedTeam.isBlank()) {
                throw BusinessException.badRequest("所选班组信息不完整，请重新选择");
            }
            order.setAssignedUserId(null);
            order.setAssignedTeam(assignedTeam);
            order.setPlannedStartAt(plannedStartAt);
            order.setDueAt(dueAt);
            order.setAcceptedAt(null);
            order.setStatus("待接单");
            workOrderMapper.updateById(order);
            String comment = text(request.get("comment"), "");
            String teamComment = "责任班组：" + assignedTeam + (comment.isBlank() ? "" : "；" + comment);
            assignmentEvent(order.getId(), previouslyAssigned ? "TRANSFER" : "ASSIGN", previous, null, teamComment);
            return orderView(order);
        }

        Long assigneeId = longValue(request.get("assigneeUserId"), "责任人用户ID不能为空");
        User assignee = userMapper.selectById(assigneeId);
        if (assignee == null || Integer.valueOf(1).equals(assignee.getDeleted()) || !Integer.valueOf(1).equals(assignee.getStatus())) {
            throw BusinessException.badRequest("责任人不存在或未启用");
        }
        if (assignee.getTeamId() == null) {
            throw BusinessException.badRequest("责任人尚未加入维修班组，请先完成班组设置");
        }
        order.setAssignedUserId(assigneeId);
        String assignedTeam = text(request.get("assignedTeam"), assignee.getGroupName());
        if (assignedTeam.isBlank()) throw BusinessException.badRequest("责任人所属班组信息不完整，请重新设置班组");
        if (assignee.getGroupName() != null && !assignee.getGroupName().isBlank()
                && request.containsKey("assignedTeam") && !assignedTeam.equals(assignee.getGroupName())) {
            throw BusinessException.badRequest("责任人与所选班组不一致，请重新选择");
        }
        order.setAssignedTeam(assignedTeam);
        order.setPlannedStartAt(plannedStartAt);
        order.setDueAt(dueAt);
        order.setAcceptedAt(null);
        order.setStatus("待接单");
        workOrderMapper.updateById(order);
        assignmentEvent(order.getId(), previouslyAssigned ? "TRANSFER" : "ASSIGN", previous, assigneeId, text(request.get("comment"), ""));
        return orderView(order);
    }

    @Transactional
    public Map<String, Object> acceptWorkOrder(String id) {
        WorkOrder order = requireOrder(id);
        if (List.of("已关闭", "已完成", "已暂停").contains(order.getStatus())) {
            throw BusinessException.badRequest("工单当前状态不允许接单");
        }
        Long currentUserId = UserContextHolder.get().userId();
        User assignee = validateAssignee(currentUserId);
        boolean personalAssignment = order.getAssignedUserId() != null;
        boolean teamAssignment = !personalAssignment && sameTeam(order, assignee);
        if ((personalAssignment && !order.getAssignedUserId().equals(currentUserId)) || (!personalAssignment && !teamAssignment)) {
            throw BusinessException.forbidden("只有计划负责人或所属班组成员可以接单");
        }
        if (order.getAcceptedAt() != null) {
            repairAcceptedOrderState(order);
            return orderView(order);
        }
        order.setAssignedUserId(currentUserId);
        order.setAcceptedAt(LocalDateTime.now());
        order.setAssignedTeam(text(assignee.getGroupName(), order.getAssignedTeam()));
        order.setStatus("处理中");
        workOrderMapper.updateById(order);
        markDeviceUnderMaintenance(order.getDeviceId());
        assignmentEvent(order.getId(), "ACCEPT", currentUserId, currentUserId, "责任人接单");
        return orderView(order);
    }

    @Transactional
    public Map<String, Object> pauseWorkOrder(String id, Map<String, Object> body) {
        WorkOrder order = requireOrder(id);
        ensureAssigneeOrAdmin(order);
        repairAcceptedOrderState(order);
        if (order.getAcceptedAt() == null || !"处理中".equals(order.getStatus())) {
            throw BusinessException.badRequest("只有已接单且正在处理的工单可以暂停");
        }
        String reason = required(body, "reason", "暂停原因不能为空");
        order.setPausedAt(LocalDateTime.now());
        order.setPauseReason(reason);
        order.setStatus("已暂停");
        workOrderMapper.updateById(order);
        assignmentEvent(order.getId(), "PAUSE", order.getAssignedUserId(), order.getAssignedUserId(), reason);
        return orderView(order);
    }

    @Transactional
    public Map<String, Object> resumeWorkOrder(String id) {
        WorkOrder order = requireOrder(id);
        ensureAssigneeOrAdmin(order);
        if (!"已暂停".equals(order.getStatus())) throw BusinessException.badRequest("工单当前不是暂停状态");
        order.setPausedAt(null);
        order.setPauseReason(null);
        order.setStatus(order.getAcceptedAt() == null ? "待接单" : "处理中");
        workOrderMapper.updateById(order);
        assignmentEvent(order.getId(), "RESUME", order.getAssignedUserId(), order.getAssignedUserId(), "恢复处理");
        return orderView(order);
    }

    public List<Map<String, Object>> assignmentHistory(String id) {
        WorkOrder order = requireOrder(id);
        ensureAssigneeOrAdmin(order);
        return jdbcTemplate.queryForList("""
                SELECT e.id, e.action, e.comment, e.created_at AS createdAt, e.actor_type AS actorType,
                       fu.real_name AS fromUserName, tu.real_name AS toUserName,
                       COALESCE(au.real_name, CASE WHEN e.actor_type='SYSTEM' THEN '系统自动任务' ELSE '未知用户' END) AS actorName
                FROM work_order_assignment_events e
                LEFT JOIN users fu ON fu.id=e.from_user_id
                LEFT JOIN users tu ON tu.id=e.to_user_id
                LEFT JOIN users au ON au.id=e.actor_user_id
                WHERE e.work_order_id=? ORDER BY e.created_at ASC
                """, order.getId());
    }

    @Transactional
    public Map<String, Object> saveMaintenanceEvent(String id, Map<String, Object> body) {
        WorkOrder order = requireOrder(id);
        ensureAssigneeOrAdmin(order);
        repairAcceptedOrderState(order);
        if (order.getDeviceId() == null) throw BusinessException.badRequest("工单未关联设备，不能形成可靠性记录");
        if (order.getAcceptedAt() == null || !"处理中".equals(order.getStatus())) {
            throw BusinessException.badRequest("维修人员必须先接单并保持处理中状态，才能提交维修结果");
        }
        ensureNoActivePermitBeforeResult(order.getId());
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime downtimeStart = dateTime(body.get("downtimeStartedAt"),
                order.getSubmitTime() == null ? now : order.getSubmitTime());
        LocalDateTime repairStart = dateTime(body.get("repairStartedAt"), order.getAcceptedAt() == null ? downtimeStart : order.getAcceptedAt());
        LocalDateTime defaultRestoredAt = latest(now, downtimeStart, repairStart);
        LocalDateTime restoredAt = dateTime(body.get("restoredAt"), order.getFinishTime() == null ? defaultRestoredAt : order.getFinishTime());
        LocalDateTime repairCompleted = dateTime(body.get("repairCompletedAt"), restoredAt);
        if (restoredAt.isBefore(downtimeStart) || repairCompleted.isBefore(repairStart)) {
            throw BusinessException.badRequest("恢复时间或维修完成时间不能早于开始时间");
        }
        long downtimeMinutes = Duration.between(downtimeStart, restoredAt).toMinutes();
        long repairMinutes = Duration.between(repairStart, repairCompleted).toMinutes();
        String effectiveness = text(body.get("effectiveness"), "RESOLVED").toUpperCase(Locale.ROOT);
        if (!List.of("RESOLVED", "PARTIAL", "MONITORING", "FAILED").contains(effectiveness)) {
            throw BusinessException.badRequest("处理效果必须为 RESOLVED/PARTIAL/MONITORING/FAILED");
        }
        String rootCauseCode = text(body.get("rootCauseCode"), "");
        String repairActionCode = text(body.get("repairActionCode"), "");
        String spareParts = text(body.get("spareParts"), "");
        BigDecimal cost = body.get("cost") == null ? BigDecimal.ZERO
                : new BigDecimal(String.valueOf(body.get("cost"))).max(BigDecimal.ZERO);
        boolean requiresFollowup = bool(body.get("requiresFollowup")) == 1;
        int requiresFollowupFlag = bool(body.get("requiresFollowup"));
        jdbcTemplate.update("""
                INSERT INTO maintenance_events
                (work_order_id, device_id, failure_mode, failure_component, root_cause, root_cause_code,
                 repair_action, repair_action_code, spare_parts, cost, requires_followup,
                 downtime_started_at, restored_at, repair_started_at, repair_completed_at,
                 downtime_minutes, repair_minutes, repeat_failure, effectiveness, created_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE failure_mode=VALUES(failure_mode), failure_component=VALUES(failure_component),
                root_cause=VALUES(root_cause), root_cause_code=VALUES(root_cause_code),
                repair_action=VALUES(repair_action), repair_action_code=VALUES(repair_action_code),
                spare_parts=VALUES(spare_parts), cost=VALUES(cost), requires_followup=VALUES(requires_followup),
                downtime_started_at=VALUES(downtime_started_at), restored_at=VALUES(restored_at),
                repair_started_at=VALUES(repair_started_at), repair_completed_at=VALUES(repair_completed_at),
                downtime_minutes=VALUES(downtime_minutes), repair_minutes=VALUES(repair_minutes),
                repeat_failure=VALUES(repeat_failure), effectiveness=VALUES(effectiveness), updated_at=NOW()
                """, order.getId(), order.getDeviceId(), required(body, "failureMode", "故障模式不能为空"),
                text(body.get("failureComponent"), ""), text(body.get("rootCause"), order.getManualFaultCause()),
                rootCauseCode,
                required(body, "repairAction", "维修动作不能为空"), repairActionCode, spareParts, cost, requiresFollowupFlag,
                Timestamp.valueOf(downtimeStart), Timestamp.valueOf(restoredAt),
                Timestamp.valueOf(repairStart), Timestamp.valueOf(repairCompleted), downtimeMinutes, repairMinutes,
                bool(body.get("repeatFailure")), effectiveness,
                UserContextHolder.get().userId());
        // 维修历史未人工确认时默认不自动提交工单（submitForConfirmation 缺省为 0），
        // 只有用户显式"确认归档并提交验收"才流转到待确认。
        boolean submitForConfirmation = bool(first(body, "submitForConfirmation", 0)) == 1;
        order.setRecord(text(body.get("record"), text(body.get("repairAction"), order.getRecord())));
        order.setFinalResult(text(body.get("finalResult"), text(body.get("repairAction"), order.getFinalResult())));
        if (submitForConfirmation) order.setStatus("待确认");
        workOrderMapper.updateById(order);
        markDeviceUnderMaintenance(order.getDeviceId());
        Map<String, Object> result = new LinkedHashMap<>(reliability(order.getDeviceId()));
        result.put("workOrder", orderView(order));
        return result;
    }

    public Map<String, Object> reliability(Long deviceId) {
        requireDevice(deviceId);
        List<Map<String, Object>> events = jdbcTemplate.queryForList("""
                SELECT e.*, w.work_order_no AS workOrderNo, w.title AS workOrderTitle
                FROM maintenance_events e JOIN work_order w ON w.id=e.work_order_id
                WHERE e.device_id=? ORDER BY COALESCE(e.restored_at,e.created_at) DESC
                """, deviceId);
        long count = events.size();
        double mttr = events.stream().mapToLong(row -> number(row.get("repair_minutes"))).average().orElse(0);
        long downtime = events.stream().mapToLong(row -> number(row.get("downtime_minutes"))).sum();
        long repeat = events.stream().filter(row -> number(row.get("repeat_failure")) == 1).count();
        double mtbf = mtbfHours(events);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deviceId", deviceId);
        result.put("failureCount", count);
        result.put("mttrMinutes", Math.round(mttr));
        result.put("mtbfHours", Math.round(mtbf * 10.0) / 10.0);
        result.put("downtimeMinutes", downtime);
        result.put("repeatFailureRate", count == 0 ? 0 : Math.round(repeat * 1000.0 / count) / 10.0);
        result.put("events", events);
        return result;
    }

    public Map<String, Object> reliabilityOverview() {
        List<Map<String, Object>> byDevice = jdbcTemplate.queryForList("""
                SELECT d.id AS deviceId, d.device_code AS deviceCode, d.device_name AS deviceName,
                       COUNT(e.id) AS failureCount, COALESCE(AVG(e.repair_minutes),0) AS mttrMinutes,
                       COALESCE(SUM(e.downtime_minutes),0) AS downtimeMinutes,
                       COALESCE(SUM(e.repeat_failure),0) AS repeatFailures
                FROM devices d LEFT JOIN maintenance_events e ON e.device_id=d.id
                WHERE d.deleted=0 GROUP BY d.id,d.device_code,d.device_name ORDER BY downtimeMinutes DESC
                """);
        long totalFailures = 0;
        long totalDowntime = 0;
        long totalRepairMinutes = 0;
        long totalRepeatFailures = 0;
        for (Map<String, Object> row : byDevice) {
            Long deviceId = ((Number) row.get("deviceId")).longValue();
            List<Map<String, Object>> events = jdbcTemplate.queryForList("""
                    SELECT restored_at, repair_minutes, downtime_minutes, repeat_failure
                    FROM maintenance_events WHERE device_id=? ORDER BY restored_at
                    """, deviceId);
            long failureCount = events.size();
            long downtime = events.stream().mapToLong(event -> number(event.get("downtime_minutes"))).sum();
            long repairs = events.stream().mapToLong(event -> number(event.get("repair_minutes"))).sum();
            long repeats = events.stream().filter(event -> number(event.get("repeat_failure")) == 1).count();
            row.put("mtbfHours", Math.round(mtbfHours(events) * 10.0) / 10.0);
            row.put("repeatFailureRate", failureCount == 0 ? 0 : Math.round(repeats * 1000.0 / failureCount) / 10.0);
            totalFailures += failureCount;
            totalDowntime += downtime;
            totalRepairMinutes += repairs;
            totalRepeatFailures += repeats;
        }
        List<Map<String, Object>> modes = jdbcTemplate.queryForList("""
                SELECT failure_mode AS failureMode, failure_component AS failureComponent,
                       COUNT(*) AS count, COALESCE(AVG(repair_minutes),0) AS averageRepairMinutes,
                       COALESCE(SUM(downtime_minutes),0) AS downtimeMinutes
                FROM maintenance_events GROUP BY failure_mode, failure_component ORDER BY count DESC, downtimeMinutes DESC LIMIT 10
                """);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("failureCount", totalFailures);
        summary.put("downtimeMinutes", totalDowntime);
        summary.put("mttrMinutes", totalFailures == 0 ? 0 : Math.round(totalRepairMinutes * 1.0 / totalFailures));
        summary.put("repeatFailureRate", totalFailures == 0 ? 0 : Math.round(totalRepeatFailures * 1000.0 / totalFailures) / 10.0);
        return Map.of("summary", summary, "devices", byDevice, "failureModes", modes);
    }

    @Transactional
    public Map<String, Object> createSparePart(Map<String, Object> body) {
        String code = required(body, "partCode", "备件编码不能为空");
        Integer exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM spare_parts WHERE part_code=? AND deleted=0", Integer.class, code);
        if (exists != null && exists > 0) throw BusinessException.badRequest("备件编码已存在");
        jdbcTemplate.update("""
                INSERT INTO spare_parts
                (part_code, part_name, specification, manufacturer, unit, stock_quantity, safety_stock, storage_location)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, code, required(body, "partName", "备件名称不能为空"), text(body.get("specification"), ""),
                text(body.get("manufacturer"), ""), text(body.get("unit"), "件"),
                decimal(body.get("stockQuantity"), BigDecimal.ZERO), decimal(body.get("safetyStock"), BigDecimal.ZERO),
                text(body.get("storageLocation"), ""));
        return jdbcTemplate.queryForMap("SELECT * FROM spare_parts WHERE part_code=? AND deleted=0", code);
    }

    public List<Map<String, Object>> spareParts(String keyword, Boolean lowStockOnly) {
        StringBuilder sql = new StringBuilder("SELECT * FROM spare_parts WHERE deleted=0");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (part_code LIKE ? OR part_name LIKE ? OR specification LIKE ?)");
            String pattern = "%" + keyword.strip() + "%";
            args.add(pattern); args.add(pattern); args.add(pattern);
        }
        if (Boolean.TRUE.equals(lowStockOnly)) sql.append(" AND stock_quantity<=safety_stock");
        sql.append(" ORDER BY (stock_quantity<=safety_stock) DESC, part_code");
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    @Transactional
    public Map<String, Object> updateSparePart(Long partId, Map<String, Object> body) {
        Map<String, Object> part = requireSparePart(partId, false);
        BigDecimal safetyStock = decimal(first(body, "safetyStock", part.get("safety_stock")), BigDecimal.ZERO);
        if (safetyStock.compareTo(BigDecimal.ZERO) < 0) throw BusinessException.badRequest("安全库存不能小于0");
        String status = text(first(body, "partStatus", part.get("part_status")), "ACTIVE").toUpperCase(Locale.ROOT);
        if (!List.of("ACTIVE", "DISABLED").contains(status)) throw BusinessException.badRequest("备件状态必须为 ACTIVE 或 DISABLED");
        jdbcTemplate.update("""
                UPDATE spare_parts SET part_name=?, specification=?, manufacturer=?, unit=?, safety_stock=?,
                storage_location=?, part_status=? WHERE id=? AND deleted=0
                """, text(first(body, "partName", part.get("part_name")), ""),
                text(first(body, "specification", part.get("specification")), ""),
                text(first(body, "manufacturer", part.get("manufacturer")), ""),
                text(first(body, "unit", part.get("unit")), "件"), safetyStock,
                text(first(body, "storageLocation", part.get("storage_location")), ""), status, partId);
        return requireSparePart(partId, false);
    }

    @Transactional
    public void deleteSparePart(Long partId) {
        requireSparePart(partId, false);
        Integer referenced = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM device_bom WHERE deleted=0 AND (spare_part_id=? OR substitute_part_id=?)
                """, Integer.class, partId, partId);
        if (referenced != null && referenced > 0) throw BusinessException.badRequest("该备件仍被设备BOM引用，不能删除");
        jdbcTemplate.update("UPDATE spare_parts SET deleted=1, part_status='DISABLED' WHERE id=?", partId);
    }

    @Transactional
    public Map<String, Object> inventoryTransaction(Long partId, Map<String, Object> body) {
        Map<String, Object> part = requireSparePart(partId, true);
        if (!"ACTIVE".equals(text(part.get("part_status"), "ACTIVE"))) throw BusinessException.badRequest("备件已停用，不能执行库存操作");
        String type = required(body, "transactionType", "出入库类型不能为空").toUpperCase(Locale.ROOT);
        if (!List.of("IN", "OUT", "RETURN", "ADJUST").contains(type)) throw BusinessException.badRequest("出入库类型必须为 IN/OUT/RETURN/ADJUST");
        AuthPrincipal principal = UserContextHolder.get();
        boolean manager = isAdministratorOrReviewer(principal);
        if (!manager && !List.of("OUT", "RETURN").contains(type)) {
            throw BusinessException.forbidden("维修人员只能执行工单领用或退库操作");
        }
        BigDecimal quantity = decimal(body.get("quantity"), null);
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) throw BusinessException.badRequest("数量必须大于0");
        BigDecimal before = decimal(part.get("stock_quantity"), BigDecimal.ZERO);
        BigDecimal after = "OUT".equals(type) ? before.subtract(quantity) : before.add(quantity);
        if ("ADJUST".equals(type)) after = quantity;
        if (after.compareTo(BigDecimal.ZERO) < 0) throw BusinessException.badRequest("库存不足，不能出库");
        Long workOrderId = null;
        WorkOrder workOrder = null;
        String orderValue = text(body.get("workOrderId"), "");
        if (!orderValue.isBlank()) {
            workOrder = requireOrder(orderValue);
            workOrderId = workOrder.getId();
        }
        if (List.of("OUT", "RETURN").contains(type) && workOrder == null) {
            throw BusinessException.badRequest("领用或退库必须关联活动工单");
        }
        if (!manager) {
            if (workOrder == null) throw BusinessException.badRequest("工单领用或退库必须关联本人活动工单");
            ensureCanUseOrder(workOrder, "只能为分派给自己的工单领用或退回备件");
            if (workOrder.getAcceptedAt() == null || List.of("已关闭", "已完成", "待接单", "待分派").contains(workOrder.getStatus())) {
                throw BusinessException.badRequest("只有已接单且未闭环的工单可以领用或退回备件");
            }
            if ("OUT".equals(type)) {
                if (workOrder.getDeviceId() == null) throw BusinessException.badRequest("工单未关联设备，不能领用设备备件");
                Integer bomMatched = jdbcTemplate.queryForObject("""
                        SELECT COUNT(*) FROM device_bom
                        WHERE device_id=? AND deleted=0 AND (spare_part_id=? OR substitute_part_id=?)
                        """, Integer.class, workOrder.getDeviceId(), partId, partId);
                if (bomMatched == null || bomMatched == 0) {
                    throw BusinessException.badRequest("该备件未配置在工单设备BOM中，请联系管理员确认适配关系");
                }
            }
        } else if (workOrder != null && List.of("已关闭", "已完成").contains(workOrder.getStatus())
                && List.of("OUT", "RETURN").contains(type)) {
            throw BusinessException.badRequest("已闭环工单不能继续领用或退回备件");
        }
        if ("RETURN".equals(type)) {
            BigDecimal outstanding = jdbcTemplate.queryForObject("""
                    SELECT COALESCE(SUM(CASE WHEN transaction_type='OUT' THEN quantity
                                             WHEN transaction_type='RETURN' THEN -quantity ELSE 0 END),0)
                    FROM inventory_transactions WHERE spare_part_id=? AND work_order_id=?
                    """, BigDecimal.class, partId, workOrderId);
            if (outstanding == null || outstanding.compareTo(quantity) < 0) {
                throw BusinessException.badRequest("退库数量不能超过该工单尚未退回的领用数量");
            }
        }
        jdbcTemplate.update("UPDATE spare_parts SET stock_quantity=? WHERE id=?", after, partId);
        jdbcTemplate.update("""
                INSERT INTO inventory_transactions
                (spare_part_id, work_order_id, transaction_type, quantity, before_quantity, after_quantity, operator_id, note)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, partId, workOrderId, type, quantity, before, after, UserContextHolder.get().userId(), text(body.get("note"), ""));
        Map<String, Object> result = new LinkedHashMap<>(part);
        result.put("stock_quantity", after);
        result.put("lowStock", after.compareTo(decimal(part.get("safety_stock"), BigDecimal.ZERO)) <= 0);
        return result;
    }

    public List<Map<String, Object>> inventoryTransactions(Long partId, Integer limit) {
        requireSparePart(partId, false);
        int safeLimit = limit == null ? 100 : Math.max(1, Math.min(limit, 500));
        AuthPrincipal principal = UserContextHolder.get();
        String scope = isAdministratorOrReviewer(principal)
                ? ""
                : " AND (t.operator_id=? OR w.assigned_user_id=?)";
        String sql = """
                SELECT t.id, t.transaction_type AS transactionType, t.quantity,
                       t.before_quantity AS beforeQuantity, t.after_quantity AS afterQuantity,
                       t.note, t.created_at AS createdAt, u.real_name AS operatorName,
                       w.work_order_no AS workOrderNo, w.title AS workOrderTitle
                FROM inventory_transactions t
                LEFT JOIN users u ON u.id=t.operator_id
                LEFT JOIN work_order w ON w.id=t.work_order_id
                WHERE t.spare_part_id=?%s ORDER BY t.created_at DESC LIMIT %d
                """.formatted(scope, safeLimit);
        return isAdministratorOrReviewer(principal)
                ? jdbcTemplate.queryForList(sql, partId)
                : jdbcTemplate.queryForList(sql, partId, principal.userId(), principal.userId());
    }

    @Transactional
    public Map<String, Object> addBom(Long deviceId, Map<String, Object> body) {
        requireDevice(deviceId);
        Long partId = longValue(body.get("sparePartId"), "备件ID不能为空");
        Long substituteId = nullableLong(body.get("substitutePartId"));
        requireSparePart(partId, false);
        if (substituteId != null) {
            requireSparePart(substituteId, false);
            if (substituteId.equals(partId)) throw BusinessException.badRequest("替代备件不能与主备件相同");
        }
        BigDecimal requiredQuantity = decimal(body.get("requiredQuantity"), BigDecimal.ONE);
        if (requiredQuantity.compareTo(BigDecimal.ZERO) <= 0) throw BusinessException.badRequest("BOM需求数量必须大于0");
        jdbcTemplate.update("""
                INSERT INTO device_bom (device_id, spare_part_id, required_quantity, substitute_part_id, note)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE required_quantity=VALUES(required_quantity),
                substitute_part_id=VALUES(substitute_part_id), note=VALUES(note), deleted=0
                """, deviceId, partId, requiredQuantity, substituteId, text(body.get("note"), ""));
        return Map.of("deviceId", deviceId, "items", deviceBom(deviceId));
    }

    public List<Map<String, Object>> deviceBom(Long deviceId) {
        requireDevice(deviceId);
        return jdbcTemplate.queryForList("""
                SELECT b.id, b.device_id AS deviceId, b.required_quantity AS requiredQuantity, b.note,
                       p.id AS sparePartId, p.part_code AS partCode, p.part_name AS partName,
                       p.specification, p.unit, p.stock_quantity AS stockQuantity, p.safety_stock AS safetyStock,
                       s.id AS substitutePartId, s.part_code AS substitutePartCode, s.part_name AS substitutePartName
                FROM device_bom b JOIN spare_parts p ON p.id=b.spare_part_id
                LEFT JOIN spare_parts s ON s.id=b.substitute_part_id
                WHERE b.device_id=? AND b.deleted=0 AND p.deleted=0 ORDER BY p.part_code
                """, deviceId);
    }

    @Transactional
    public void removeBom(Long deviceId, Long bomId) {
        requireDevice(deviceId);
        int updated = jdbcTemplate.update("UPDATE device_bom SET deleted=1 WHERE id=? AND device_id=? AND deleted=0", bomId, deviceId);
        if (updated == 0) throw new BusinessException(404, "设备BOM条目不存在");
    }

    @Transactional
    public Map<String, Object> createPreventivePlan(Map<String, Object> body) {
        Long deviceId = longValue(body.get("deviceId"), "设备ID不能为空");
        requireDevice(deviceId);
        int cycleDays = intValue(body.get("cycleDays"), "周期天数不能为空");
        if (cycleDays < 1 || cycleDays > 3650) throw BusinessException.badRequest("周期天数必须在1到3650之间");
        LocalDateTime nextRunAt = dateTime(body.get("nextRunAt"), LocalDateTime.now().plusDays(cycleDays));
        PlanAssignment assignment = resolvePlanAssignment(body, null);
        int autoCreateOrder = bool(first(body, "autoCreateOrder", 1));
        int enabled = bool(first(body, "enabled", 1));
        if (autoCreateOrder == 1 && enabled == 1 && assignment.isUnassigned()) {
            throw BusinessException.badRequest("启用自动生成工单时必须选择个人或班组负责人");
        }
        jdbcTemplate.update("""
                INSERT INTO preventive_maintenance_plans
                (device_id, plan_name, inspection_level, cycle_days, next_run_at, auto_create_order,
                 enabled, priority, assignee_user_id, assignment_type, assignee_team_id, instructions, created_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, deviceId, required(body, "planName", "计划名称不能为空"), text(body.get("inspectionLevel"), "A"),
                 cycleDays, Timestamp.valueOf(nextRunAt), autoCreateOrder, enabled,
                 text(body.get("priority"), "中"), assignment.userId(), assignment.type(), assignment.teamId(),
                 text(body.get("instructions"), ""), UserContextHolder.get().userId());
        Long planId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        refreshDeviceNextMaintenanceAt(deviceId);
        if (notificationService != null && planId != null) notificationService.syncMaintenancePlanNotifications(planId);
        return planId == null ? Map.of() : requirePreventivePlan(planId);
    }

    @Transactional
    public Map<String, Object> updatePreventivePlan(Long planId, Map<String, Object> body) {
        Map<String, Object> plan = requirePreventivePlan(planId);
        Long previousDeviceId = nullableLong(plan.get("device_id"));
        Long deviceId = body != null && body.containsKey("deviceId")
                ? longValue(body.get("deviceId"), "deviceId cannot be empty")
                : previousDeviceId;
        requireDevice(deviceId);
        int cycleDays = body != null && body.containsKey("cycleDays")
                ? intValue(body.get("cycleDays"), "周期天数不能为空")
                : ((Number) plan.get("cycle_days")).intValue();
        if (cycleDays < 1 || cycleDays > 3650) throw BusinessException.badRequest("周期天数必须在1到3650之间");
        PlanAssignment assignment = resolvePlanAssignment(body, plan);
        int autoCreateOrder = bool(first(body, "autoCreateOrder", plan.get("auto_create_order")));
        int enabled = bool(first(body, "enabled", plan.get("enabled")));
        if (autoCreateOrder == 1 && enabled == 1 && assignment.isUnassigned()) {
            throw BusinessException.badRequest("启用自动生成工单时必须选择个人或班组负责人");
        }
        LocalDateTime nextRunAt = dateTime(body == null ? null : body.get("nextRunAt"), toDateTime(plan.get("next_run_at")));
        jdbcTemplate.update("""
                UPDATE preventive_maintenance_plans SET device_id=?, plan_name=?, inspection_level=?, cycle_days=?, next_run_at=?,
                auto_create_order=?, enabled=?, priority=?, assignee_user_id=?, assignment_type=?, assignee_team_id=?, instructions=?
                WHERE id=? AND deleted=0
                """, deviceId, text(first(body, "planName", plan.get("plan_name")), ""),
                 text(first(body, "inspectionLevel", plan.get("inspection_level")), "A"), cycleDays,
                 Timestamp.valueOf(nextRunAt), autoCreateOrder, enabled,
                 text(first(body, "priority", plan.get("priority")), "中"), assignment.userId(), assignment.type(), assignment.teamId(),
                 text(first(body, "instructions", plan.get("instructions")), ""), planId);
         syncOpenPreventiveWorkOrders(planId, deviceId,
                 text(first(body, "planName", plan.get("plan_name")), ""),
                 text(first(body, "inspectionLevel", plan.get("inspection_level")), "A"),
                 cycleDays, nextRunAt,
                 text(first(body, "priority", plan.get("priority")), text(plan.get("priority"), "")),
                 text(first(body, "instructions", plan.get("instructions")), ""),
                 assignment, enabled, autoCreateOrder);
         refreshDeviceNextMaintenanceAt(nullableLong(plan.get("device_id")));
         if (!Objects.equals(nullableLong(plan.get("device_id")), deviceId)) refreshDeviceNextMaintenanceAt(deviceId);
         if (notificationService != null) {
             notificationService.syncMaintenancePlanNotifications(planId);
             notificationService.syncMaintenancePlanWorkOrderNotifications(planId);
         }
         return requirePreventivePlan(planId);
    }

    /**
     * Propagate edits to generated work orders that are still actionable. Historical
     * repair records are intentionally left unchanged once an employee has submitted,
     * completed, or closed the order.
     */
    private void syncOpenPreventiveWorkOrders(Long planId, Long deviceId, String planName,
                                              String inspectionLevel, int cycleDays,
                                              LocalDateTime nextRunAt, String priority,
                                              String instructions, PlanAssignment assignment,
                                              int enabled, int autoCreateOrder) {
        List<Long> orderIds = jdbcTemplate.query("""
                SELECT r.work_order_id
                FROM preventive_maintenance_runs r
                JOIN work_order w ON w.id=r.work_order_id
                WHERE r.plan_id=? AND r.run_status='COMPLETED' AND w.deleted=0
                  AND w.status NOT IN ('待确认', '已完成', '已关闭')
                ORDER BY w.id DESC
                """, (rs, rowNum) -> rs.getLong(1), planId);
        if (orderIds.isEmpty()) return;

        Device device = requireDevice(deviceId);
        String assignedTeam = "";
        User assignee = null;
        if ("TEAM".equals(assignment.type())) {
            assignedTeam = teamNameById(assignment.teamId());
        } else if ("USER".equals(assignment.type())) {
            assignee = validateAssignee(assignment.userId());
            assignedTeam = assignee == null ? "" : text(assignee.getGroupName(), teamNameById(assignment.teamId()));
        }
        boolean canSyncAssignment = enabled == 1 && autoCreateOrder == 1 && !assignment.isUnassigned();
        Set<String> activeStatuses = Set.of("处理中", "已暂停");
        for (Long orderId : orderIds) {
            WorkOrder order = workOrderMapper.selectById(orderId);
            if (order == null || Integer.valueOf(1).equals(order.getDeleted())) continue;

            String oldStatus = text(order.getStatus(), "待分派");
            boolean activeOrder = activeStatuses.contains(oldStatus);
            order.setTitle("预防性维护：" + text(planName, device.getDeviceName()));
            order.setDeviceId(device.getId());
            order.setDeviceName(device.getDeviceName());
            order.setDeviceModel(device.getDeviceModel());
            order.setProblemDesc(text(instructions, "按计划执行周期性检查与保养"));
            order.setPriority(priority);
            order.setPlannedStartAt(nextRunAt);
            order.setDueAt(defaultDue(priority));

            if (canSyncAssignment) {
                boolean assignmentChanged = !Objects.equals(order.getAssignedUserId(), assignment.userId())
                        || !Objects.equals(text(order.getAssignedTeam(), ""), assignedTeam);
                order.setAssignedUserId(assignment.userId());
                order.setAssignedTeam(assignedTeam);
                if (assignmentChanged && !activeOrder) {
                    order.setAcceptedAt(null);
                    order.setStatus(assignment.userId() != null || !assignedTeam.isBlank() ? "待接单" : "待分派");
                }
            }

            Map<String, Object> metadata = metadataObject(order.getMetadataJson());
            metadata.put("preventivePlanId", planId);
            metadata.put("planName", planName);
            metadata.put("inspectionLevel", inspectionLevel);
            metadata.put("cycleDays", cycleDays);
            metadata.put("priority", priority);
            metadata.put("scheduledFor", nextRunAt.toString());
            order.setMetadataJson(json(metadata));
            order.setUpdatedAt(LocalDateTime.now());
            workOrderMapper.updateById(order);
        }
    }

    @Transactional
    public void deletePreventivePlan(Long planId) {
        Map<String, Object> plan = requirePreventivePlan(planId);
        jdbcTemplate.update("UPDATE preventive_maintenance_plans SET deleted=1, enabled=0 WHERE id=?", planId);
        refreshDeviceNextMaintenanceAt(((Number) plan.get("device_id")).longValue());
        if (notificationService != null) notificationService.archiveMaintenancePlanNotifications(planId);
    }

    public List<Map<String, Object>> preventivePlans(Long deviceId, Boolean dueOnly) {
        return queryPreventivePlans(deviceId, dueOnly, true);
    }

    private List<Map<String, Object>> queryPreventivePlans(Long deviceId, Boolean dueOnly, boolean applyUserScope) {
        StringBuilder sql = new StringBuilder("""
                SELECT p.*, d.device_code AS deviceCode, d.device_name AS deviceName, d.device_model AS deviceModel,
                       u.real_name AS assigneeName, COALESCE(t.team_name, u.group_name) AS assignedTeam,
                       COALESCE(p.assignee_team_id, u.team_id) AS teamId,
                       lw.work_order_no AS lastWorkOrderNo, lw.status AS lastWorkOrderStatus
                FROM preventive_maintenance_plans p JOIN devices d ON d.id=p.device_id
                LEFT JOIN users u ON u.id=p.assignee_user_id
                LEFT JOIN maintenance_teams t ON t.id=p.assignee_team_id
                LEFT JOIN work_order lw ON lw.id=p.last_work_order_id
                WHERE p.deleted=0
                """);
        List<Object> args = new ArrayList<>();
        if (deviceId != null) { sql.append(" AND p.device_id=?"); args.add(deviceId); }
        if (applyUserScope) {
            AuthPrincipal principal = UserContextHolder.get();
            if (!isAdministratorOrReviewer(principal) && deviceId == null) {
                User currentUser = userMapper.selectById(principal.userId());
                if (currentUser != null && currentUser.getTeamId() != null) {
                    sql.append(" AND (p.assignee_user_id=? OR p.assignee_team_id=?)");
                    args.add(principal.userId());
                    args.add(currentUser.getTeamId());
                } else {
                    sql.append(" AND p.assignee_user_id=?");
                    args.add(principal.userId());
                }
            }
        }
        if (Boolean.TRUE.equals(dueOnly)) sql.append(" AND p.enabled=1 AND p.next_run_at<=NOW()");
        sql.append(" ORDER BY p.next_run_at");
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    @Transactional
    public Map<String, Object> runDuePreventivePlans() {
        return processDuePreventivePlans(UserContextHolder.get().userId(), "USER");
    }

    @Scheduled(initialDelay = 30_000L, fixedDelay = 60_000L)
    @Transactional
    public void scheduledPreventivePlans() {
        processDuePreventivePlans(null, "SYSTEM");
    }

    private Map<String, Object> processDuePreventivePlans(Long actorUserId, String actorType) {
        List<Map<String, Object>> due = queryPreventivePlans(null, true, false);
        List<String> createdOrders = new ArrayList<>();
        int duplicateRuns = 0;
        for (Map<String, Object> plan : due) {
            if (number(plan.get("auto_create_order")) != 1) continue;
            Long planId = ((Number) plan.get("id")).longValue();
            LocalDateTime scheduledFor = toDateTime(plan.get("next_run_at"));
            int claimed = jdbcTemplate.update("""
                    INSERT IGNORE INTO preventive_maintenance_runs
                    (plan_id, scheduled_for, run_status, triggered_by, created_at)
                    VALUES (?, ?, 'PROCESSING', ?, NOW())
                    """, planId, Timestamp.valueOf(scheduledFor), actorType);
            if (claimed == 0) {
                duplicateRuns++;
                continue;
            }
            WorkOrder order = createScheduledOrder(plan, scheduledFor);
            jdbcTemplate.update("""
                    UPDATE preventive_maintenance_runs SET run_status='COMPLETED', work_order_id=?, completed_at=NOW()
                    WHERE plan_id=? AND scheduled_for=?
                    """, order.getId(), planId, Timestamp.valueOf(scheduledFor));
            LocalDateTime nextRunAt = scheduledFor;
            int cycleDays = ((Number) plan.get("cycle_days")).intValue();
            do nextRunAt = nextRunAt.plusDays(cycleDays); while (!nextRunAt.isAfter(LocalDateTime.now()));
            jdbcTemplate.update("""
                    UPDATE preventive_maintenance_plans SET last_generated_at=NOW(), last_work_order_id=?, next_run_at=? WHERE id=?
                    """, order.getId(), Timestamp.valueOf(nextRunAt), planId);
            refreshDeviceNextMaintenanceAt(((Number) plan.get("device_id")).longValue());
            if (order.getAssignedUserId() != null) {
                assignmentEvent(order.getId(), "AUTO_ASSIGN", null, order.getAssignedUserId(),
                        actorUserId, actorType, "预防性维护计划自动分派");
            }
            if (notificationService != null) {
                notificationService.notifyMaintenancePlanWorkOrder(planId, order.getId(), order.getWorkOrderNo(), scheduledFor);
            }
            createdOrders.add(order.getWorkOrderNo());
        }
        return Map.of("processedPlans", due.size(), "createdCount", createdOrders.size(),
                "duplicateRuns", duplicateRuns, "workOrderNos", createdOrders);
    }

    private WorkOrder createScheduledOrder(Map<String, Object> plan, LocalDateTime scheduledFor) {
        Device device = requireDevice(((Number) plan.get("device_id")).longValue());
        String orderNo = "PM-" + LocalDateTime.now().format(NO_TIME) + "-" + suffix();
        WorkOrder order = new WorkOrder();
        order.setWorkOrderNo(orderNo);
        order.setTitle("预防性维护：" + text(plan.get("plan_name"), device.getDeviceName()));
        order.setDeviceId(device.getId());
        order.setDeviceName(device.getDeviceName());
        order.setDeviceModel(device.getDeviceModel());
        order.setProblemDesc(text(plan.get("instructions"), "按计划执行周期性检查与保养"));
        order.setPriority(text(plan.get("priority"), "中"));
        order.setSource("预防性维护");
        Long assigneeId = nullableLong(plan.get("assignee_user_id"));
        User assignee = assigneeId == null ? null : validateAssignee(assigneeId);
        order.setAssignedUserId(assigneeId);
        String teamName = text(plan.get("assignedTeam"), "");
        if (teamName.isBlank()) teamName = teamNameById(nullableLong(plan.get("assignee_team_id")));
        order.setAssignedTeam(assignee == null ? teamName : text(assignee.getGroupName(), teamName));
        order.setStatus(assigneeId != null || !teamName.isBlank() ? "待接单" : "待分派");
        order.setPlannedStartAt(scheduledFor);
        order.setDueAt(defaultDue(order.getPriority()));
        order.setMetadataJson(json(Map.of("preventivePlanId", plan.get("id"), "scheduledFor", scheduledFor.toString())));
        order.setSubmitTime(LocalDateTime.now());
        order.setCreatedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        order.setDeleted(0);
        workOrderMapper.insert(order);
        return order;
    }

    private void assignmentEvent(Long orderId, String action, Long from, Long to, String comment) {
        assignmentEvent(orderId, action, from, to, UserContextHolder.get().userId(), "USER", comment);
    }

    private void assignmentEvent(Long orderId, String action, Long from, Long to,
                                 Long actorUserId, String actorType, String comment) {
        jdbcTemplate.update("""
                INSERT INTO work_order_assignment_events
                (work_order_id, action, from_user_id, to_user_id, actor_user_id, actor_type, comment)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, orderId, action, from, to, actorUserId, actorType, comment);
    }

    private void ensureAssigneeOrAdmin(WorkOrder order) {
        AuthPrincipal principal = UserContextHolder.get();
        if (isAdministratorOrReviewer(principal)) return;
        if (order.getAssignedUserId() != null && order.getAssignedUserId().equals(principal.userId())) return;
        User currentUser = userMapper.selectById(principal.userId());
        if (order.getAssignedUserId() == null && sameTeam(order, currentUser)) return;
        if (order.getAssignedUserId() == null || !order.getAssignedUserId().equals(principal.userId())) {
            throw BusinessException.forbidden("只有当前责任人或管理员可以操作该工单");
        }
    }

    private void ensurePermitOwnerOrAdmin(Map<String, Object> permit) {
        AuthPrincipal principal = UserContextHolder.get();
        if (isAdministratorOrReviewer(principal)) return;
        Object operatorId = permit.get("operator_id");
        if (!(operatorId instanceof Number number) || !principal.userId().equals(number.longValue())) {
            throw BusinessException.forbidden("只有许可证操作人或管理员可以执行该操作");
        }
    }

    private void ensureNoActivePermitBeforeResult(Long workOrderId) {
        Integer activePermits = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM safety_permits
                WHERE work_order_id=? AND deleted=0
                  AND permit_status IN ('DRAFT','PENDING_REVIEW','APPROVED')
                """, Integer.class, workOrderId);
        if (activePermits != null && activePermits > 0) {
            throw BusinessException.badRequest("请先关闭安全作业许可证，再提交维修结果");
        }
    }

    private void ensureCanViewPermit(Map<String, Object> permit) {
        AuthPrincipal principal = UserContextHolder.get();
        if (isAdministratorOrReviewer(principal)) return;
        Long operatorId = nullableLong(permit.get("operator_id"));
        Long assignedUserId = nullableLong(permit.get("assigned_user_id"));
        if (principal.userId().equals(operatorId) || principal.userId().equals(assignedUserId)) return;
        throw BusinessException.forbidden("只能查看本人创建或本人负责工单的安全作业许可证");
    }

    private void ensureCanUseOrder(WorkOrder order, String message) {
        AuthPrincipal principal = UserContextHolder.get();
        if (isAdministratorOrReviewer(principal)) return;
        if (order.getAssignedUserId() != null && order.getAssignedUserId().equals(principal.userId())) return;
        if (order.getAssignedUserId() == null && sameTeam(order, userMapper.selectById(principal.userId()))) return;
        throw BusinessException.forbidden(message);
    }

    private boolean sameTeam(WorkOrder order, User user) {
        return user != null && !text(order.getAssignedTeam(), "").isBlank()
                && text(order.getAssignedTeam(), "").equals(text(user.getGroupName(), ""));
    }

    private boolean isAdministratorOrReviewer(AuthPrincipal principal) {
        return principal.roles().contains(RoleCodes.ADMINISTRATOR);
    }

    private Map<String, Object> requireSparePart(Long partId, boolean forUpdate) {
        try {
            return jdbcTemplate.queryForMap("SELECT * FROM spare_parts WHERE id=? AND deleted=0" + (forUpdate ? " FOR UPDATE" : ""), partId);
        } catch (Exception exception) {
            throw new BusinessException(404, "备件不存在");
        }
    }

    private Map<String, Object> requirePreventivePlan(Long planId) {
        try {
            return jdbcTemplate.queryForMap("SELECT * FROM preventive_maintenance_plans WHERE id=? AND deleted=0", planId);
        } catch (Exception exception) {
            throw new BusinessException(404, "预防性维护计划不存在");
        }
    }

    private PlanAssignment resolvePlanAssignment(Map<String, Object> body, Map<String, Object> existing) {
        Map<String, Object> request = body == null ? Map.of() : body;
        String existingType = existing == null ? "NONE" : text(existing.get("assignment_type"),
                nullableLong(existing.get("assignee_user_id")) != null ? "USER" :
                        nullableLong(existing.get("assignee_team_id")) != null ? "TEAM" : "NONE");
        boolean assignmentProvided = request.containsKey("assignmentType")
                || request.containsKey("assigneeUserId")
                || request.containsKey("assigneeTeamId");
        String type = assignmentProvided
                ? text(request.get("assignmentType"), "").toUpperCase(Locale.ROOT)
                : existingType.toUpperCase(Locale.ROOT);
        if (assignmentProvided && type.isBlank()) {
            if (nullableLong(request.get("assigneeUserId")) != null) {
                type = "USER";
            } else if (nullableLong(request.get("assigneeTeamId")) != null) {
                type = "TEAM";
            } else {
                type = "NONE";
            }
        }
        if (!List.of("NONE", "USER", "TEAM").contains(type)) {
            throw BusinessException.badRequest("分配类型必须是个人或班组");
        }
        if ("USER".equals(type)) {
            Long userId = assignmentProvided && request.containsKey("assigneeUserId")
                    ? nullableLong(request.get("assigneeUserId"))
                    : nullableLong(existing == null ? null : existing.get("assignee_user_id"));
            User assignee = validateAssignee(userId);
            if (assignee == null) throw BusinessException.badRequest("请选择有效的个人负责人");
            return new PlanAssignment("USER", userId, assignee.getTeamId());
        }
        if ("TEAM".equals(type)) {
            Long teamId = assignmentProvided && request.containsKey("assigneeTeamId")
                    ? nullableLong(request.get("assigneeTeamId"))
                    : nullableLong(existing == null ? null : existing.get("assignee_team_id"));
            validateActiveTeam(teamId);
            return new PlanAssignment("TEAM", null, teamId);
        }
        return new PlanAssignment("NONE", null, null);
    }

    private void validateActiveTeam(Long teamId) {
        if (teamId == null) throw BusinessException.badRequest("请选择有效的维护班组");
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM maintenance_teams
                WHERE id=? AND deleted=0 AND team_status='ACTIVE'
                """, Integer.class, teamId);
        if (count == null || count == 0) throw BusinessException.badRequest("维护班组不存在或已停用");
    }

    private void validateTeamHasActiveMembers(Long teamId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM users
                WHERE team_id=? AND status=1 AND deleted=0
                """, Integer.class, teamId);
        if (count == null || count == 0) throw BusinessException.badRequest("所选班组暂无启用维修人员");
    }

    private String teamNameById(Long teamId) {
        if (teamId == null) return "";
        List<String> names = jdbcTemplate.query("""
                SELECT team_name FROM maintenance_teams
                WHERE id=? AND deleted=0
                """, (rs, rowNum) -> rs.getString(1), teamId);
        return names.isEmpty() ? "" : text(names.get(0), "");
    }

    private User validateAssignee(Long assigneeId) {
        if (assigneeId == null) return null;
        User user = userMapper.selectById(assigneeId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted()) || !Integer.valueOf(1).equals(user.getStatus())) {
            throw BusinessException.badRequest("计划责任人不存在或未启用");
        }
        if (user.getTeamId() == null || user.getGroupName() == null || user.getGroupName().isBlank()) {
            throw BusinessException.badRequest("计划责任人尚未加入维修班组");
        }
        return user;
    }

    private record PlanAssignment(String type, Long userId, Long teamId) {
        private boolean isUnassigned() {
            return "NONE".equals(type);
        }
    }

    private void refreshDeviceNextMaintenanceAt(Long deviceId) {
        if (deviceId == null) return;
        Device device = requireDevice(deviceId);
        Timestamp nextRunAt = jdbcTemplate.queryForObject("""
                SELECT MIN(next_run_at) FROM preventive_maintenance_plans
                WHERE device_id=? AND deleted=0 AND enabled=1
                """, Timestamp.class, deviceId);
        device.setNextMaintenanceAt(nextRunAt == null ? null : nextRunAt.toLocalDateTime().toLocalDate());
        device.setUpdatedAt(LocalDateTime.now());
        deviceMapper.updateById(device);
    }

    /**
     * Repairs legacy rows where accepted_at was written but the workflow status
     * stayed at 待接单, 待分派 or the legacy 待处理 state. The accepted
     * timestamp is authoritative.
     */
    private void repairAcceptedOrderState(WorkOrder order) {
        if (order.getAcceptedAt() == null
                || !WorkOrderStatus.PROCESSING.equals(WorkOrderStatus.normalize(order.getStatus(), order.getAcceptedAt()))
                || WorkOrderStatus.PROCESSING.equals(order.getStatus())) return;
        order.setStatus(WorkOrderStatus.PROCESSING);
        workOrderMapper.updateById(order);
        markDeviceUnderMaintenance(order.getDeviceId());
    }

    private void markDeviceUnderMaintenance(Long deviceId) {
        if (deviceId == null) return;
        Device device = requireDevice(deviceId);
        device.setRunningStatus("检修中");
        device.setStatus(1);
        device.setUpdatedAt(LocalDateTime.now());
        deviceMapper.updateById(device);
    }

    private WorkOrder requireOrder(String idOrNo) {
        WorkOrder order = null;
        try {
            order = workOrderMapper.selectById(Long.valueOf(idOrNo));
        } catch (NumberFormatException ignored) {
            // Try stable business number below.
        }
        if (order == null) {
            order = workOrderMapper.selectOne(new LambdaQueryWrapper<WorkOrder>()
                    .eq(WorkOrder::getWorkOrderNo, idOrNo)
                    .eq(WorkOrder::getDeleted, 0));
        }
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) throw new BusinessException(404, "工单不存在");
        return order;
    }

    private Device requireDevice(Long id) {
        Device device = deviceMapper.selectById(id);
        if (device == null || Integer.valueOf(1).equals(device.getDeleted())) throw new BusinessException(404, "设备不存在");
        return device;
    }

    private Map<String, Object> safetyPermitByNo(String permitNo) {
        return jdbcTemplate.queryForMap("SELECT * FROM safety_permits WHERE permit_no=?", permitNo);
    }

    private Map<String, Object> orderView(WorkOrder order) {
        Map<String, Object> result = new LinkedHashMap<>();
        String status = WorkOrderStatus.normalize(order.getStatus(), order.getAcceptedAt());
        result.put("id", order.getId());
        result.put("workOrderNo", order.getWorkOrderNo());
        result.put("title", order.getTitle());
        result.put("deviceId", order.getDeviceId());
        result.put("deviceName", order.getDeviceName());
        result.put("deviceModel", order.getDeviceModel());
        result.put("problemDesc", order.getProblemDesc());
        result.put("status", status);
        result.put("progress", WorkOrderStatus.progress(status, null, order.getAcceptedAt()));
        result.put("assignedUserId", order.getAssignedUserId());
        result.put("assignedTeam", order.getAssignedTeam());
        result.put("acceptedAt", order.getAcceptedAt());
        result.put("plannedStartAt", order.getPlannedStartAt());
        result.put("dueAt", order.getDueAt());
        result.put("pausedAt", order.getPausedAt());
        result.put("pauseReason", order.getPauseReason());
        result.put("record", order.getRecord());
        result.put("finalResult", order.getFinalResult());
        if (order.getAssignedUserId() != null) {
            User user = userMapper.selectById(order.getAssignedUserId());
            result.put("assigneeName", user == null ? "" : text(user.getRealName(), user.getUsername()));
        } else {
            result.put("assigneeName", "");
        }
        result.put("overdue", order.getDueAt() != null && LocalDateTime.now().isAfter(order.getDueAt())
                && !WorkOrderStatus.isClosed(status));
        return result;
    }

    private double mtbfHours(List<Map<String, Object>> events) {
        List<LocalDateTime> restored = events.stream().map(row -> toDateTime(row.get("restored_at"))).filter(value -> value != null).sorted().toList();
        if (restored.size() < 2) return 0;
        long total = 0;
        for (int i = 1; i < restored.size(); i++) total += Duration.between(restored.get(i - 1), restored.get(i)).toMinutes();
        return total / 60.0 / (restored.size() - 1);
    }

    private LocalDateTime toDateTime(Object value) {
        if (value instanceof Timestamp timestamp) return timestamp.toLocalDateTime();
        if (value instanceof LocalDateTime localDateTime) return localDateTime;
        return value == null ? null : dateTime(value, null);
    }

    private LocalDateTime defaultDue(String priority) {
        int hours = switch (text(priority, "中")) {
            case "紧急" -> 4;
            case "高" -> 12;
            case "低" -> 72;
            default -> 36;
        };
        return LocalDateTime.now().plusHours(hours);
    }

    private LocalDateTime latest(LocalDateTime... values) {
        LocalDateTime latest = null;
        for (LocalDateTime value : values) {
            if (value != null && (latest == null || value.isAfter(latest))) latest = value;
        }
        return latest;
    }

    private String required(Map<String, Object> body, String key, String message) {
        String value = text(body == null ? null : body.get(key), "");
        if (value.isBlank()) throw BusinessException.badRequest(message);
        return value;
    }

    private Object first(Map<String, Object> body, String key, Object fallback) {
        return body != null && body.containsKey(key) ? body.get(key) : fallback;
    }

    private int bool(Object value) {
        if (value instanceof Boolean bool) return bool ? 1 : 0;
        if (value instanceof Number number) return number.intValue() == 0 ? 0 : 1;
        String text = text(value, "false");
        return List.of("true", "1", "yes", "on", "是", "已确认").contains(text.toLowerCase(Locale.ROOT)) ? 1 : 0;
    }

    private Long longValue(Object value, String message) {
        Long result = nullableLong(value);
        if (result == null) throw BusinessException.badRequest(message);
        return result;
    }

    private Long nullableLong(Object value) {
        if (value == null || String.valueOf(value).isBlank()) return null;
        try { return Long.valueOf(String.valueOf(value)); }
        catch (NumberFormatException exception) { throw BusinessException.badRequest("ID必须是数字"); }
    }

    private int intValue(Object value, String message) {
        try { return Integer.parseInt(String.valueOf(value)); }
        catch (Exception exception) { throw BusinessException.badRequest(message); }
    }

    private long number(Object value) {
        return value instanceof Number number ? number.longValue() : 0;
    }

    private BigDecimal decimal(Object value, BigDecimal fallback) {
        if (value == null || String.valueOf(value).isBlank()) return fallback;
        try { return new BigDecimal(String.valueOf(value)); }
        catch (NumberFormatException exception) { throw BusinessException.badRequest("数量必须是数字"); }
    }

    private LocalDateTime dateTime(Object value, LocalDateTime fallback) {
        if (value == null || String.valueOf(value).isBlank()) return fallback;
        if (value instanceof Timestamp timestamp) return timestamp.toLocalDateTime();
        if (value instanceof LocalDateTime localDateTime) return localDateTime;
        try { return LocalDateTime.parse(String.valueOf(value).strip().replace(' ', 'T')); }
        catch (DateTimeParseException exception) { throw BusinessException.badRequest("时间格式应为 yyyy-MM-ddTHH:mm:ss"); }
    }

    private String json(Object value) {
        if (value == null) return "[]";
        if (value instanceof String string) return string.isBlank() ? "[]" : string;
        try { return objectMapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) { throw BusinessException.badRequest("证据数据格式错误"); }
    }

    private Map<String, Object> metadataObject(String raw) {
        if (raw == null || raw.isBlank()) return new LinkedHashMap<>();
        try {
            Map<?, ?> parsed = objectMapper.readValue(raw, Map.class);
            Map<String, Object> result = new LinkedHashMap<>();
            if (parsed != null) parsed.forEach((key, value) -> result.put(String.valueOf(key), value));
            return result;
        } catch (Exception ignored) {
            return new LinkedHashMap<>();
        }
    }

    private String text(Object value, String fallback) {
        return value == null ? (fallback == null ? "" : fallback) : String.valueOf(value).strip();
    }

    private String suffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
    }
}
