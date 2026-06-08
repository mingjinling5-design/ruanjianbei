# 数据库迁移 Runbook

> 适用范围：Aifix 后端生产 / 预发布环境的 MySQL 数据库迁移操作。  
> 权威依据：`AGENTS.md`、`application.yml`、`pom.xml`、`src/main/resources/db/migration/`。  
> 最后更新：2026-06-06。

---

## 1. Flyway 版本约束

| 项目 | 值 |
|---|---|
| Spring Boot | 3.3.13 |
| Flyway 版本 | **10.21.0**（`flyway-core` + `flyway-mysql` 同版本） |
| Java | 17 |

**关键约束：**

- Spring Boot 3.3.x **不兼容 Flyway 11+/12.x**。升级 Flyway 会导致 `NoSuchMethodError`（`cleanOnValidationError` 等方法已在 11.x 移除）。
- `flyway-core` 和 `flyway-mysql` 必须锁定在同一条 `10.x` 版本线，禁止混用不同大版本。
- 如需升级 Flyway，必须先验证与 Spring Boot 版本的兼容性矩阵，再同步升级两个依赖。

---

## 2. 当前迁移脚本清单

```
V1__create_chat_sessions_table.sql          — users、chat_sessions、chat_messages 基础表
V2__chat_session_schema_fix.sql             — 幂等修复：补 mode/status/source/user_id/metadata_json 列
V3__create_knowledge_document_images.sql    — knowledge_document_images 表
V4__extend_vector_index_tasks_for_document_pipeline.sql
V5__create_rag_core_tables.sql
V6__create_work_order_table.sql
V7__extend_knowledge_document_chunks_locator_metadata.sql
V8__add_chunk_source_location.sql
V9__create_agent_persistence_tables.sql
V10__extend_agent_tool_confirmations_audit_payload.sql
V11__extend_ai_feedback_classification.sql
V12__create_eval_run_tables.sql
V13__create_task_alerts.sql
V14__ensure_sop_and_audit_tables.sql
V15__create_frontend_integration_tables.sql
V16__remove_demo_knowledge_libraries.sql
V17__add_knowledge_document_metadata.sql
V18__approve_frontend_uploads_for_indexing.sql
V19__reset_vectors_for_text_embedding_v4.sql
V20__retry_image_vectors_after_shared_collection.sql
V21__retry_image_vectors_after_shared_schema.sql
V22__retry_image_vectors_after_chunk_text_truncate.sql
V23__retry_image_vectors_after_description_truncate.sql
V24__retry_image_descriptions_after_truncate.sql
```

**V2 特殊说明：** `V2__chat_session_schema_fix.sql` 是历史失败点的幂等修复脚本。它通过 `information_schema` 动态判断列是否存在，使用 `PREPARE/EXECUTE` 执行条件 DDL。`FlywayRepairConfig` 在启动时先执行 `repair()` 清除 V2 的历史失败标记，再执行 `migrate()`，确保新旧库均能平滑通过。

---

## 3. Spring Flyway 配置

```yaml
spring:
  flyway:
    enabled: true
    baseline-on-migrate: true    # 对已有表的旧库自动创建 baseline，不阻断启动
  datasource:
    url:      ${MYSQL_URL}
    username: ${MYSQL_USERNAME}
    password: ${MYSQL_PASSWORD}
```

- `baseline-on-migrate: true`：对未被 Flyway 管理过的旧库，自动以当前版本为 baseline，不会重复执行已有脚本。
- 应用启动时 `FlywayRepairConfig` 会自动执行 `repair()` + `migrate()`，**仅限应用内启动流程**。

---

## 4. 发布前备份

### 4.1 mysqldump 全库备份

```bash
mysqldump \
  -h <MYSQL_HOST> \
  -P <MYSQL_PORT> \
  -u ${MYSQL_USERNAME} \
  -p \
  --single-transaction \
  --routines \
  --triggers \
  --events \
  --set-gtid-purged=OFF \
  aifix \
  > aifix_backup_$(date +%Y%m%d_%H%M%S).sql
```

