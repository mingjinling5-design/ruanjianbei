# P0 任务提示词集（答辩验收前必须完成）

> **使用说明**：每个任务提示词可直接复制粘贴到新的 Claude Code 对话窗口中使用。
> 每条提示词已内置项目基础文件引用，无需额外提供上下文。

---

## 基础文件引用说明

每条提示词开头均要求 AI 先阅读以下三份权威文件，建立项目全局认知：

- **`AGENTS.md`**：AI 动态备忘录与错题本，包含所有历史踩坑记录和微观契约
- **`mvp_status_and_next_plan.md`**：项目状态总览，包含已完成能力、问题清单和优先级排序
- **`soul.md`**：项目定位、技术栈约束（Java 17 / Spring Boot / MyBatis-Plus / MySQL）、工程规范

---

## P0-1：修复 MvpFacadeController 6 个桩端点，接入真实数据库

```
## 前置阅读

请先阅读以下三份文件，建立项目全局认知：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录与微观契约
2. `D:\Java\Javaproject\ruanjianbei\backend\mvp_status_and_next_plan.md` — 项目状态总览（重点看第 3.1 节后端桩代码清单）
3. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束与工程规范

---

## 角色
你是本项目的高级后端工程师，熟悉 Spring Boot 3.3.13 + MyBatis-Plus + MySQL 技术栈。

## 任务背景
`MvpFacadeService.java` 中有 6 个方法返回硬编码 Mock 数据，答辩演示时会暴露"假数据"问题，需要替换为真实数据库查询或委托给已有的 Service。

项目已有的真实 Service：
- `DeviceService` — 设备 CRUD（`devices` 表）
- `KnowledgeDocumentService` — 知识文档上传、列表、审核
- `KnowledgeSearchService` / `HybridRetrievalService` — 混合检索
- `AiFeedbackService` — AI 反馈提交与查询
- `UserMapper` — 用户表（`users`）
- `WorkOrderService` — 工单 CRUD（`work_order` 表）
- `RagOrchestratorService` — RAG 编排

统一响应格式：`ApiResponse<T>`，通过 `ApiResponse.success(data)` 包装。

## 需要修复的 6 个方法

### 1. `dashboard()` (MvpFacadeService.java line 26)
**当前**：返回硬编码 Map（"待处理工单:18"、"知识文档:126" 等虚构数字）
**预期**：
- 从 `WorkOrderMapper` 查询待处理工单数量（status != '已完成'）
- 从 `KnowledgeDocumentMapper` 查询知识文档总数
- 从 `DeviceMapper` 查询设备列表，构造 assets 数组
- 保留现有 `auditList("all")` 调用获取 todos
- 统计字段：stats、todos、days、bars（最近7天工单创建数，如查询复杂可先用空数组占位）、assets、risks

### 2. `equipmentModels()` (line 42)
**当前**：返回固定 3 条（DX-2025、RB-410、VF-800）
**预期**：查询 `devices` 表，返回 `List<Map>` 格式：
```java
Map.of("label", device.getDeviceName(),
       "value", device.getDeviceCode(),
       "type", device.getCategory() != null ? device.getCategory() : "",
       "level", "")
