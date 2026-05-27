# 剩余任务提示词 — 新对话使用

> 每个提示词在新对话中独立使用。使用时直接复制粘贴整个代码块内容。
> 使用前确保新对话的工作目录为 `D:\Java\Javaproject\ruanjianbei\backend`。

---

## 提示词 1：MvpFacade 去门面化（P1-1，预估 4.5 天）

```
先阅读以下三个文件，了解项目当前状态、架构规范和避坑指南：
- @D:/Java/Javaproject/ruanjianbei/backend/mvp_status_and_next_plan.md （重点读第 7 节"去门面化迁移计划"和第 3.1 节端点现状表）
- @D:/Java/Javaproject/ruanjianbei/backend/AGENTS.md
- @D:/Java/Javaproject/ruanjianbei/backend/soul.md

## 任务：MvpFacade 去门面化

将 `MvpFacadeController`（20 个端点）按以下方案迁移，最终删除 `MvpFacadeController.java`、`MvpFacadeService.java`、`MvpFacadeSupport.java` 三个文件（共 831 行）。

### 迁移方案

**阶段 1：创建专用 Controller（工单/仪表盘/用户）**

新建以下文件：

1. `src/main/java/com/it/g/aifix/controller/WorkOrderController.java`
   - 迁移 MvpFacadeController 中全部 7 个工单端点：
     - `GET /api/work-orders` → `WorkOrderService.list()`
     - `GET /api/work-orders/my` → `WorkOrderService.listByUser()` + `UserContextHolder`
     - `GET /api/work-orders/{id}` → `WorkOrderService.detail()`
     - `POST /api/work-orders` → `WorkOrderService.create()`
     - `POST /api/work-orders/smart-submit` → `WorkOrderService.smartSubmit()`
     - `POST /api/work-orders/summary` → `LanguageModelService.chat()` + `PromptTemplateService`
     - 工单审核队列（如有）
   - 统一加 `@Valid` 参数校验，统一返回 `ApiResponse<T>`
   - 需要 `@PreAuthorize` 的角色按 soul.md 规范添加

2. `src/main/java/com/it/g/aifix/controller/DashboardController.java` + `src/main/java/com/it/g/aifix/service/DashboardService.java`
   - 迁移 `GET /api/dashboard`
   - 从 `MvpFacadeService.dashboard()` 提取仪表盘聚合逻辑到 `DashboardService`
   - 注入：`WorkOrderMapper`、`KnowledgeDocumentMapper`、`DeviceMapper`、`TaskAlertMapper`、`ChatMessageMapper`
   - 确保 `calculateAvgResponseTime()` 和 `calculateDeviceHealth()` 两个计算方法一并迁移
   - 如果 DashboardService 代码超过 150 行，考虑拆一个 `DashboardAssembler` 辅助类

3. `src/main/java/com/it/g/aifix/controller/UserController.java`
   - 迁移 `GET /api/users`
   - 从 `MvpFacadeService` 提取用户列表查询逻辑（`UserMapper` + `UserRoleMapper` + `RoleMapper` 三表 JOIN）
   - 必须加 `@PreAuthorize("hasRole('ADMIN')")` 限制管理员访问

**阶段 2：并入已有 Controller（设备型号/SOP）**

4. 在 `DeviceController.java` 中新增：
   - `GET /api/equipment/models` — 从 `MvpFacadeController` 迁移，逻辑为 `DeviceMapper` 查 devices 表去重

5. 在 `SopController.java` 中新增：
   - `GET /api/workflow/repair-steps` — 查 `sop_templates` 表，解析 `content_json`
   - `POST /api/workflow/generate-guide` — LLM 生成维修指南（保留 LLM 失败时的硬编码兜底）

**阶段 3：消除重叠端点（审核/知识/Case/反馈）**

6. 删除 `MvpFacadeController` 中以下与已有 Controller 功能完全重叠的端点（前端实际调的是已有专用 Controller）：
   - `POST /api/knowledge` → 已有 `KnowledgeDocumentController`
   - `POST /api/cases` → 已有 `KnowledgeDocumentController`
   - `GET /api/audit/list` + approve/reject → 已有 `KnowledgeDocumentController`
   - `GET /api/feedback` + `POST /api/feedback/{id}` → 已有 `AiFeedbackController` / `AuditFeedbackController`
   - `POST /api/chat` → 已有 `AiController`（死代码，直接删除，不要迁移）

**阶段 4：清理门面层**

7. 确认所有 20 个端点已迁移或删除后，删除以下 3 个文件：
   - `src/main/java/com/it/g/aifix/controller/MvpFacadeController.java`
   - `src/main/java/com/it/g/aifix/service/MvpFacadeService.java`
   - `src/main/java/com/it/g/aifix/service/MvpFacadeSupport.java`

8. 将 `MvpFacadeSupport` 中的 5 个工具方法（`firstNonBlank`、`parseLong`、`parseInteger`、`parseBoolean`、`parseOptionalBoolean`）的存量调用替换为 `CommonUtils` 中的对应方法。`CommonUtils.java` 已存在于 `src/main/java/com/it/g/aifix/util/CommonUtils.java`，有 18 个静态方法。

9. 更新 `mvp_status_and_next_plan.md`：将 P1-1 标记为已完成，更新第 3.1 节（删除 MvpFacade 端点表，更新为各个新 Controller 的端点清单），更新第 7 节（标记去门面化完成）。

### 约束

- 严格遵循 soul.md 三层架构：Controller → Service → Mapper
- 不要改动前端代码
- 每个阶段完成后运行 `.\mvnw.cmd compile` 确认编译通过
- 迁移时不要改变 API 路径，保证前端调用不受影响
- 新 Controller 统一使用 `@RestController` + `@RequestMapping` + `@RequiredArgsConstructor`
- 如果某个 Service 方法需要从 MvpFacadeService 提取，完整复制逻辑后删除原方法
- 不要在一个 commit 中完成所有阶段，每阶段独立验证
```

