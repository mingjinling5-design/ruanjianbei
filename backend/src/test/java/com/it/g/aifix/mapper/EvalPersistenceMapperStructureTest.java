package com.it.g.aifix.mapper;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.it.g.aifix.entity.EvalRun;
import com.it.g.aifix.entity.EvalRunItem;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class EvalPersistenceMapperStructureTest {

    @Test
    void entitiesUseExpectedTableNamesAndTypes() throws NoSuchFieldException {
        assertThat(EvalRun.class.getAnnotation(TableName.class).value()).isEqualTo("eval_runs");
        assertThat(EvalRunItem.class.getAnnotation(TableName.class).value()).isEqualTo("eval_run_items");

        assertThat(EvalRun.class.getDeclaredField("passRate").getType()).isEqualTo(BigDecimal.class);
        assertThat(EvalRun.class.getDeclaredField("startedAt").getType()).isEqualTo(LocalDateTime.class);
        assertThat(EvalRunItem.class.getDeclaredField("actualAnswer").getType()).isEqualTo(String.class);
        assertThat(EvalRunItem.class.getDeclaredField("scoresJson").getType()).isEqualTo(String.class);
    }

    @Test
    void mappersBindToExpectedEntities() {
        assertMapperEntity(EvalRunMapper.class, EvalRun.class);
        assertMapperEntity(EvalRunItemMapper.class, EvalRunItem.class);
    }

    @Test
    void migrationDefinesEvalRunTablesAndRequiredFields() throws IOException {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V12__create_eval_run_tables.sql"));

        assertThat(sql)
                .contains("CREATE TABLE IF NOT EXISTS eval_runs")
                .contains("CREATE TABLE IF NOT EXISTS eval_run_items")
                .contains("total")
                .contains("passed")
                .contains("failed")
                .contains("pass_rate")
                .contains("min_pass_rate")
                .contains("actual_answer")
                .contains("actual_sources_json")
                .contains("scores_json")
                .contains("failure_reason")
                .contains("case_id")
                .contains("CONSTRAINT fk_eval_items_run");
    }

    private void assertMapperEntity(Class<?> mapperClass, Class<?> entityClass) {
        Type mapperType = mapperClass.getGenericInterfaces()[0];
        assertThat(mapperType).isInstanceOf(ParameterizedType.class);
        ParameterizedType parameterizedType = (ParameterizedType) mapperType;
        assertThat(parameterizedType.getRawType()).isEqualTo(BaseMapper.class);
        assertThat(parameterizedType.getActualTypeArguments()[0]).isEqualTo(entityClass);
    }
}
