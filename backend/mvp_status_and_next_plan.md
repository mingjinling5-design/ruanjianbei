# MVP 状态与后续计划

编写日期：2026-05-19  
依据：`soul.md`、`AGENTS.md`

## 1. 当前阶段

- 目前处于 API 文档定义阶段，先输出后端 4 大核心 API 接口文档，再继续推进实体、持久化和业务闭环。
- 系统采用“现场自主建单”模式，不存在上级派单状态流转。
- 后端技术约束为 Java 17、Spring Boot、MySQL 8.x、MyBatis-Plus、Redis、DashVector 和 DashScope。
- 接口规范要求三层架构、统一 JSON 响应、全局异常处理，`/api/chat` 需要支持 SSE 或 WebSocket 流式输出。

## 2. 已完成项

### 联调基础

- 已接入 Knife4j 在线接口文档，并配置全局 `Authorization` JWT 调试请求头。
- 已补齐 `backend/` 目录内的 Docker Compose 一键启动、前端反向代理和联调验证脚本。

### 业务接口

- `/api/devices` 与 `/api/knowledge` 列表接口已切换为 MyBatis-Plus 真实数据库查询。
- `/api/audit/list` 已切换为真实数据库查询，返回待审核知识文档队列。
- `/api/audit/{id}/approve` 与 `/api/audit/{id}/reject` 已从 Mock 切换为真实审核落库逻辑。
- `/api/chat` 已兼容前端 `user/admin` 角色契约，并切换为真实模型问答主路径。

### 模型与配置

- 默认聊天模型已切换为 `qwen3.6-flash`。
- 配置文件中的明文 API Key 已移除，改为环境变量读取。

### 会话与 SSE

- 已完成会话持久化：新增 `chat_sessions`、`chat_messages`，普通问答与流式问答不再依赖 `mvp-chat` 共享会话。
- 已完成 SSE 协议增强：`session`、`message`、`done`、`error` 事件均携带 `conversationId` 与 `messageId`。

### RAG 基础骨架

- 已落地知识库元数据、文档分块与向量任务表：`knowledge_documents`、`knowledge_document_chunks`、`vector_index_tasks`。
- 已完成知识文档上传、审核通过后触发分块处理、状态流转和任务记录。
- 已提供多模态知识检索入口：支持文本、设备型号、图片解析结果组合成检索 query。
- 已接入通义千问文本向量模型与视觉模型，具备生成 query embedding 和图片信息提取的基础能力。
- 已接入 Zilliz/Milvus Java SDK，支持 `MILVUS_URI` / `MILVUS_TOKEN` 云端连接、自动创建 Collection、chunk upsert、向量 search 和按文档删除旧向量。

## 3. 未完成项

### 文档与建模

- 输出 Markdown 格式的后端 4 大核心 API 接口文档。
- 根据 API 文档，使用 MyBatis-Plus 生成 `work_order` 表的 Entity 和 Mapper。

### 核心能力

- 按 `soul.md` 落实统一响应格式、全局异常处理和接口 Javadoc 规范。
- 完成 `/api/chat` 的流式输出方案与失败兜底机制。
- 补齐 PDF / Word / 图片文档的真实全文解析与 OCR，当前除 `TXT` 外仍以元数据占位文本入库。
- 将知识检索正式接入聊天主链，当前 `/api/chat` 仍是裸模型对话，不是完整 RAG 问答。
- 补齐 Redis、云端向量库等核心依赖的实际接入。
- 完成工单“一次性最终提单”模式下的业务持久化闭环。

## 4. 后续计划

1. 先输出 4 大核心 API 文档，明确请求字段、响应字段和接口边界。
2. 再生成 `work_order` 的 Entity 和 Mapper，为后续工单闭环准备数据层。
3. 继续补齐接口文档、Javadoc、统一响应和异常处理，保证联调口径一致。
4. 继续验证真实向量检索闭环：用 Zilliz 云端实例完成文档审核入库、自动建 Collection、chunk 写入、向量召回和删除同步联调。
5. 第二优先级完成文档解析增强：补齐 PDF / Word / OCR 文本抽取，避免非 TXT 文档只用元数据占位。
6. 第三优先级将知识检索与图片解析编排进聊天主链，形成真正的多模态 RAG 问答。
7. 最后补齐 Redis、部署联动和其他工程化能力，收敛成可持续联调基线。