---

## 提示词 2：Agent 动态规划（P1-7，预估 1-2 天）

```
先阅读以下三个文件，了解项目当前状态、架构规范和避坑指南：
- @D:/Java/Javaproject/ruanjianbei/backend/mvp_status_and_next_plan.md （重点读 C-6 和 P1-7）
- @D:/Java/Javaproject/ruanjianbei/backend/AGENTS.md
- @D:/Java/Javaproject/ruanjianbei/backend/soul.md

## 任务：Agent 动态规划

将 `AgentOrchestratorService.java` 中的固定 5 步执行计划升级为 LLM 驱动的动态工具选择。

### 当前状态

`AgentOrchestratorService.fixedPlan()`（约第 269 行）始终返回相同的 5 步计划：
1. knowledge_search → 2. device_lookup → 3. sop_lookup → 4. work_order_submit → 5. summarize

不会根据用户输入动态选择工具。比如用户只是问问题也会走 work_order_submit。

### 需要做的事

1. **在 AgentOrchestratorService 中实现动态规划方法**：
   - 新增 `dynamicPlan(String userQuery, String deviceModel)` 方法
   - 调用 `LanguageModelService.chat()` 或直接调用 Qwen API，使用 `planning_prompt.txt` 模板（位于 `src/main/resources/prompts/planning_prompt.txt`）
   - 模板变量：`{{tool_list}}`（可用工具列表）、`{{query}}`（用户输入）、`{{device_model}}`（设备型号）
   - 解析 LLM 返回的 JSON 数组（每个元素含 `tool` 和 `reason` 字段）
   - 如果 LLM 返回不可解析或调用失败，降级到当前的 `fixedPlan()`

2. **修改执行流程**：
   - 在 `executeRun()` 或等效的入口方法中，先调用 `dynamicPlan()` 获取工具列表
   - 动态工具列表替代原来的固定 5 步
   - SSE 事件（`step_started`、`step_finished`）中的步骤信息使用 LLM 返回的 `reason` 字段

3. **工具注册表对齐**：
   - 确保 `AgentToolRegistry` 中注册的工具名称与 `planning_prompt.txt` 中的 `{{tool_list}}` 占位符填充一致
   - 当前 4 个工具：`knowledge_search`、`device_lookup`、`sop_lookup`、`work_order_submit`
   - 构建 `tool_list` 字符串时列出工具名 + 简短描述

4. **日志与降级**：
   - LLM 规划调用成功/失败都要打 `log.info`/`log.warn`
   - 降级到 fixedPlan 时必须打 `log.warn`
   - 动态规划的超时时间设为 10 秒，超时也降级

5. **测试**：
   - 在 `AgentOrchestratorServiceTest` 中新增：
     - 正常 JSON 解析测试（模拟 LLM 返回 `[{"tool":"knowledge_search","reason":"需要检索知识"}]`）
     - 非法 JSON 降级测试
     - 空数组降级测试
     - LLM 返回不存在的工具名时的处理测试

### 约束

- 不要改动前端代码
- 不要修改 `planning_prompt.txt` 的结构（它已被 P1-6 外置），只能修改填充逻辑
- 完成后运行 `.\mvnw.cmd compile` + `.\mvnw.cmd test` 确认通过
- 更新 `mvp_status_and_next_plan.md`：将 P1-7 和 C-6 标记为已完成
```