```

### 3. `multimodalSearch(String text)` (line 46)
**当前**：返回固定 2 条搜索结果
**预期**：注入 `KnowledgeSearchService` 或 `UnifiedKnowledgeSearchService`，将返回的搜索结果转换为前端需要的 Map 格式（title、desc、tags）。搜索结果为空时返回空列表，不要硬编码兜底数据。

### 4. `uploadKnowledge()` (line 97)
**当前**：返回 `Map.of("id","K-NEW",...)`，不写数据库
**预期**：
- **方案 A（推荐）**：修改 Controller 方法签名，增加 `@RequestParam MultipartFile file` 和元数据参数，委托给 `KnowledgeDocumentService.upload()`
- **方案 B**：如果前端不通过此端点上传，则将此端点改为返回 `ApiResponse.error(400, "请使用 /api/knowledge/documents/upload 上传文档")`

### 5. `uploadCase()` (line 101)
**当前**：返回 `Map.of("id","A-NEW",...)`，不写数据库
**预期**：
- **方案 A（推荐）**：暂时委托给 `KnowledgeDocumentService`，将案例作为文档上传，复用审核流程
- **方案 B**：返回 `ApiResponse.error(501, "案例提交功能暂未开放")`

### 6. `submitFeedback(String id)` (Controller line 159-162)
**当前**：Controller 直接返回 `Map.of("id",id,"status","已提交")`，完全绕过 Service 层
**预期**：委托给 `AiFeedbackService`。如无对应方法，新增 `processFeedback(Long id, String status)` 方法更新 `ai_feedbacks` 表。

## 执行步骤
1. 先 Read `MvpFacadeService.java`、`MvpFacadeController.java` 全文
2. Read 已有 Service（DeviceService、KnowledgeDocumentService、KnowledgeSearchService、AiFeedbackService）了解可用方法
3. 为 MvpFacadeService 注入新的依赖（构造函数注入）
4. 逐个修改 6 个方法
5. 同步修改 Controller 中 `submitFeedback` 的内联实现

## 完成标准
- [ ] `dashboard()` 从数据库聚合真实统计
- [ ] `equipmentModels()` 从 devices 表查询
- [ ] `multimodalSearch()` 委托给真实检索 Service
- [ ] `uploadKnowledge()` 或改为真实上传或返回明确错误
- [ ] `uploadCase()` 或委托知识文档或返回 501
- [ ] `submitFeedback()` 委托给 AiFeedbackService
- [ ] 所有修改编译通过，不引入新的硬编码 Mock 数据

## 风险提示
- ⚠️ 不要修改已正常工作的 `workOrders()`、`workOrderDetail()`、`createWorkOrder()`、`smartSubmitWorkOrder()`、`chat()` 等方法
- ⚠️ 保持返回类型兼容，前端依赖 `Map<String, Object>` 和 `Map<String, String>` 格式
- ⚠️ 修改前确认 `devices` 表中确实有数据（DemoDataInitializer 会注入 3 条）
```

---

## P0-2：为 HybridRetrievalService/RagOrchestratorService 静默异常添加日志

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责系统可观测性的 SRE 工程师。

## 问题描述
`HybridRetrievalService.java` 中有 7 个 `safe*()` 方法（行 191-252），每个 catch 块都是：
```java
catch (Exception exception) {
    return List.of();  // 完全吞掉异常，零日志
}
```
当 Milvus 不可达或 DashScope 认证失败时，用户只看到空结果，运维日志中零错误信息。

同样的问题存在于：
- `RagOrchestratorService.java` 的 `retrieve()` 方法（约行 63）
- `KnowledgeSearchService.java` 的 `extractImageInsight()` 方法（约行 119）
- `AgentController.java` 的 `SseAgentRunEventSink.emit()` 方法（约行 118）

## 修复要求

### HybridRetrievalService 7 个方法
在每个 catch 块添加 `log.warn`：
```java
catch (Exception exception) {
    log.warn("文本向量检索失败(query={},topK={}): {} - {}",
             query != null && query.length() > 50 ? query.substring(0, 50) + "..." : query,
             topK,
             exception.getClass().getSimpleName(),
             exception.getMessage());
    return List.of();
}
```

### RagOrchestratorService.retrieve()
```java
catch (Exception exception) {
    log.warn("RAG 检索编排失败: {} - {}",
             exception.getClass().getSimpleName(),
             exception.getMessage());
    return HybridRetrievalResponse.empty();
}
```

### KnowledgeSearchService.extractImageInsight()
```java
catch (Exception exception) {
    log.warn("图片洞察提取失败: {} - {}",
             exception.getClass().getSimpleName(),
             exception.getMessage());
    return null;
}
```

### AgentController.SseAgentRunEventSink.emit()
```java
catch (Exception exception) {
    log.warn("SSE 事件发送失败(runId={}): {} - {}",
             runId,
             exception.getClass().getSimpleName(),
             exception.getMessage());
    try {
        emitter.send(SseEmitter.event().name("error")
            .data(Map.of("error", "连接异常断开")));
    } catch (Exception ignored) {}
    emitter.complete();
}
```

