# P2 任务提示词集（答辩后持续建设）

> **使用说明**：每个任务提示词可直接复制粘贴到新的 Claude Code 对话窗口中使用。
> **前置条件**：P0 和 P1 任务全部完成后才开始执行 P2 任务。

---

## P2-1：HealthController 增加 MySQL 连接检查

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md`

---

## 角色
你是负责系统可观测性的 SRE 工程师。

## 问题描述
`D:\Java\Javaproject\ruanjianbei\backend\src\main\java\com\it\g\aifix\controller\HealthController.java`
`health()` 方法硬编码 application 状态为 "UP"，仅检查 Redis，不检查 MySQL。

## 修复方案
注入 `DataSource` 或 `JdbcTemplate`，在 health 方法中执行 `SELECT 1` 检查数据库连通性：
```java
try {
    jdbcTemplate.queryForObject("SELECT 1", Integer.class);
    dbStatus = "UP";
} catch (Exception e) {
    dbStatus = "DOWN: " + e.getMessage();
}
```
返回格式增加 `mysql` 键。

## 完成标准
- [ ] health 端点返回 application、redis、mysql 三个组件的状态
- [ ] MySQL 不可达时 mysql.status 为 "DOWN"
- [ ] 不暴露连接字符串或密码
```

---

## P2-2：前端管理员 CRUD 按钮接入后端 API

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`（注意前端改动纪律）
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md`

---

## 角色
你是前端工程师（Vue 3 + Element Plus）。

## 任务
`D:\Java\Javaproject\ruanjianbei\frontend\src\views\AdminSiteView.vue` 中多个按钮无 click handler。

### 需要补齐的处理函数
1. "新增用户"按钮 → 弹窗表单，调用 `api.register()` 或新增 `POST /api/users` 端点
2. "编辑"/"停用"按钮 → 调用后端用户更新接口（需新增 `PUT /api/users/{id}` 或 `PATCH`）
3. "新增设备"按钮 → 弹窗表单，调用 `POST /api/devices`
4. "维护"按钮 → 跳转设备详情页或弹窗
5. "查看"/"分派"按钮 → 跳转工单详情

### 后端可能需要新增的端点
- `PUT /api/users/{id}` — 更新用户信息
- `PATCH /api/users/{id}/status` — 启用/停用用户

## 完成标准
- [ ] 所有按钮有 click handler 并调用真实 API
- [ ] 操作成功后刷新列表数据
- [ ] 不修改 UI 样式和 DOM 结构
```

---

## P2-3：知识库查看/编辑/删除按钮接入后端 API

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md`

---

## 角色
你是前端工程师。

## 任务
`D:\Java\Javaproject\ruanjianbei\frontend\src\views\KnowledgeView.vue` 行 25-28，三个按钮无 click handler。

### 修复
1. "查看" → 打开新窗口或弹窗，调用 `/api/knowledge/documents/{id}/viewer`
2. "编辑" → 弹窗编辑文档元数据（标题、分类等），调用 `PUT /api/knowledge/documents/{id}`
3. "删除" → 确认对话框，调用 `DELETE /api/knowledge/documents/{id}`（需后端支持软删除）

### 后端可能需要新增
- `PUT /api/knowledge/documents/{id}` — 更新文档元数据
- `DELETE /api/knowledge/documents/{id}` — 软删除文档

## 完成标准
- [ ] 三个按钮均有 click handler
- [ ] 查看按钮能打开文档查看器
- [ ] 删除前有确认对话框
- [ ] 不修改 UI 样式和 DOM 结构
```

---

## P2-4：ChatResult 类型与后端 SSE 事件对齐

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md`

---

## 角色
你是前端工程师。

## 问题
`D:\Java\Javaproject\ruanjianbei\frontend\src\types\index.ts` 行 89-99，`ChatResult` 包含 `judgement`、`possibleCauses`、`riskLevel` 等后端 SSE 不返回的字段。
`UserSiteView.vue` 的 `buildAssistantReply` 检查这些字段构造格式化回复。

## 修复
1. 将后端不返回的字段标记为可选（加 `?`）
2. `buildAssistantReply` 中检查字段是否存在，不存在则直接显示 SSE 纯文本
3. 保留字段定义（前端展示层可能仍需要），但不要因为字段缺失而显示空白

## 完成标准
- [ ] ChatResult 中 mock-only 字段标记为可选
- [ ] 纯文本 AI 回复能正常显示
- [ ] 不修改 UI 样式
```

---

## P2-5：移除 /api/chat 死代码端点

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md`

---

## 角色
你是后端工程师。

## 任务
`MvpFacadeController.java` 行 98-102，`POST /api/chat` 端点与 `AiController` 的 `POST /api/ai/chat` 并存，前端只用后者。

## 修复
1. 确认前端没有任何地方调用 `/api/chat`（grep 搜索）
2. 如果确认无调用，删除 MvpFacadeController 中的 `chat()` 方法
3. 如 MvpFacadeService 中的 `chat()` 方法也无其他调用者，一并删除

## 完成标准
- [ ] `/api/chat` 端点已移除或标记 @Deprecated
- [ ] 编译通过
- [ ] 前端功能不受影响
```

---

## P2-6：Agent 工具扩展

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`
2. `D:\Java\Javaproject\ruanjianbei\backend\mvp_status_and_next_plan.md`（第 2.6 节 Agent 编排）
3. `D:\Java\Javaproject\ruanjianbei\backend\soul.md`

---

## 角色
你是 AI Agent 架构师。

## 目标
为 Agent 编排系统增加更多工具，丰富能力边界。