---

## 提示词 3：补全核心模块单元测试（P1-10，预估 1 天）

```
先阅读以下三个文件，了解项目当前状态、架构规范和避坑指南：
- @D:/Java/Javaproject/ruanjianbei/backend/mvp_status_and_next_plan.md （重点读第 3.5 节"测试覆盖缺口"）
- @D:/Java/Javaproject/ruanjianbei/backend/AGENTS.md
- @D:/Java/Javaproject/ruanjianbei/backend/soul.md

## 任务：补全核心模块单元测试

为以下 4 个缺少独立测试的服务类编写单元测试。参考已有的测试风格（如 `WorkOrderServiceTest`、`AgentOrchestratorServiceTest`）。

### 需要补测的模块

1. **KnowledgeSearchService** （最高优先级）
   - 文件：`src/main/java/com/it/g/aifix/service/KnowledgeSearchService.java`
   - 测试文件：新建 `src/test/java/com/it/g/aifix/service/KnowledgeSearchServiceTest.java`
   - 需要覆盖：
     - `searchByEmbedding()` — Mock Milvus/向量检索，验证正常返回和空结果
     - `extractImageInsight()` — 验证图片描述提取（Mock 视觉模型调用）
     - 关键词搜索正常/空结果
     - 异常降级路径（模拟 Milvus 不可用时）

2. **SopService** （高优先级）
   - 文件：`src/main/java/com/it/g/aifix/service/SopService.java`
   - 测试文件：新建 `src/test/java/com/it/g/aifix/service/SopServiceTest.java`
   - 需要覆盖：
     - 按 ID 查询 SOP 模板
     - SOP 执行记录创建
     - `content_json` 解析

3. **DeviceService** （中优先级）
   - 文件：`src/main/java/com/it/g/aifix/service/DeviceService.java`
   - 测试文件：新建 `src/test/java/com/it/g/aifix/service/DeviceServiceTest.java`
   - 需要覆盖：
     - 设备列表查询
     - 设备型号去重查询
     - 设备 CRUD

4. **MvpFacadeService** （中优先级，如果 P1-1 去门面化未执行）
   - 文件：`src/main/java/com/it/g/aifix/service/MvpFacadeService.java`
   - 测试文件：新建 `src/test/java/com/it/g/aifix/service/MvpFacadeServiceTest.java`
   - 注意：如果去门面化已完成，此项跳过
   - 需要覆盖：
     - `calculateAvgResponseTime()` — 各种边界（空数据、单条数据、多条数据）
     - `calculateDeviceHealth()` — status 0/1/其他 + 有无 TaskAlert

### 测试风格要求

- 使用 JUnit 5 + Mockito（参考已有测试的 import 和注解风格）
- Mapper 层用 `@Mock`，Service 层用 `@InjectMocks`
- 不要使用 `@SpringBootTest`（避免启动整个上下文）
- 每个测试方法有断言（不要空骨架）
- 异常路径必须有测试覆盖
- 测试方法命名使用 `should_xxx_when_yyy` 或项目已有命名风格

### 约束

- 不要改动前端代码
- 不要修改被测试的 Service 类（除非发现 bug）
- 完成后运行 `.\mvnw.cmd test` 确认全部通过
- 更新 `mvp_status_and_next_plan.md`：将 P1-10 标记为已完成，更新第 3.5 节
```

---

## 提示词 4：后端小修小补合集（P2-1 + P2-5 + P2-10 + P2-11，预估 1 天）

