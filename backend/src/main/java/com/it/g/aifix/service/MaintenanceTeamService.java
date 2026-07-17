package com.it.g.aifix.service;

import com.it.g.aifix.common.BusinessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class MaintenanceTeamService {

    private final JdbcTemplate jdbcTemplate;

    public MaintenanceTeamService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> listTeams(boolean includeDisabled) {
        String sql = """
                SELECT t.*,
                       COUNT(u.id) AS member_count,
                       SUM(CASE WHEN u.status=1 AND u.deleted=0 THEN 1 ELSE 0 END) AS active_member_count
                FROM maintenance_teams t
                LEFT JOIN users u ON u.team_id=t.id AND u.deleted=0
                WHERE t.deleted=0
                """ + (includeDisabled ? "" : " AND t.team_status='ACTIVE'") + """
                GROUP BY t.id
                ORDER BY CASE t.team_status WHEN 'ACTIVE' THEN 0 ELSE 1 END, t.team_name
                """;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Long teamId = number(row.get("id"));
            Map<String, Object> item = teamRow(row);
            item.put("members", teamMembers(teamId));
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> team(Long id) {
        return requireTeam(id, true);
    }

    @Transactional
    public Map<String, Object> createTeam(Map<String, Object> body) {
        String code = required(body, "teamCode", "班组编码不能为空").toUpperCase(Locale.ROOT);
        String name = required(body, "teamName", "班组名称不能为空");
        validate(code, name);
        try {
            jdbcTemplate.update("""
                    INSERT INTO maintenance_teams(team_code, team_name, specialty, description, team_status)
                    VALUES (?, ?, ?, ?, ?)
                    """, code, name, text(body.get("specialty"), "综合检修"),
                    text(body.get("description"), ""), status(body.get("status"), "ACTIVE"));
        } catch (DuplicateKeyException ex) {
            throw BusinessException.badRequest("班组编码或名称已存在");
        }
        Long id = jdbcTemplate.queryForObject("SELECT id FROM maintenance_teams WHERE team_code=? AND deleted=0", Long.class, code);
        return team(id);
    }

    @Transactional
    public Map<String, Object> updateTeam(Long id, Map<String, Object> body) {
        Map<String, Object> old = requireTeam(id, false);
        String oldName = text(old.get("teamName"), "");
        String code = text(body.get("teamCode"), text(old.get("teamCode"), "")).toUpperCase(Locale.ROOT);
        String name = text(body.get("teamName"), oldName);
        String nextStatus = status(body.get("status"), text(old.get("status"), "ACTIVE"));
        validate(code, name);
        if ("DISABLED".equals(nextStatus) && !"DISABLED".equals(old.get("status"))) {
            assertCanDisable(id, oldName);
        }
        try {
            jdbcTemplate.update("""
                    UPDATE maintenance_teams
                    SET team_code=?, team_name=?, specialty=?, description=?, team_status=?
                    WHERE id=? AND deleted=0
                    """, code, name, text(body.get("specialty"), text(old.get("specialty"), "综合检修")),
                    text(body.get("description"), text(old.get("description"), "")),
                    nextStatus, id);
        } catch (DuplicateKeyException ex) {
            throw BusinessException.badRequest("班组编码或名称已存在");
        }
        jdbcTemplate.update("UPDATE users SET group_name=? WHERE team_id=? AND deleted=0", name, id);
        if (!oldName.equals(name)) {
            jdbcTemplate.update("""
                    UPDATE work_order SET assigned_team=?
                    WHERE assigned_team=? AND deleted=0 AND status NOT IN ('已关闭','已完成')
                    """, name, oldName);
        }
        return team(id);
    }

    @Transactional
    public void deleteTeam(Long id) {
        Map<String, Object> team = requireTeam(id, false);
        Integer members = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE team_id=? AND deleted=0", Integer.class, id);
        if (members != null && members > 0) {
            throw BusinessException.badRequest("班组仍有成员，请先转移或移除成员");
        }
        Integer openOrders = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM work_order
                WHERE assigned_team=? AND deleted=0 AND status NOT IN ('已关闭','已完成')
                """, Integer.class, team.get("teamName"));
        if (openOrders != null && openOrders > 0) {
            throw BusinessException.badRequest("班组仍有未闭环工单，不能删除");
        }
        Integer activePlans = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM preventive_maintenance_plans p
                JOIN users u ON u.id=p.assignee_user_id
                WHERE u.team_id=? AND p.deleted=0 AND p.enabled=1
                """, Integer.class, id);
        if (activePlans != null && activePlans > 0) {
            throw BusinessException.badRequest("班组仍有关联的启用维护计划，不能删除");
        }
        jdbcTemplate.update("UPDATE maintenance_teams SET deleted=1, team_status='DISABLED' WHERE id=?", id);
    }

    public void validateMemberAvailabilityChange(Long userId, boolean remainsAvailableForMaintenance) {
        if (userId == null || remainsAvailableForMaintenance) return;
        Integer openOrders = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM work_order
                WHERE assigned_user_id=? AND deleted=0 AND status NOT IN ('已关闭','已完成')
                """, Integer.class, userId);
        if (openOrders != null && openOrders > 0) {
            throw BusinessException.badRequest("该维修人员仍有未闭环工单，请先转派后再停用、移出班组或变更角色");
        }
        Integer activePlans = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM preventive_maintenance_plans
                WHERE assignee_user_id=? AND deleted=0 AND enabled=1
                """, Integer.class, userId);
        if (activePlans != null && activePlans > 0) {
            throw BusinessException.badRequest("该维修人员仍负责启用中的维护计划，请先更换计划责任人");
        }
    }

    public void syncMemberTeamName(Long userId, String teamName) {
        if (userId == null || teamName == null || teamName.isBlank()) return;
        jdbcTemplate.update("""
                UPDATE work_order SET assigned_team=?
                WHERE assigned_user_id=? AND deleted=0 AND status NOT IN ('已关闭','已完成')
                """, teamName, userId);
    }

    public Long findTeamIdByName(String name) {
        if (name == null || name.isBlank()) return null;
        List<Long> ids = jdbcTemplate.query("""
                SELECT id FROM maintenance_teams
                WHERE team_name=? AND deleted=0 AND team_status='ACTIVE' LIMIT 1
                """, (rs, rowNum) -> rs.getLong(1), name.strip());
        return ids.isEmpty() ? null : ids.get(0);
    }

    public Map<String, Object> requireActiveTeam(Long id) {
        Map<String, Object> row = requireTeam(id, false);
        if (!"ACTIVE".equals(row.get("status"))) {
            throw BusinessException.badRequest("所选班组已停用");
        }
        return row;
    }

    private Map<String, Object> requireTeam(Long id, boolean includeMembers) {
        if (id == null) throw BusinessException.badRequest("班组不能为空");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM maintenance_teams WHERE id=? AND deleted=0", id);
        if (rows.isEmpty()) throw BusinessException.badRequest("班组不存在");
        Map<String, Object> result = teamRow(rows.get(0));
        if (includeMembers) result.put("members", teamMembers(id));
        return result;
    }

    private void assertCanDisable(Long teamId, String teamName) {
        Integer activeMembers = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE team_id=? AND deleted=0 AND status=1", Integer.class, teamId);
        if (activeMembers != null && activeMembers > 0) {
            throw BusinessException.badRequest("班组仍有启用成员，请先转移或停用成员");
        }
        Integer openOrders = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM work_order w
                LEFT JOIN users u ON u.id=w.assigned_user_id
                WHERE w.deleted=0 AND w.status NOT IN ('已关闭','已完成')
                  AND (w.assigned_team=? OR u.team_id=?)
                """, Integer.class, teamName, teamId);
        if (openOrders != null && openOrders > 0) {
            throw BusinessException.badRequest("班组仍有未闭环工单，不能停用");
        }
        Integer activePlans = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM preventive_maintenance_plans p
                JOIN users u ON u.id=p.assignee_user_id
                WHERE u.team_id=? AND p.deleted=0 AND p.enabled=1
                """, Integer.class, teamId);
        if (activePlans != null && activePlans > 0) {
            throw BusinessException.badRequest("班组仍有关联的启用维护计划，不能停用");
        }
    }

    private List<Map<String, Object>> teamMembers(Long teamId) {
        return jdbcTemplate.queryForList("""
                SELECT id, username, real_name AS realName, phone, email,
                       CASE status WHEN 1 THEN '启用' ELSE '停用' END AS status
                FROM users WHERE team_id=? AND deleted=0 ORDER BY status DESC, real_name, username
                """, teamId);
    }

    private Map<String, Object> teamRow(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", number(row.get("id")));
        result.put("teamCode", text(first(row, "team_code", "teamCode"), ""));
        result.put("teamName", text(first(row, "team_name", "teamName"), ""));
        result.put("specialty", text(row.get("specialty"), "综合检修"));
        result.put("description", text(row.get("description"), ""));
        result.put("status", text(first(row, "team_status", "status"), "ACTIVE"));
        result.put("memberCount", number(first(row, "member_count", "memberCount")) == null ? 0 : number(first(row, "member_count", "memberCount")));
        result.put("activeMemberCount", number(first(row, "active_member_count", "activeMemberCount")) == null ? 0 : number(first(row, "active_member_count", "activeMemberCount")));
        result.put("createdAt", first(row, "created_at", "createdAt"));
        result.put("updatedAt", first(row, "updated_at", "updatedAt"));
        return result;
    }

    private void validate(String code, String name) {
        if (!code.matches("[A-Z0-9_-]{2,32}")) {
            throw BusinessException.badRequest("班组编码只能包含大写字母、数字、下划线和横线，长度 2-32 位");
        }
        if (name.length() > 120) throw BusinessException.badRequest("班组名称不能超过 120 个字符");
    }

    private String required(Map<String, Object> body, String key, String message) {
        String value = text(body == null ? null : body.get(key), "");
        if (value.isBlank()) throw BusinessException.badRequest(message);
        return value;
    }

    private String status(Object value, String fallback) {
        String result = text(value, fallback).toUpperCase(Locale.ROOT);
        if ("启用".equals(value) || "1".equals(result) || "TRUE".equals(result)) return "ACTIVE";
        if ("停用".equals(value) || "0".equals(result) || "FALSE".equals(result)) return "DISABLED";
        if (!List.of("ACTIVE", "DISABLED").contains(result)) {
            throw BusinessException.badRequest("班组状态必须为 ACTIVE 或 DISABLED");
        }
        return result;
    }

    private Object first(Map<String, Object> row, String... keys) {
        for (String key : keys) if (row.containsKey(key)) return row.get(key);
        return null;
    }

    private Long number(Object value) {
        if (value == null) return null;
        if (value instanceof Number number) return number.longValue();
        try { return Long.parseLong(String.valueOf(value)); } catch (NumberFormatException ignored) { return null; }
    }

    private String text(Object value, String fallback) {
        if (value == null) return fallback;
        String result = String.valueOf(value).strip();
        return result.isBlank() ? fallback : result;
    }
}
