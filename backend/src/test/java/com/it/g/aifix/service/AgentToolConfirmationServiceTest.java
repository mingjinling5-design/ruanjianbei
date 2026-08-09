package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.agent.tool.AgentTool;
import com.it.g.aifix.agent.tool.AgentToolContext;
import com.it.g.aifix.agent.tool.AgentToolRegistry;
import com.it.g.aifix.agent.tool.AgentToolResult;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.entity.AgentRun;
import com.it.g.aifix.entity.AgentRunStep;
import com.it.g.aifix.entity.AgentToolConfirmation;
import com.it.g.aifix.mapper.AgentRunMapper;
import com.it.g.aifix.mapper.AgentRunStepMapper;
import com.it.g.aifix.mapper.AgentToolConfirmationMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AgentToolConfirmationServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void confirmExecutesToolOnceAndRejectsDuplicateConfirm() {
        CountingWriteTool tool = new CountingWriteTool(true);
        Fixture fixture = new Fixture(tool);
        AgentToolConfirmation confirmation = waitingConfirmation();
        AgentRun run = run(7L);
        AgentRunStep step = step();
        when(fixture.confirmationMapper.selectOne(any())).thenReturn(confirmation);
        when(fixture.runMapper.selectOne(any())).thenReturn(run);
        when(fixture.stepMapper.selectById(1L)).thenReturn(step);
        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("USER")));

        fixture.service.confirm("confirm-1");

        assertThat(tool.calls).isEqualTo(1);
        assertThat(confirmation.getStatus()).isEqualTo(AgentToolConfirmationService.STATUS_CONFIRMED);
        assertThat(confirmation.getConfirmedBy()).isEqualTo(7L);
        assertThat(confirmation.getConfirmedAt()).isNotNull();
        assertThat(confirmation.getExecutedAt()).isNotNull();
        assertThat(confirmation.getResponseJson()).contains("write-ok");

        assertThatThrownBy(() -> fixture.service.confirm("confirm-1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已处理");
        assertThat(tool.calls).isEqualTo(1);
    }

    @Test
    void otherUserCannotConfirmOwnedConfirmation() {
        CountingWriteTool tool = new CountingWriteTool(true);
        Fixture fixture = new Fixture(tool);
        when(fixture.confirmationMapper.selectOne(any())).thenReturn(waitingConfirmation());
        when(fixture.runMapper.selectOne(any())).thenReturn(run(8L));
        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("USER")));

        assertThatThrownBy(() -> fixture.service.confirm("confirm-1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权");
        assertThat(tool.calls).isZero();
    }

    @Test
    void legacyRoleAliasesCannotManageAnotherUsersConfirmation() {
        CountingWriteTool tool = new CountingWriteTool(true);
        Fixture fixture = new Fixture(tool);
        when(fixture.confirmationMapper.selectOne(any())).thenReturn(waitingConfirmation());
        when(fixture.runMapper.selectOne(any())).thenReturn(run(8L));

        for (String legacyRole : List.of("ADMIN", "admin", "REVIEWER", "reviewer")) {
            UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of(legacyRole)));
            assertThatThrownBy(() -> fixture.service.confirm("confirm-1"))
                    .as("legacy role %s must not manage another user's confirmation", legacyRole)
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("无权");
        }
        assertThat(tool.calls).isZero();
    }

    @Test
    void rejectedConfirmationCannotBeConfirmedLater() {
        CountingWriteTool tool = new CountingWriteTool(true);
        Fixture fixture = new Fixture(tool);
        AgentToolConfirmation confirmation = waitingConfirmation();
        when(fixture.confirmationMapper.selectOne(any())).thenReturn(confirmation);
        when(fixture.runMapper.selectOne(any())).thenReturn(run(7L));
        when(fixture.stepMapper.selectById(1L)).thenReturn(step());
        UserContextHolder.set(new AuthPrincipal(7L, "u7", List.of("USER")));

        fixture.service.reject("confirm-1", "现场取消");

        assertThat(confirmation.getStatus()).isEqualTo(AgentToolConfirmationService.STATUS_REJECTED);
        assertThat(confirmation.getRejectedBy()).isEqualTo(7L);
        assertThat(confirmation.getRejectedAt()).isNotNull();

        assertThatThrownBy(() -> fixture.service.confirm("confirm-1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已处理");
        assertThat(tool.calls).isZero();
    }

    private AgentToolConfirmation waitingConfirmation() {
        AgentToolConfirmation confirmation = new AgentToolConfirmation();
        confirmation.setId(1L);
        confirmation.setConfirmationId("confirm-1");
        confirmation.setRunId("run-1");
        confirmation.setStepId(1L);
        confirmation.setToolName("write_tool");
        confirmation.setStatus(AgentToolConfirmationService.STATUS_WAITING_CONFIRMATION);
        confirmation.setRequestedBy(7L);
        confirmation.setRequestJson("{\"payload\":\"work-order\"}");
        confirmation.setCreatedAt(LocalDateTime.now());
        confirmation.setUpdatedAt(LocalDateTime.now());
        confirmation.setDeleted(0);
        return confirmation;
    }

    private AgentRun run(Long userId) {
        AgentRun run = new AgentRun();
        run.setRunId("run-1");
        run.setConversationId("conv-1");
        run.setUserId(userId);
        run.setStatus("WAITING_CONFIRMATION");
        run.setDeleted(0);
        return run;
    }

    private AgentRunStep step() {
        AgentRunStep step = new AgentRunStep();
        step.setId(1L);
        step.setRunId("run-1");
        step.setToolName("write_tool");
        step.setStatus("WAITING_CONFIRMATION");
        step.setDeleted(0);
        return step;
    }

    private class Fixture {
        private final AgentToolConfirmationMapper confirmationMapper = mock(AgentToolConfirmationMapper.class);
        private final AgentRunMapper runMapper = mock(AgentRunMapper.class);
        private final AgentRunStepMapper stepMapper = mock(AgentRunStepMapper.class);
        private final AgentToolConfirmationService service;

        Fixture(AgentTool tool) {
            when(confirmationMapper.claimForExecution(
                    anyString(), anyString(), anyLong(), any(LocalDateTime.class), any(LocalDateTime.class)
            )).thenReturn(1);
            this.service = new AgentToolConfirmationService(
                    confirmationMapper,
                    runMapper,
                    stepMapper,
                    new AgentToolRegistry(List.of(tool)),
                    objectMapper
            );
        }
    }

    private static class CountingWriteTool implements AgentTool {
        private final boolean success;
        private int calls;

        private CountingWriteTool(boolean success) {
            this.success = success;
        }

        @Override
        public String name() {
            return "write_tool";
        }

        @Override
        public String description() {
            return "write tool";
        }

        @Override
        public boolean requiresConfirmation() {
            return true;
        }

        @Override
        public AgentToolResult execute(AgentToolContext context, Map<String, Object> input) {
            calls++;
            if (success) {
                return AgentToolResult.success(name(), Map.of("result", "write-ok", "input", input));
            }
            return AgentToolResult.failure(name(), 500, "write failed");
        }
    }
}