```
先阅读以下三个文件，了解项目当前状态、架构规范和避坑指南：
- @D:/Java/Javaproject/ruanjianbei/backend/mvp_status_and_next_plan.md （重点读第 3.2、3.3 节的 P2 项目）
- @D:/Java/Javaproject/ruanjianbei/backend/AGENTS.md
- @D:/Java/Javaproject/ruanjianbei/backend/soul.md

## 任务：后端小修小补合集

以下 4 个小任务可以独立完成，没有相互依赖。

### 任务 A：HealthController 增加 MySQL 连接检查（P2-1）

文件：`src/main/java/com/it/g/aifix/controller/HealthController.java`（第 30 行附近）

- `health()` 方法当前硬编码 `application` 状态为 "UP"，仅检查 Redis
- 需要增加 MySQL 连接检查：
  - 注入 `javax.sql.DataSource`
  - 在 health() 中执行 `SELECT 1`（通过 DataSource 获取 Connection，执行简单查询）
  - MySQL 不通时 `database` 状态返回 `"DOWN"` + 脱敏错误信息
  - Redis 不通时 `redis` 状态返回 `"DOWN"`
  - 整体 `application` 状态：全部 UP 才 UP，否则 DEGRADED
- 不检查磁盘空间（与本项目无关）

### 任务 B：移除死代码 `/api/chat` 端点（P2-5）

文件：`src/main/java/com/it/g/aifix/controller/MvpFacadeController.java`（约第 98 行）

- 删除 `POST /api/chat` 端点方法
- 原因：前端实际使用 `AiController` 的 `/api/ai/chat` SSE 流式接口，`MvpFacadeController` 中的同步版本无人调用
- 注意：如果去门面化已执行，检查新 Controller 中是否有残留引用
- 如果 `MvpFacadeService` 中有对应的 `chat()` 方法也一并删除

### 任务 C：移除 V1/V5 重复 users 建表语句（P2-10）

- `V1` 和 `V5` Flyway 迁移中都有 `CREATE TABLE IF NOT EXISTS users`
- 找到两个文件，从 V5 中删除重复的 `users` 建表语句（保留其他内容）
- 注意：Flyway 迁移文件一旦执行过就不能修改其内容（校验和会变）。正确做法是新建一个迁移文件（如 `V15__cleanup_duplicate_ddl.sql`），仅做注释说明，不实际修改 V1/V5
- 实际做法：在 doc 或 mvp_status_and_next_plan.md 中记录这个历史问题，不修改已执行的迁移

### 任务 D：JSON 字段结构化（P2-11）

- 工单实体类（`WorkOrder`）有 12 个 JSON String 字段（如 `ai_steps_json`、`fault_detail_json` 等）
- 为这些字段添加 Jackson 序列化/反序列化注解或 MyBatis-Plus TypeHandler
- 具体方案：
  1. 检查 `WorkOrder.java` 中所有 `*_json` 字段
  2. 为每个字段定义对应的 Java POJO（如果尚未存在）
  3. 添加 `@TableField(typeHandler = JacksonTypeHandler.class)` 或自定义 TypeHandler
  4. 确保序列化/反序列化异常时有明确的错误信息（哪个字段、什么原因）
  5. 不要改变数据库已有数据的兼容性

### 约束

- 不要改动前端代码
- 4 个任务独立完成，每完成一个运行 `.\mvnw.cmd compile` 验证
- 全部完成后运行 `.\mvnw.cmd test` 确认无回归
- 更新 `mvp_status_and_next_plan.md`：将 P2-1/P2-5/P2-10/P2-11 标记为已完成
```

---

## 提示词 5：Agent 工具扩展（P2-6，预估 2-3 天）