## 完成标准
- [ ] HybridRetrievalService 7 个 safe*() 方法都有 log.warn
- [ ] RagOrchestratorService.retrieve() 有 log.warn
- [ ] KnowledgeSearchService.extractImageInsight() 有 log.warn
- [ ] AgentController emit() 有 log.warn
- [ ] 每个类顶部有 Logger 声明（`@Slf4j` 或 `private static final Logger log = ...`）
- [ ] 不改变原有的降级返回行为

## 风险提示
- ⚠️ 用 `log.warn` + `{}` 占位符，不要用 `log.error` + 完整堆栈
- ⚠️ 日志中不输出完整堆栈，只用 `exception.getMessage()`
- ⚠️ 不要改变任何方法的返回行为，只添加日志
```

---

## P0-3：前端关闭默认 Mock 模式

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录（特别注意"前端改动纪律"）
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责前端联调的前端工程师（Vue 3 + Vite）。

## 问题描述
`D:\Java\Javaproject\ruanjianbei\frontend\src\api\modules.ts` 第 29 行：
```typescript
const useMock = import.meta.env.VITE_USE_MOCK !== 'false'
```
默认 `VITE_USE_MOCK` 未设置时，所有 API 走 mock 层，完全不连后端。

## 修复步骤

### 步骤 1：修改默认值
将第 29 行改为：
```typescript
const useMock = import.meta.env.VITE_USE_MOCK === 'true'
```

### 步骤 2：创建 `D:\Java\Javaproject\ruanjianbei\frontend\.env`
```env
VITE_USE_MOCK=false
VITE_API_BASE_URL=/api
```

### 步骤 3：创建 `D:\Java\Javaproject\ruanjianbei\frontend\.env.development`
```env
VITE_USE_MOCK=false
VITE_API_BASE_URL=/api
```

### 步骤 4：创建 `D:\Java\Javaproject\ruanjianbei\frontend\.env.mock`
```env
VITE_USE_MOCK=true
```

### 步骤 5：在 `package.json` 的 scripts 中添加
```json
"dev:mock": "vite --mode mock"
```

## 完成标准
- [ ] `modules.ts` 第 29 行逻辑反转，默认走真实后端
- [ ] `.env` 文件存在且包含 `VITE_USE_MOCK=false`
- [ ] `npm run dev` 默认连真实后端
- [ ] `npm run dev:mock` 可切换为 mock 模式

## 风险提示
- ⚠️ AGENTS.md 约定：**严禁修改 Vue 组件的 UI、样式和 DOM 结构**，只改数据获取逻辑
- ⚠️ 修改后前端直接连后端，后端未启动时页面会报错，确保 Docker Compose 先启动
```

---

