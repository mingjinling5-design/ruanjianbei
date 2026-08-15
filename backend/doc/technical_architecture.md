# Aifix 技术架构总览

更新时间：2026-06-06

本文档用于快速理解当前项目的技术栈、模块边界、核心链路和运行约束。接口细节以在线 Knife4j、Controller 实现和专题文档为准。

## 1. 项目定位

Aifix 是面向工业设备检修场景的前后端分离系统，覆盖：

- 用户登录、角色鉴权和会话管理。
- 设备台账、工单、检修工作流和 SOP 记录。
- 知识库上传、审核、解析、分块、图片资产提取和向量索引。
- 基于文本证据、图片描述证据和关键词召回的多模态 RAG 问答。
- AI 反馈审核入库、Agent 智能开单和质量回归验证。
- 管理员总览、用户/知识/经验/附件/通知等前端集成接口。

## 2. 技术栈

### 后端

| 类别 | 技术 |
| --- | --- |
| 运行时 | Java 17 |
| Web 框架 | Spring Boot 3.3.13 |
| 数据访问 | MyBatis-Plus 3.5.16 |
| 数据库 | MySQL 8.x |
| 缓存/限流/会话 | Redis |
| 迁移 | Flyway 10.21.0 |
| API 文档 | Knife4j / springdoc-openapi |
| AI 模型 | DashScope/Qwen、OpenAI-compatible Mimo、局部 no-op 降级 |
| 向量库 | Milvus/Zilliz，支持本地 Docker vector profile |
| 文档解析 | PDFBox、Apache POI、OCR provider |
| 测试 | JUnit 5、Spring Boot Test、H2 |

### 前端

| 类别 | 技术 |
| --- | --- |
| 框架 | Vue 3 + Vite 6 + TypeScript |
| UI | Element Plus、ECharts |
| 状态与路由 | Pinia、Vue Router |
| 接口 | Axios、静态页 `api-interface.js` |
| 入口 | Vue 路由入口、静态页面和 `public/` 镜像文件 |

## 3. 目录结构

```text
ruanjianbei/
├── backend/
│   ├── src/main/java/com/it/g/aifix/
│   │   ├── controller/          REST/SSE 接口
│   │   ├── service/             业务服务、RAG、Agent、索引、AI 能力
│   │   ├── mapper/              MyBatis-Plus Mapper
│   │   ├── entity/              数据库实体
│   │   ├── dto/                 请求/响应 DTO
│   │   ├── security/            JWT、角色和用户上下文
│   │   ├── config/              配置属性、Knife4j、启动安全检查
│   │   └── agent/tool/          Agent 工具注册与实现
│   ├── src/main/resources/
│   │   ├── db/migration/        Flyway 增量迁移 V1-V24
│   │   ├── prompts/             模型 Prompt 模板
│   │   └── application.yml      默认配置和环境变量映射
│   ├── scripts/                 smoke、质量回归、生产验证脚本
│   ├── docker/                  后端镜像、Nginx、MySQL 初始化脚本
│   └── doc/                     后端技术文档
├── frontend/
│   ├── src/                     Vue 应用源码
│   ├── public/                  Vite 静态资源镜像
│   ├── *.html                   旧版静态页面入口
│   └── api-interface.js         静态页通用接口层
└── e2e-browser-test/            Playwright 浏览器测试
```

## 4. 后端模块

### 接口层

Controller 按业务域划分，主要接口前缀：

- `/api/auth`：注册、登录、刷新、注销。
- `/api/dev/auth`：本地开发免登 Token，生产必须关闭。
- `/api/devices`、`/api/equipment/models`：设备台账。
- `/api/knowledge`：知识列表、前端知识库集成、文档、图片资产和混合检索。
- `/api/ai`、`/api/chat`：AI 问答、SSE、向量化、视觉识别和反馈。
- `/api/work-orders`、`/api/workflow`：工单和检修指引。
- `/api/sop`、`/api/audit`：SOP 与反馈审核。
- `/api/agent`、`/api/sse-events`：Agent run、工具确认和 SSE 恢复。
- `/api/admin`、`/api/attachments`、`/api/experiences`、`/api/notifications`：前端管理端集成接口。

### 安全与限流

- `JwtAuthInterceptor` 拦截 `/api/**`，排除登录、注册、开发免登、健康检查和 API 文档。
- `@RequireRoles` 用于方法级或类级角色控制。
- `TokenSessionService` 将 JWT 会话落到 Redis，支持刷新和注销后的会话失效。
- `RateLimitInterceptor` 按 auth、chat、upload、search、admin、default 分组限流，Redis 异常时由 `fail-open` 决定放行或拒绝。
- `StartupSafetyCheck` 在 `prod` profile 或 `AIFIX_ENV=prod` 下拒绝弱 JWT、默认数据库密码、DemoData、DevAuth、缺失 Qwen Key 或缺失 Milvus 连接。

### AI 能力

`AiCapabilityConfig` 根据配置选择实现：

- `qwen`：使用 DashScope/Qwen SDK 或专用 HTTP 接口。
- `mimo`：使用 OpenAI-compatible HTTP 服务，主要用于聊天/向量/视觉兼容链路。
- `none`：仅在 rerank、OCR、图片描述等能力上表示本地 no-op 或跳过外部调用；chat、embedding、vision 当前没有 no-op 实现，除 `mimo` 外会回落到 Qwen 实现。

