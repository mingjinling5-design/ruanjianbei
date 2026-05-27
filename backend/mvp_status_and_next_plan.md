# MVP 状态与下一步计划
更新时间：2026-05-27

## 1. 结论
MvpFacade 去门面化已完成。`MvpFacadeController`、`MvpFacadeService`、`MvpFacadeSupport` 已删除，相关端点已迁入专用 Controller / Service。

## 3.1 现状
已拆分后的入口如下：
- `WorkOrderController`: `/api/work-orders`、`/api/work-orders/my`、`/api/work-orders/{id}`、`/api/work-orders`、`/api/work-orders/smart-submit`、`/api/work-orders/summary`
- `DashboardController`: `/api/dashboard`
- `UserController`: `/api/users`
- `DeviceController`: `/api/devices/equipment/models`
- `SopController`: `/api/sop/repair-steps`、`/api/sop/generate-guide`
- `SearchController`: `/api/search/multimodal`

## 7. 去门面化
已完成。门面三件套已删除，后续新增业务直接进入专用 Controller / Service，不再回退到门面层。

## 9. 已知历史问题（P2-10）
- **V1/V5 重复 `CREATE TABLE users`**：`V1__create_chat_sessions_table.sql` 和 `V5__create_rag_core_tables.sql` 均包含 `CREATE TABLE IF NOT EXISTS users` 语句，内容完全一致。因 `IF NOT EXISTS` 保护，已执行环境不会报错，但属于迁移文件冗余。Flyway 迁移文件一旦执行过不能修改（校验和会变），故此处仅记录，不做修改。后续新库部署时 V5 的重复建表无副作用，可安全忽略。

## 11. 后端小修小补合集（P2-1 / P2-5 / P2-10 / P2-11）
已完成。4 个独立任务：
- **P2-1 HealthController MySQL 检查**：`/api/health` 新增 `DataSource` 注入，执行 `SELECT 1` 检查 MySQL 连通性；MySQL 不通返回 `DOWN` + 脱敏错误；整体状态 `UP`/`DEGRADED`/`DOWN` 由 Redis + MySQL 联合判定。
- **P2-5 移除死代码 `/api/chat`**：`MvpFacadeController` 已在去门面化时删除，`/api/chat` 端点不存在；当前聊天走 `AiController` 的 `/api/ai/chat` SSE 流式接口。无需额外操作。
- **P2-10 记录 V1/V5 重复 users 建表**：已记录至第 9 节，不修改已执行的 Flyway 迁移文件。
- **P2-11 WorkOrder JSON 字段结构化**：新增 `GuideStep` POJO；`WorkOrder` 的 4 个 JSON 字段（`resultImagesJson`、`knowledgeSourcesJson`、`aiStepsJson`、`metadataJson`）从 `String` 改为 `List<String>` / `List<GuideStep>` / `Map<String, Object>`，使用 `@TableField(typeHandler = JacksonTypeHandler.class)` + `@TableName(autoResultMap = true)`；`WorkOrderService` 中 `writeJson()`/`readJson()` 替换为类型安全的 `toListString()`/`toGuideStepList()`/`toMapStringObject()`；测试已适配。

## 当前编译
`./mvnw.cmd compile` 已通过。

## 当前测试
`./mvnw.cmd test` 142/143 通过（`contextLoads` 需 Docker 环境，属已有问题）。

## 12. 接入 MiMo v2.5 Pro 作为 Chat Provider（P1-8）
已完成。混合模型架构：chat 走 MiMo（OpenAI 兼容 HTTP），embedding/rerank 继续走 DashScope。
- `AiProperties.Providers` 新增 `MiMoProvider` record（apiKey/baseUrl/model/timeout/maxRetries）
- `application.yml` 新增 `aifix.ai.providers.mimo` 配置段，支持 `MIMO_API_KEY`/`MIMO_BASE_URL`/`MIMO_MODEL` 环境变量
- 新建 `OpenAiCompatModelService`：`@Service` + `@Primary` + `@ConditionalOnProperty(prefix="aifix.ai.chat", name="provider", havingValue="mimo")`；使用 `java.net.http.HttpClient` 调用 `/v1/chat/completions`；支持同步 chat 和 SSE 流式 streamChat；自动 strip `<think>...## ` 标签；图片输入抛明确错误
- bean 冲突通过 `@ConditionalOnProperty` + `@Primary` 解决：provider=mimo 时 MiMo bean 存在且 @Primary，否则不注册，QwenModelService 继续独占 LanguageModelService
- `OpenAiCompatModelServiceTest` 8 个测试：chat 解析、think tag 剥离、HTTP 错误、API key 缺失、图片拒绝、ThinkTagFilter 部分 chunk 处理
- `StartupSafetyCheckTest` 已适配 Providers record 新参数
- 切换只需 `AIFIX_AI_CHAT_PROVIDER=mimo` + `MIMO_API_KEY=xxx`

## 8. Agent 动态规划（P1-7 / C-6）
已完成。`AgentOrchestratorService.dynamicPlan()` 已实现 LLM 驱动的动态工具选择：
- `renderPlanningPrompt()` 从 `AgentToolRegistry` 构建 `{{tool_list}}`，填充 `planning_prompt.txt` 模板
- `parsePlanFromLlm()` 解析 LLM 返回的 JSON 数组，校验工具名，跳过未知工具
- LLM 调用超时 10 秒，空响应/非法 JSON/全部未知工具均降级到 `fixedPlan()`
- `initializeRun()` 已调用 `dynamicPlan()` 替代原固定 5 步
- `AgentOrchestratorServiceTest` 新增 4 个测试：正常动态规划、非法 JSON 降级、空数组降级、未知工具名降级
- 全部 10 个测试通过

## 10. 补全核心模块单元测试（P1-10）
已完成。以下 3 个服务类的单元测试已补全（MvpFacadeService 因去门面化已完成，跳过）：
- `KnowledgeSearchServiceTest`: 9 个测试 — 向量检索成功、embedding 失败降级到文本搜索、空结果、查询参数校验（空输入抛异常）、topK 上限与默认值、设备型号拼接、null document/chunk 容错、图片洞察提取异常降级
- `SopServiceTest`: 16 个测试 — getTemplate 正常/空型号/空等级/未找到、submitRecord 正常/模板不存在/已删除/已停用/状态非法、repairSteps contentJson 解析/空 JSON/无效 JSON/空模板、generateGuide LLM 成功/异常/无效 JSON
- `DeviceServiceTest`: 10 个测试 — create 正常/重复编码抛异常、list 映射/空分类默认值/空列表、listEquipmentModels 去重/跳过空编码、getById 正常/未找到/已删除
- 全部 35 个测试通过，全量测试 134/135 通过（1 个 `contextLoads` 需 Docker 环境，属已有问题）