## P0-4：修复前端 API 路径不一致

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 历史踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\mvp_status_and_next_plan.md` — 问题清单第 3.4 节前端问题
3. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责前后端对齐的全栈工程师。

## 问题清单

### 问题 1：Experience API 路径不存在
**前端调用**（`D:\Java\Javaproject\ruanjianbei\frontend\src\api\modules.ts` 行 267-276）：
- `POST /api/experiences` → submitExperience
- `GET /api/experiences` → getExperienceSubmissions
- `POST /api/experiences/{id}/approve` → approveExperience
- `POST /api/experiences/{id}/reject` → rejectExperience

**后端实际路由**（`MvpFacadeController`）：
- `GET /api/audit/list` → 审核列表
- `POST /api/audit/{id}/approve` → 审核通过
- `POST /api/audit/{id}/reject` → 审核驳回

**修复**：改前端路径，submitExperience 委托给知识文档上传，getExperienceSubmissions 改为 `/audit/list`，approve/reject 改为 `/audit/${id}/approve` 和 `/audit/${id}/reject`。

### 问题 2：重置密码端点不存在
**前端调用**：`POST /api/auth/reset-password`（modules.ts 行 222）
**后端**：AuthController 无此端点。
**修复**：前端禁用重置密码按钮或显示"功能暂未开放"。

### 问题 3：`api-interface.js` 错误路径
**文件**：`D:\Java\Javaproject\ruanjianbei\frontend\public\api-interface.js` 行 59-73
**错误路径**：
- `POST /api/attachments` → 应改为 `/api/upload`
- `POST /api/ai-feedback` → 应改为 `/api/ai/feedback`
- `POST /api/experiences` → 应改为 `/api/knowledge/documents/upload` 或移除
- `GET /api/attachments/{id}` → 后端无此端点，移除或注释

## 执行步骤
1. Read `modules.ts` 全文
2. Read `api-interface.js` 行 50-80
3. Read `AuthController.java` 确认现有端点
4. 修改前端路径使其与后端一致
5. 对于 reset-password，改为禁用或提示功能未开放

## 完成标准
- [ ] `modules.ts` 中所有 Experience API 路径与后端一致
- [ ] resetPassword 调用路径正确或按钮已禁用
- [ ] `api-interface.js` 中错误路径已修正
- [ ] 修改后无 TypeScript 编译错误

## 风险提示
- ⚠️ `api-interface.js` 是 iframe 静态页使用的，与 Vue SPA 的 `modules.ts` 是两套独立系统，需要分别修改
- ⚠️ AGENTS.md 约定：前端改动只允许调整请求库、环境变量和 API 挂载逻辑，严禁修改 UI/样式
```

---

## P0-5：补充 Flyway 迁移脚本

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 踩坑记录（特别注意 Flyway 相关约束：Spring Boot 3.3.13 必须用 Flyway 10.x，迁移必须幂等）
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束

---

## 角色
你是负责数据库迁移的 DBA 工程师。

## 问题描述
以下 3 张表存在于 `D:\Java\Javaproject\ruanjianbei\backend\src\main\resources\db\schema.sql` 中，有对应的 Entity 和 Mapper，但**不在 Flyway 迁移管理范围内**：
- `audit_records` — Entity: `AuditRecord.java`
- `sop_records` — Entity: `SopRecord.java`
- `sop_templates` — Entity: `SopTemplate.java`

当前 Flyway 迁移文件：V1 到 V13，位于 `src\main\resources\db\migration\`

## 修复步骤

### 步骤 1：Read schema.sql 获取建表 DDL
Read `D:\Java\Javaproject\ruanjianbei\backend\src\main\resources\db\schema.sql`，找到这 3 张表的 CREATE TABLE 语句。

### 步骤 2：Read Entity 类确认字段
Read 以下 Entity 文件，确认字段与 schema.sql 一致：
- `D:\Java\Javaproject\ruanjianbei\backend\src\main\java\com\it\g\aifix\entity\AuditRecord.java`
- `D:\Java\Javaproject\ruanjianbei\backend\src\main\java\com\it\g\aifix\entity\SopRecord.java`
- `D:\Java\Javaproject\ruanjianbei\backend\src\main\java\com\it\g\aifix\entity\SopTemplate.java`

### 步骤 3：创建迁移文件
在 `D:\Java\Javaproject\ruanjianbei\backend\src\main\resources\db\migration\` 下创建 `V14__ensure_audit_and_sop_tables.sql`：

```sql
-- V14__ensure_audit_and_sop_tables.sql
-- 确保 audit_records、sop_records、sop_templates 表存在
-- 兼容 schema.sql 直接初始化的新库和 Flyway 升级的旧库

CREATE TABLE IF NOT EXISTS audit_records (
    -- 从 schema.sql 复制完整 DDL，根据 Entity 字段做必要补充
);

CREATE TABLE IF NOT EXISTS sop_records (
    -- 从 schema.sql 复制完整 DDL
);