当前能力分组包括 chat、embedding、vision、ocr、image-description、image-edit、rerank。Rerank 启用 Qwen 时走 DashScope `text-rerank` 专用接口；provider 为 `none` 或 Qwen Key 不可用时走本地 no-op rerank。生产和真实联调不要把 chat、embedding、vision 配置为 `none`。

## 5. 知识库与 RAG 链路

### 入库链路

1. 用户上传知识文档或前端创建知识条目。
2. 文档进入 `knowledge_documents`，默认待审核。
3. 审核通过后创建 `vector_index_tasks`。
4. `DocumentIndexingService` 解析 PDF、Word、图片或 TXT 文本。
5. 文本按页、段落或滑动窗口切分为 `knowledge_document_chunks`。
6. PDF 图片资产写入 `knowledge_document_images`。
7. 文本 chunk 写入文本向量集合；图片描述写入图片描述向量集合。
8. 失败任务达到重试上限后写入 `task_alerts`，由通知/索引任务接口处理。

默认切分参数：

| 参数 | 值 |
| --- | --- |
| chunk size | 800 字符 |
| chunk overlap | 120 字符 |
| 文本集合 | `aifix_knowledge_chunks_text_embedding_v4_1024` |
| 图片集合 | `aifix_knowledge_images_text_embedding_v4_1024` |
| embedding 模型 | `text-embedding-v4` |
| embedding 维度 | 1024 |

### 检索链路

`HybridRetrievalService` 的检索顺序：

1. 对 query 生成 embedding。
2. 检索文本 chunk 向量集合。
3. 检索图片描述向量集合。
4. 从命中文本补关联图片，从命中图片补关联文本。
5. 使用 MySQL/本地关键词召回增强精确型号、零件号、扭矩值、标记符号。
6. 使用精确匹配召回补强确定性证据。
7. 对文本和图片候选融合、去重、按页关联。
8. 调用 rerank，失败时按召回融合分降级。
9. 若真实 rerank 置信度过低且没有确定性证据，返回空证据，避免无依据回答。

`RagOrchestratorService` 在问答前会做意图识别：

- 问候/简单闲聊：跳过 RAG，走简单对话 prompt。
- 非设备检修问题：跳过 RAG，引导回设备检修范围。
- 用户关闭知识库：直连模型回答，并要求参数类结论以现场手册为准。
- 启用知识库：拼接文本证据、图片证据和现场图片识别信息构造 RAG prompt。

## 6. Agent 智能开单

Agent 主要用于智能开单草稿：

- Run 和 Step 持久化到 `agent_runs`、`agent_run_steps`。
- 可用工具包括知识检索、设备查询、SOP 查询、工单提交。
- 工单提交属于写操作，必须进入 `agent_tool_confirmations` 等待人工确认。
- SSE 事件固定为 `run`、`step_started`、`step_finished`、`confirmation_required`、`done`、`error`。
- 异步线程会显式传递并清理 `UserContextHolder`，保证 JWT 用户上下文可用。

## 7. 数据模型分组

| 分组 | 主要表 |
| --- | --- |
| 认证与角色 | `users`、`roles`、`user_roles` |
| 设备与工单 | `devices`、`work_order` |
| 知识库 | `knowledge_libraries`、`knowledge_documents`、`knowledge_document_chunks`、`knowledge_document_images` |
| 索引与告警 | `vector_index_tasks`、`task_alerts` |
| 问答会话 | `chat_sessions`、`chat_messages` |
| SOP 与审核 | `sop_templates`、`sop_records`、`audit_records`、`ai_feedbacks` |
| Agent | `agent_runs`、`agent_run_steps`、`agent_tool_confirmations` |
| 质量回归 | `eval_runs`、`eval_run_items` |
| 前端集成 | `attachment_records`、`admin_operation_logs` |

## 8. 启动方式

### 本地最小联调

从仓库根目录执行：

```powershell
.\start.ps1 -Minimal
```

默认地址：

- 前端：`http://localhost:5173`
- 后端：`http://localhost:8080`
- 健康检查：`http://localhost:8080/api/health`
- Knife4j：`http://localhost:8080/doc.html`

### 本地 Docker 后端

```powershell
cd backend
docker compose --env-file .\.env.local up -d --build
```

如需本地 Milvus/etcd/minio：

```powershell
docker compose --env-file .\.env.local --profile vector up -d
```

### 生产

生产环境以 Spring Boot jar 为主，不依赖 Docker。详见 [production_deployment_runbook.md](production_deployment_runbook.md)。

## 9. 验证与回归

| 目标 | 命令 |
| --- | --- |
| 后端单元测试 | `cd backend && .\mvnw.cmd test` |
| 前端构建 | `cd frontend && npm run build` |
| 最小环境验证 | `.\verify-minimal.ps1` |
| Chat/RAG smoke | `cd backend && .\scripts\smoke-chat-rag.ps1` |
| 质量回归 | `cd backend && .\scripts\run-quality-regression.ps1 -BaseUrl "http://localhost:8080"` |
| 生产验证 | `cd backend && .\scripts\verify-prod.ps1` |

## 10. 维护原则

- API 真实行为以 Controller、DTO 和 Knife4j 为准；Markdown 负责解释核心链路。
- 修改实体字段必须同步 Flyway 迁移，不能依赖重建数据库卷。
- 修改静态页面时同时检查 `frontend/` 根文件和 `frontend/public/` 副本。
- 修改 JS 后执行语法检查或构建验证。
- 文档目录只保留长期技术文档、联调手册和运维手册；阶段性记录应转移到 Issue、报告或 Git 历史。