### 新增工具（参考现有 AgentTool 接口和实现）
1. **MaintenanceHistoryAgentTool** — 查询历史维修记录（按设备型号/时间范围）
2. **SparePartsAgentTool** — 查询备件库存（需要新增备件表或对接外部系统）
3. **WorkOrderAnalysisAgentTool** — 分析历史工单趋势（故障频率、平均修复时间）

### 实现步骤
1. Read `D:\Java\Javaproject\ruanjianbei\backend\src\main\java\com\it\g\aifix\agent\tool\AgentTool.java` 了解接口
2. Read 一个现有工具实现（如 `KnowledgeSearchAgentTool.java`）学习模式
3. 为每个新工具创建实现类，注册到 `AgentToolRegistry`
4. 如果 P1-7（动态规划）已完成，新工具会自动被 LLM 规划器选择

## 完成标准
- [ ] 每个新工具有独立的实现类
- [ ] 工具已注册到 AgentToolRegistry
- [ ] 工具有对应的单元测试
- [ ] 不修改现有工具的行为
```

---

## P2-7：离线评测流水线与 CI 自动回归

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`
2. `D:\Java\Javaproject\ruanjianbei\backend\scripts\run-quality-regression.ps1` — 已有的回归脚本
3. `D:\Java\Javaproject\ruanjianbei\backend\doc\quality_regression.md`

---

## 角色
你是 DevOps / CI 工程师。

## 目标
将现有的 `run-quality-regression.ps1` 集成到 CI 流程中，支持自动回归。

### 步骤
1. 创建 `.github/workflows/quality-regression.yml`（如使用 GitHub Actions）
2. 在 CI 中启动后端 Docker Compose
3. 等待服务就绪
4. 运行回归脚本
5. 将结果输出为 CI artifact

## 完成标准
- [ ] CI 配置文件已创建
- [ ] 每次 PR 自动运行回归测试
- [ ] 回归失败时 CI 标记为失败
```

---

## P2-8：生产加固

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`
2. `D:\Java\Javaproject\ruanjianbei\backend\doc\production_deployment_runbook.md`
3. `D:\Java\Javaproject\ruanjianbei\backend\soul.md`

---

## 角色
你是负责生产环境的 SRE 工程师。

## 目标
完善生产环境部署和运维能力。

### 需要完成的事项
1. **密钥管理**：确认所有敏感配置通过环境变量注入，文档中列出完整环境变量清单
2. **日志采集**：配置 logback 输出 JSON 格式日志，便于 ELK/Loki 采集
3. **监控告警**：接入 Prometheus metrics（Spring Boot Actuator 已有），配置关键指标告警
4. **容器健康检查**：Docker Compose 中添加 healthcheck 配置
5. **优雅停机**：确认 Spring Boot graceful shutdown 配置

## 完成标准
- [ ] 环境变量清单文档完整
- [ ] Docker Compose 包含 healthcheck
- [ ] Actuator metrics 端点可访问
- [ ] 日志格式为 JSON
```

---

## P2-9：LoongArch 架构兼容性验证

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\soul.md`（部署目标：LoongArch + 银河麒麟 V10/V11）

---

## 角色
你是负责跨平台兼容性的系统工程师。

## 目标
验证项目在 LoongArch 架构下的兼容性。

### 需要验证的依赖
1. **JDK 17**：是否有 LoongArch 构建（OpenJDK 有 loongarch64 移植）
2. **MySQL 8.x**：是否有 LoongArch Docker 镜像
3. **Redis**：是否有 LoongArch Docker 镜像
4. **PDFBox**：纯 Java，应无架构问题
5. **Apache POI**：纯 Java，应无架构问题
6. **Milvus Java SDK**：纯 Java gRPC，应无架构问题
7. **Docker 本身**：银河麒麟是否支持 Docker

### 输出
编写 `doc/loongarch_compatibility_report.md`，列出每个依赖的兼容性状态和替代方案。

## 完成标准
- [ ] 兼容性报告文档已创建
- [ ] 每个关键依赖有明确的兼容/不兼容/需验证状态
- [ ] 不兼容的依赖有替代方案
```

---

## P2-10：移除 V1/V5 重复 users 建表语句

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`（Flyway 相关约束）

---

## 角色
你是数据库工程师。

## 问题
`V1__create_chat_sessions_table.sql` 和 `V5__create_rag_core_tables.sql` 都包含 `CREATE TABLE IF NOT EXISTS users`，重复定义。

## 修复
由于 Flyway 迁移是不可变的（已执行的迁移不能修改），有两种方案：
1. **不修改已有迁移**（推荐）：接受重复存在，因为 `IF NOT EXISTS` 确保幂等
2. **创建 V15 清理迁移**：添加注释说明重复原因

## 完成标准
- [ ] 记录重复原因
- [ ] 不修改 V1 或 V5 文件
```

---

## P2-11：JSON 字段结构化

```
## 前置阅读
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md`
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md`

---

## 角色
你是后端工程师。

## 问题
`WorkOrder.java` 有 12 个 JSON String 字段（ai_steps_json、ai_sop_json 等），无序列化校验。一个序列化错误会静默损坏数据。

## 修复方案
1. 为 JSON 字段创建类型安全的 getter/setter，在 setter 中做 JSON 格式校验
2. 或使用 MyBatis-Plus 的 `@TableField(typeHandler = JacksonTypeHandler.class)` 自动序列化
3. 在 Service 层的写入点增加 try-catch，序列化失败时记录日志并拒绝写入

## 完成标准
- [ ] JSON 字段写入时有格式校验
- [ ] 序列化失败时有明确的错误日志
- [ ] 不改变数据库表结构
```