CREATE TABLE IF NOT EXISTS sop_templates (
    -- 从 schema.sql 复制完整 DDL
);
```

## 完成标准
- [ ] `V14__ensure_audit_and_sop_tables.sql` 已创建在 `src/main/resources/db/migration/`
- [ ] 3 张表的 DDL 与 schema.sql 和 Entity 类完全一致
- [ ] 使用 `CREATE TABLE IF NOT EXISTS` 确保幂等
- [ ] 文件名符合 Flyway 命名规范（V14__xxx.sql，双下划线）

## 风险提示
- ⚠️ 绝对不要用 `CREATE TABLE`（不带 IF NOT EXISTS），否则旧库升级时会失败
- ⚠️ AGENTS.md 约定：Flyway 必须锁定在 10.x 版本线，不要用 11+/12.x
- ⚠️ 不要修改 V1-V13 的任何已有迁移文件
```

---

## P0-6：修复 DemoDataInitializer 安全风险

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束
3. `D:\Java\Javaproject\ruanjianbei\backend\mvp_status_and_next_plan.md` — 问题清单第 3.2 节 C-5

---

## 角色
你是负责应用安全的安全工程师。

## 问题描述
文件 `D:\Java\Javaproject\ruanjianbei\backend\src\main\java\com\it\g\aifix\config\DemoDataInitializer.java`

**问题 1**（行 22）：`matchIfMissing = true` 导致未配置时也注入演示数据（admin/auditor/worker 三个用户，密码都是 123456）。

**问题 2**（行 82）：密码硬编码 `123456`。

## 修复方案

### 修改 1：将 matchIfMissing 改为 false
```java
// 行 22，将 matchIfMissing = true 改为 matchIfMissing = false
@ConditionalOnProperty(prefix = "aifix.demo-data", name = "enabled", havingValue = "true", matchIfMissing = false)
```

### 修改 2：在 application.yml 中为开发环境显式启用
在 `D:\Java\Javaproject\ruanjianbei\backend\src\main\resources\application.yml` 中添加：
```yaml
aifix:
  demo-data:
    enabled: true
```

### 修改 3（可选）：密码改为可配置
```java
@Value("${aifix.demo-data.password:123456}")
private String demoPassword;
```

## 完成标准
- [ ] `matchIfMissing = false`
- [ ] `application.yml` 中显式配置 `aifix.demo-data.enabled: true`
- [ ] 生产环境不配置此项时，演示数据不会注入

## 风险提示
- ⚠️ 修改后需确保 Docker Compose 的环境变量中设置 `AIFIX_DEMO_DATA_ENABLED=true`（开发环境）
- ⚠️ 检查 StartupSafetyCheck 中对 demo data 的检查逻辑是否仍然兼容
```

---

## P0-7：端到端全链路验收测试脚本

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 踩坑记录
2. `D:\Java\Javaproject\ruanjianbei\backend\mvp_status_and_next_plan.md` — 项目状态总览
3. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 技术栈约束
4. `D:\Java\Javaproject\ruanjianbei\backend\doc\chat_rag_e2e_smoke.md` — 已有的冒烟测试文档（如有）

---

## 角色
你是负责系统集成验收的测试架构师。

## 目标
编写 `D:\Java\Javaproject\ruanjianbei\backend\scripts\e2e-smoke-test.ps1` 脚本，覆盖后端 MVP 全链路。

## 验收链路（按顺序执行，每步失败则停止并报告）

### 1. 健康检查
```powershell
$health = Invoke-RestMethod http://localhost:8080/api/health
# 预期：application.status == "UP"
```

### 2. 用户登录
```powershell
$loginBody = '{"username":"admin","password":"123456"}'
$loginResp = Invoke-RestMethod -Method POST http://localhost:8080/api/auth/login -ContentType 'application/json' -Body $loginBody
$TOKEN = $loginResp.data.token
# 预期：token 不为空
```

### 3. 设备列表
```powershell
$devices = Invoke-RestMethod http://localhost:8080/api/devices -Headers @{Authorization="Bearer $TOKEN"}
# 预期：返回 >= 3 台设备
```

### 4. 知识文档上传
```powershell
# 创建测试文件，通过 multipart 上传
# 预期：返回文档 ID
```

### 5. 审核通过
```powershell
# POST /api/audit/{id}/approve
# 预期：status == "已通过"
```

### 6. 混合检索（可能需等待索引完成）
```powershell
# POST /api/knowledge/search/hybrid
# 预期：返回 >= 1 条结果
```

### 7. AI 聊天 SSE
```powershell
# POST /api/ai/chat/stream
# 预期：收到 session、message、done 事件
```

### 8. 工单创建
```powershell
# POST /api/work-orders
# 预期：返回工单 ID
```

### 9. Dashboard 统计
```powershell
# GET /api/dashboard
# 预期：stats 数字反映真实数据
```

### 10. 质量回归脚本
```powershell
# 运行 run-quality-regression.ps1
# 预期：pass_rate >= 0.8
```

## 完成标准
- [ ] 脚本文件 `scripts/e2e-smoke-test.ps1` 已创建
- [ ] 10 个步骤全部可自动执行
- [ ] 每步输出 PASS/FAIL 和简要信息
- [ ] 脚本最终输出总结（X/10 通过）

## 风险提示
- ⚠️ 知识文档上传后需等待索引任务完成（可能几秒到几分钟），步骤 6 可能需要重试循环
- ⚠️ AI 聊天需要 `DASHSCOPE_API_KEY` 环境变量已设置
- ⚠️ 脚本不应修改生产数据，测试数据应可清理
```

