package com.it.g.aifix.mapper;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.it.g.aifix.entity.AgentRun;
import com.it.g.aifix.entity.AgentRunStep;
import com.it.g.aifix.entity.AgentToolConfirmation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class AgentPersistenceMapperStructureTest {

    @Test
    void entitiesUseExpectedTableNamesAndTimeTypes() throws NoSuchFieldException {
        assertThat(AgentRun.class.getAnnotation(TableName.class).value()).isEqualTo("agent_runs");
        assertThat(AgentRunStep.class.getAnnotation(TableName.class).value()).isEqualTo("agent_run_steps");
        assertThat(AgentToolConfirmation.class.getAnnotation(TableName.class).value()).isEqualTo("agent_tool_confirmations");

        assertThat(AgentRun.class.getDeclaredField("startedAt").getType()).isEqualTo(LocalDateTime.class);
        assertThat(AgentRunStep.class.getDeclaredField("finishedAt").getType()).isEqualTo(LocalDateTime.class);
        assertThat(AgentToolConfirmation.class.getDeclaredField("confirmedAt").getType()).isEqualTo(LocalDateTime.class);
        assertThat(AgentToolConfirmation.class.getDeclaredField("rejectedAt").getType()).isEqualTo(LocalDateTime.class);
        assertThat(AgentToolConfirmation.class.getDeclaredField("executedAt").getType()).isEqualTo(LocalDateTime.class);
    }

    @Test
    void mappersBindToExpectedEntities() {
        assertMapperEntity(AgentRunMapper.class, AgentRun.class);
        assertMapperEntity(AgentRunStepMapper.class, AgentRunStep.class);
        assertMapperEntity(AgentToolConfirmationMapper.class, AgentToolConfirmation.class);
    }

    @Test
    void migrationDefinesAgentPersistenceTablesAndRequiredFields() throws IOException {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V9__create_agent_persistence_tables.sql"));
        String confirmationSql = Files.readString(Path.of(
                "src/main/resources/db/migration/V10__extend_agent_tool_confirmations_audit_payload.sql"));

        assertThat(sql)
                .contains("CREATE TABLE IF NOT EXISTS agent_runs")
                .contains("CREATE TABLE IF NOT EXISTS agent_run_steps")
                .contains("CREATE TABLE IF NOT EXISTS agent_tool_confirmations")
                .contains("step_type")
                .contains("tool_name")
                .contains("request_json")
                .contains("response_json")
                .contains("error_message")
                .contains("started_at")
                .contains("finished_at")
                .contains("confirmation_id")
                .contains("confirmed_by")
                .contains("confirmed_at")
                .contains("CREATED/RUNNING/WAITING_CONFIRMATION/SUCCESS/FAILED/CANCELLED");
        assertThat(confirmationSql)
                .contains("tool_name")
                .contains("requested_by")
                .contains("rejected_by")
                .contains("rejected_at")
                .contains("executed_at")
                .contains("request_json")
                .contains("response_json")
                .contains("error_message");
    }

    private void assertMapperEntity(Class<?> mapperClass, Class<?> entityClass) {
        Type mapperType = mapperClass.getGenericInterfaces()[0];
        assertThat(mapperType).isInstanceOf(ParameterizedType.class);
        ParameterizedType parameterizedType = (ParameterizedType) mapperType;
        assertThat(parameterizedType.getRawType()).isEqualTo(BaseMapper.class);
        assertThat(parameterizedType.getActualTypeArguments()[0]).isEqualTo(entityClass);
    }
}