参数说明：

- `--single-transaction`：InnoDB 一致性快照，不锁表。
- `--routines --triggers --events`：包含存储过程、触发器、定时事件。
- `--set-gtid-purged=OFF`：避免恢复到非 GTID 环境时报错。

### 4.2 备份验证

```bash
# 检查备份文件非空且包含关键表
grep -c "CREATE TABLE" aifix_backup_*.sql
# 预期：>= 当前表数量（当前约 20+ 张表）

# 可选：恢复到测试库验证
mysql -h <TEST_HOST> -u ${MYSQL_USERNAME} -p aifix_test < aifix_backup_*.sql
```

### 4.3 备份存储

- 备份文件存储到独立于数据库服务器的持久化位置（如对象存储、NAS）。
- 保留最近 **3 份**备份，不得手动删除更早备份前未确认恢复可用性。

---

## 5. Flyway 操作执行方式

### 5.1 查看迁移状态：`flyway info`

```bash
# 使用 Maven 插件
mvn flyway:info \
  -Dflyway.url="${MYSQL_URL}" \
  -Dflyway.user="${MYSQL_USERNAME}" \
  -Dflyway.password="${MYSQL_PASSWORD}"

# 或使用 Flyway CLI
flyway -url="${MYSQL_URL}" -user="${MYSQL_USERNAME}" -password="${MYSQL_PASSWORD}" info
```

输出解读：

| 状态 | 含义 |
|---|---|
| `Success` | 已成功执行 |
| `Pending` | 待执行（新脚本） |
| `Failed` | 执行失败，需 repair 后重试 |
| `Baseline` | baseline 标记，不会重复执行 |

### 5.2 校验迁移脚本：`flyway validate`

```bash
mvn flyway:validate \
  -Dflyway.url="${MYSQL_URL}" \
  -Dflyway.user="${MYSQL_USERNAME}" \
  -Dflyway.password="${MYSQL_PASSWORD}"
```

校验内容：

- 已执行脚本的 checksum 是否与文件一致（防篡改/误改）。
- 是否存在缺失的中间版本脚本。
- **发布前必须执行**，失败则禁止继续。

### 5.3 执行迁移：`flyway migrate`

```bash
mvn flyway:migrate \
  -Dflyway.url="${MYSQL_URL}" \
  -Dflyway.user="${MYSQL_USERNAME}" \
  -Dflyway.password="${MYSQL_PASSWORD}"
```

执行规则：

- 按版本号顺序执行所有 `Pending` 状态的脚本。
- 脚本执行失败会中止，标记为 `Failed`，后续脚本不会执行。
- 生产环境**只通过应用启动自动触发 migrate**，不手动执行 CLI migrate（除非有明确运维需求）。

### 5.4 修复失败迁移：`flyway repair`

```bash
mvn flyway:repair \
  -Dflyway.url="${MYSQL_URL}" \
  -Dflyway.user="${MYSQL_USERNAME}" \
  -Dflyway.password="${MYSQL_PASSWORD}"
```

**repair 操作说明：**

- 清除 `flyway_schema_history` 表中状态为 `Failed` 的记录，使其可重新执行。
- 修正已执行脚本的 checksum 值（仅用于开发阶段脚本内容微调后的修正）。

---

## 6. repair 边界：不可滥用

| 场景 | 是否可用 repair | 说明 |
|---|---|---|
| V2 历史失败，需要重跑 | **可以** | 当前 `FlywayRepairConfig` 仅针对启动时自动修复此场景 |
| 脚本执行中途数据库断连 | **可以** | 清除失败标记后重试 |
| 想修改已执行的 V 脚本内容 | **不可以** | V（Versioned）脚本一旦执行成功不可修改；如需变更请新增 `R__` repeatable 脚本或新的 `V{N+1}` 脚本 |
| 想跳过某个失败脚本继续执行 | **不可以** | 必须修复失败脚本或提供替代脚本，不能用 repair 绕过 |
| 反复 repair 掩盖脚本质量问题 | **不可以** | 修复次数过多说明脚本本身有问题，应修复脚本 |

