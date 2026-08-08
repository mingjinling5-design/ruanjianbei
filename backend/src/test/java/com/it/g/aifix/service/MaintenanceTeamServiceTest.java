package com.it.g.aifix.service;

import com.it.g.aifix.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MaintenanceTeamServiceTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final MaintenanceTeamService service = new MaintenanceTeamService(jdbcTemplate);

    @Test
    void createsActiveTeamAndReturnsCreatedRecord() {
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), any(Object[].class))).thenReturn(12L);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class)))
                .thenReturn(java.util.List.of(Map.of(
                        "id", 12L,
                        "team_code", "MECHANICAL",
                        "team_name", "机修班组",
                        "team_status", "ACTIVE"
                )))
                .thenReturn(java.util.List.of());

        Map<String, Object> result = service.createTeam(Map.of(
                "teamCode", "mechanical",
                "teamName", "机修班组",
                "specialty", "机械"
        ));

        org.assertj.core.api.Assertions.assertThat(result)
                .containsEntry("id", 12L)
                .containsEntry("teamCode", "MECHANICAL")
                .containsEntry("teamName", "机修班组")
                .containsEntry("status", "ACTIVE");
        verify(jdbcTemplate).update(anyString(), any(Object[].class));
    }

    @Test
    void cannotDisableTeamWithActiveMembers() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(java.util.List.of(Map.of(
                "id", 3L, "team_code", "MECH", "team_name", "机修班", "team_status", "ACTIVE"
        )));
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), any(Object[].class))).thenReturn(1);

        assertThatThrownBy(() -> service.updateTeam(3L, Map.of("status", "DISABLED")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("启用成员");
    }

    @Test
    void cannotRemoveUnavailableMemberWithOpenOrders() {
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), any(Object[].class))).thenReturn(1);

        assertThatThrownBy(() -> service.validateMemberAvailabilityChange(7L, false))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("未闭环工单");
    }

    @Test
    void synchronizesOpenOrderTeamAfterMemberTransfer() {
        service.syncMemberTeamName(7L, "电气检修班");

        verify(jdbcTemplate).update(anyString(), any(Object[].class));
    }
}