---

## P0-8：补充质量回归评测用例

```
## 前置阅读

请先阅读以下文件：
1. `D:\Java\Javaproject\ruanjianbei\backend\AGENTS.md` — 踩坑记录（特别注意"质量回归评测必须可重复、默认不依赖真实大模型"）
2. `D:\Java\Javaproject\ruanjianbei\backend\soul.md` — 项目定位（设备检修知识检索与作业系统）
3. `D:\Java\Javaproject\ruanjianbei\backend\scripts\eval_cases.sample.json` — 当前仅有的 2 条样例用例

---

## 角色
你是负责 RAG 系统质量评估的 QA 工程师。

## 目标
为 `D:\Java\Javaproject\ruanjianbei\backend\scripts\eval_cases.sample.json` 补充到 25-30 条评测用例，覆盖核心业务场景。

## 当前样例格式
```json
{
  "caseId": "CASE-001",
  "query": "用户查询文本",
  "deviceModel": "设备型号（可选）",
  "expectedKeywords": ["回答中应包含的关键词1", "关键词2"],
  "forbiddenTexts": ["回答中不应出现的文本"],
  "minSourceCount": 1
}
```

## 用例设计要求

按以下场景分类，每类 5-6 条：

### 类别 1：常见故障查询（6 条）
- 空压机异常振动、变频器过载报警、电机控制柜 E03 故障码、轴承温度偏高、设备启动失败、排气温度异常

### 类别 2：安全操作查询（5 条）
- 停机断电操作流程、挂牌上锁规范、高压设备检修安全要求、带电作业限制条件、个人防护装备要求

### 类别 3：零件/参数查询（5 条）
- 特定型号零件更换周期、扭矩值查询、润滑油规格、传感器校准参数、滤网更换标准

### 类别 4：SOP/流程查询（5 条）
- 日常巡检流程、设备开机前检查、故障报修流程、维修完成验收标准、预防性维护计划

### 类别 5：边界/否定测试（5 条）
- 与设备无关的问题（如"今天天气如何"）、空查询、不存在的零件号、多设备混合查询、模糊口语化查询

## 完成标准
- [ ] 25-30 条用例，5 个类别均有覆盖
- [ ] 每条用例有 caseId、query、expectedKeywords（至少 2 个）、forbiddenTexts（至少 1 个）
- [ ] expectedKeywords 是实际会出现在知识库文档中的通用维修术语
- [ ] JSON 格式正确，可被 `run-quality-regression.ps1` 直接加载

## 风险提示
- ⚠️ 如果不确定知识库具体内容，expectedKeywords 使用通用维修术语（"断电"、"检查"、"安全"、"温度"、"振动"）
- ⚠️ 不要在用例中包含敏感信息或真实设备序列号
- ⚠️ AGENTS.md 约定：失败原因必须包含可定位的 `caseId`
```