**原则：** repair 是应急手段，不是正常工作流。每次使用 repair 必须在变更记录中说明原因。

---

## 7. 失败回滚策略

### 7.1 代码回滚

```bash
# 回退到上一个稳定版本的 JAR
java -jar Aifix-<previous_version>.SNAPSHOT.jar
```

- 代码回滚后 Flyway 不会自动回退迁移（Flyway 不支持自动 downgrade）。
- 如果新迁移脚本只是**新增表/列**，旧代码兼容新结构，代码回滚即可恢复服务。
- 如果新迁移脚本**修改/删除了旧代码依赖的结构**，必须配合数据库恢复。

### 7.2 数据库备份恢复

```bash
# 1. 停止应用
systemctl stop aifix   # 或 kill 应用进程

# 2. 恢复数据库
mysql -h <MYSQL_HOST> -u ${MYSQL_USERNAME} -p aifix < aifix_backup_<timestamp>.sql

# 3. 验证恢复结果
mysql -h <MYSQL_HOST> -u ${MYSQL_USERNAME} -p -e "SHOW TABLES;" aifix

# 4. 启动旧版本应用
java -jar Aifix-<previous_version>.SNAPSHOT.jar
```

**注意：** 恢复备份会丢失备份时刻之后的所有数据。必须评估数据丢失影响。

### 7.3 人工补偿

当备份恢复导致数据丢失时，需要人工补偿：

1. 从应用日志中提取备份后产生的业务数据（如有审计日志、操作记录）。
2. 通过数据库 binlog 提取增量变更（如果 binlog 保留且可用）。
3. 手动重放关键业务操作（用户重新登录、重新提交工单等）。
4. 记录补偿操作到变更台账，供事后审计。

### 7.4 回滚决策流程

```
迁移失败
  │
  ├─ 应用未启动（migrate 阶段失败）
  │     → 修复脚本 → 重新 deploy
  │     → 无法快速修复 → 代码回滚 + 数据库恢复
  │
  ├─ 应用已启动但功能异常
  │     → 判断新迁移是否破坏性（DROP/ALTER 改列类型等）
  │     ├─ 非破坏性 → 代码回滚（新结构兼容旧代码）
  │     └─ 破坏性 → 停应用 → 数据库恢复 → 旧代码启动
  │
  └─ 应用运行正常但数据不一致
        → 评估影响范围
        ├─ 可人工修复 → 编写修复 SQL → 人工执行 → 验证
        └─ 影响面大 → 停应用 → 数据库恢复
```

---

## 8. 新增迁移脚本命名规范

### 8.1 版本化脚本（Versioned）

```
V{序号}__{描述}.sql
```

- 序号：递增整数，当前最大为 `V24`，下一个为 `V25`。
- 描述：小写字母 + 下划线，简明描述变更内容。
- 分隔符：**双下划线** `__` 分隔序号和描述。
- **V 脚本一旦执行成功，不可修改内容。**

示例：

```
V25__add_document_review_status.sql
V26__create_knowledge_tags_table.sql
```

### 8.2 可重复脚本（Repeatable）

```
R__{描述}.sql
```

- 当文件内容 checksum 变化时自动重新执行。
- 适用于视图、存储过程、函数等可重建对象。
- **不适用于 CREATE TABLE / ALTER TABLE 等不可重复执行的 DDL。**

### 8.3 禁止事项

- 禁止修改已执行的 `V` 脚本文件内容（会导致 checksum 不匹配，validate 失败）。
- 禁止使用 `V{已有版本号}__新描述.sql` 覆盖旧脚本。
- 禁止在同一脚本中混合不同业务域的 DDL。
- 禁止在脚本中硬编码数据库名（使用 `DATABASE()` 函数或不指定库名）。

### 8.4 脚本编写要求