```
先阅读以下三个文件，了解项目当前状态、架构规范和避坑指南：
- @D:/Java/Javaproject/ruanjianbei/backend/mvp_status_and_next_plan.md
- @D:/Java/Javaproject/ruanjianbei/backend/AGENTS.md
- @D:/Java/Javaproject/ruanjianbei/backend/soul.md

## 任务：Agent 工具扩展

当前 Agent 有 4 个工具（knowledge_search、device_lookup、sop_lookup、work_order_submit）。扩展 3 个新工具。

### 新增工具

1. **RepairHistoryLookupAgentTool** — 历史维修记录查询
   - 新建 `src/main/java/com/it/g/aifix/agent/tool/RepairHistoryLookupAgentTool.java`
   - 实现 `AgentTool` 接口（参考 `DeviceLookupAgentTool`）
   - 查询 `work_orders` 表中已完成的历史工单（按设备型号 + 故障类型模糊匹配）
   - 返回最近 5 条相关工单的摘要（工单号、故障描述、解决方案、完成时间）
   - 在 `AgentToolRegistry` 中注册为 `repair_history_lookup`

2. **SparePartsLookupAgentTool** — 备件库存查询
   - 新建 `src/main/java/com/it/g/aifix/agent/tool/SparePartsLookupAgentTool.java`
   - 如果项目中没有 `spare_parts` 表，先建表（Flyway 迁移）和对应的 Entity/Mapper/Service
   - 表字段建议：id、part_name、part_number、model_compatible（兼容型号）、stock_quantity、location、unit、updated_at
   - 工具有两个查询模式：
     - 按备件名称/编号精确查询
     - 按设备型号查询兼容备件
   - 返回库存 > 0 的备件信息（名称、编号、库存量、库位）
   - 在 `AgentToolRegistry` 中注册为 `spare_parts_lookup`

3. **WorkOrderHistoryLookupAgentTool** — 当前设备历史工单查询
   - 新建 `src/main/java/com/it/g/aifix/agent/tool/WorkOrderHistoryLookupAgentTool.java`
   - 查询同一设备型号的历史工单（不限于已完成，包含处理中和已关闭）
   - 用于 Agent 判断是否是重复故障
   - 返回最近 10 条工单（状态、故障描述、创建时间）
   - 在 `AgentToolRegistry` 中注册为 `work_order_history_lookup`

### 配套更新

- 更新 `planning_prompt.txt`（`src/main/resources/prompts/planning_prompt.txt`）：在可用工具列表中加入新工具描述
- 更新 `AgentOrchestratorService`：`fixedPlan()` 中加入新工具步骤（如果动态规划未实现）
- 如果有确认门控需求（如备件领用需要确认），在 `AgentToolConfirmationService` 中注册

### 约束

- 不要改动前端代码
- 严格遵循 `AgentTool` 接口规范
- 每个工具需要独立的单元测试
- 完成后运行 `.\mvnw.cmd compile` + `.\mvnw.cmd test`
```

---

## 提示词 6：生产加固（P2-8，预估 1 天）

```
先阅读以下三个文件，了解项目当前状态、架构规范和避坑指南：
- @D:/Java/Javaproject/ruanjianbei/backend/mvp_status_and_next_plan.md
- @D:/Java/Javaproject/ruanjianbei/backend/AGENTS.md （重点读生产启动安全契约）
- @D:/Java/Javaproject/ruanjianbei/backend/soul.md

## 任务：生产加固

在不改变业务逻辑的前提下，提升生产环境的安全性、可观测性和健壮性。

### 子任务

1. **密钥管理检查与加固**
   - 检查 `application-prod.yml` 或环境变量引用，确保所有敏感配置（`DASHSCOPE_API_KEY`、`JWT_SECRET`、`MILVUS_TOKEN`、数据库密码、Redis 密码等）都从环境变量读取
   - 检查 `application.yml` 和 `application-dev.yml` 中是否有硬编码密钥残留
   - 生产配置中打印配置源（不打印值）以便审计

2. **日志脱敏加固**
   - 全局搜索 `log.info`/`log.warn`/`log.error`/`log.debug` 中可能打印敏感信息的位置
   - 常见风险：打印完整请求体（含密码）、打印 API Key、打印 JWT Token
   - 对于需要打印的用户输入，截断到 200 字符
   - 创建一个 `LogSanitizer` 工具类，统一处理脱敏

3. **SQL 注入防护检查**
   - 全局搜索 MyBatis-Plus 中 `.last()` 方法的使用，确保没有拼接用户输入
   - 搜索 `${}` 动态 SQL（MyBatis 的 `$` 不做参数化），替换为 `#{}`
   - 如有必要，添加 SQL 注入单测验证

4. **全局异常处理加固**
   - 检查 `GlobalExceptionHandler` 是否覆盖了所有常见异常类型
   - 确保生产环境不返回堆栈信息（已有约定，验证是否真地生效）
   - 为未捕获异常添加通用处理（返回 500 + 脱敏错误信息 + 生成 traceId 便于排查）
   - traceId 可以通过 `UUID.randomUUID()` 生成并写入日志

5. **启动校验补充**
   - 检查 `application-prod.yml` 中的启动校验逻辑是否符合 AGENTS.md 中"生产启动安全契约"的 6 条要求
   - 补充遗漏的校验（如果有）
   - 校验失败时的错误信息只输出变量名，不输出真实值

### 约束

- 不要改动前端代码
- 不要改变业务逻辑
- 新增的日志脱敏不能丢失排查问题的关键信息（traceId 保留）
- 完成后运行 `.\mvnw.cmd compile` + `.\mvnw.cmd test`
```