- **幂等性**：尽量使用 `CREATE TABLE IF NOT EXISTS`、`ALTER TABLE ... ADD COLUMN IF NOT EXISTS`（MySQL 8.x 不原生支持后者，需用 `information_schema` + `PREPARE` 动态判断，参考 `V2` 写法）。
- **原子性**：单个脚本完成一个逻辑变更单元，不要拆成多个脚本做同一件事。
- **可逆性**：在脚本头部注释说明回滚方式（虽 Flyway 不自动回滚，但人工回滚时需要参考）。

```sql
-- 回滚方式：ALTER TABLE xxx DROP COLUMN IF EXISTS new_col;

ALTER TABLE xxx ADD COLUMN new_col VARCHAR(100) NULL DEFAULT '' COMMENT '说明';
```

---

## 9. 发布检查清单

### 发布前

- [ ] 本次包含的迁移脚本已通过 Code Review。
- [ ] 新增 `V{N}__*.sql` 文件编号连续，无跳号。
- [ ] 所有 `V` 脚本未修改已执行的历史文件内容。
- [ ] 脚本已在本地 Docker 环境 `flyway validate` + `flyway migrate` 通过。
- [ ] 脚本已在模拟旧库（含历史数据）环境验证可平滑升级。
- [ ] 生产数据库已完成 `mysqldump` 全量备份，备份文件已验证。
- [ ] 备份文件已存储到独立于数据库服务器的位置。
- [ ] 已确认回滚方案（代码回滚 or 数据库恢复 or 两者）。
- [ ] 已通知 DBA / 运维本次迁移的预期执行时间和影响范围。

### 发布中

- [ ] 停止旧版本应用实例。
- [ ] 部署新版本应用（启动时自动执行 `repair()` + `migrate()`）。
- [ ] 检查应用启动日志，确认 Flyway migrate 无 Failed 状态。
- [ ] 执行 `mvn flyway:info` 确认所有脚本状态为 `Success`。
- [ ] 验证核心业务功能（登录、聊天、知识检索、工单）。

### 发布后

- [ ] 监控应用日志 15 分钟，无数据库相关异常。
- [ ] 确认 `flyway_schema_history` 表记录完整。
- [ ] 保留本次备份至少 7 天。
- [ ] 更新变更台账。

---

## 10. 风险说明

| 风险 | 影响 | 缓解措施 |
|---|---|---|
| Flyway 版本升级到 11+ | 启动直接报错 `NoSuchMethodError` | 锁定 `10.21.0`，升级前验证兼容性 |
| 已执行的 V 脚本被误改 | validate 失败，无法启动 | Git 保护分支 + CI 校验 |
| 迁移脚本未覆盖旧库场景 | 旧库升级失败 | 用含历史数据的测试库预验证 |
| `repair()` 被滥用掩盖问题 | 脚本质量下降，生产隐患 | 每次 repair 需记录原因并 Review |
| 备份恢复丢失增量数据 | 用户数据丢失 | 保留 binlog + 人工补偿流程 |
| `baseline-on-migrate` 误触发 | 跳过应执行的脚本 | 仅用于已人工确认表结构一致的旧库 |
| 大表 ALTER 导致锁表 | 业务中断 | 大表变更使用 `pt-online-schema-change` 或 `gh-ost` |

---

## 11. Docker 开发环境说明

开发环境通过 `docker-compose.yml` 启动 MySQL，`docker/mysql/init-user.sh` 负责：

1. 创建数据库 `aifix`（`utf8mb4` + `utf8mb4_0900_ai_ci`）。
2. 创建应用用户并授权。
3. 使用 `caching_sha2_password` 认证插件（MySQL 8.4 兼容）。

**注意：** MySQL 8.4 容器不要通过 `command` 传入 `--default-authentication-plugin`，该参数已废弃且会导致容器启动失败。认证配置通过 `init-user.sh` 显式指定。

---

## 12. 生产环境数据库连接

所有数据库操作均通过环境变量配置，**不硬编码密码**：

```bash
export MYSQL_URL="jdbc:mysql://<host>:<port>/aifix?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
export MYSQL_USERNAME="<username>"
export MYSQL_PASSWORD="<password>"
```

Flyway CLI / Maven 插件操作时同样通过上述环境变量传入连接参数。
