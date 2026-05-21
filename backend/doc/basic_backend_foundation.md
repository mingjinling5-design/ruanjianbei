# Aifix 后端基础功能说明

## 1. 本轮完成范围

本轮按“云端千问模型 + 本地 Docker Milvus + MySQL 元数据”的路线完成后端基础骨架：

- 统一响应体：`ApiResponse<T>`
- 全局异常处理：业务异常、参数校验异常、未知异常统一包装
- JWT 登录认证：基于 HMAC-SHA256 的 24 小时 Token
- RBAC 权限拦截：`@RequireRoles`
- 用户注册与登录
- 设备基础管理
- 知识库文档上传、待审核列表、通过、驳回
- 审核通过后自动创建向量化任务
- 审核通过后自动解析文档、生成分块并写入 Zilliz/Milvus 向量库
- 多模态知识检索入口：文本、图片、设备型号合并检索
- JWT Token 续期接口
- `conversationId` 内存级对话上下文
- 千问语言模型、视觉模型、向量模型调用接口
- Milvus 兼容服务自动建 Collection、upsert、search 与本地文本检索兜底
- 开发阶段 Docker 本地依赖：MySQL、Redis、etcd、MinIO、Milvus
- 比赛最终部署：LoongArch + 银河麒麟上直接运行 Spring Boot jar，MySQL 使用目标机可运行版本，向量库使用云端 Milvus 兼容服务

## 2. 配置项

核心配置位于 `src/main/resources/application.yml`：

- `MYSQL_URL`：MySQL 连接地址
- `MYSQL_USERNAME`：MySQL 用户名
- `MYSQL_PASSWORD`：MySQL 密码
- `DASHSCOPE_API_KEY`：阿里云百炼/千问 API Key
- `QWEN_BASE_URL`：千问 OpenAI 兼容接口地址
- `QWEN_CHAT_MODEL`：语言模型名称
- `QWEN_VISION_MODEL`：视觉模型名称
- `QWEN_EMBEDDING_MODEL`：向量模型名称
- `MILVUS_HOST`：Milvus 地址
- `MILVUS_PORT`：Milvus 端口
- `MILVUS_URI`：云端 Milvus 兼容服务 URI，配置后优先用于云端向量库
- `MILVUS_TOKEN`：云端向量库访问 Token
- `MILVUS_DATABASE`：云端向量库数据库名
- `MILVUS_COLLECTION`：Milvus Collection 名称
- `MILVUS_AUTO_CREATE_COLLECTION`：是否在首次写入/检索时自动创建 Collection，默认 `true`
- `MILVUS_CONNECT_TIMEOUT_MS`：Milvus/Zilliz 连接超时时间，默认 `10000`
- `MILVUS_RPC_DEADLINE_MS`：Milvus/Zilliz 单次 RPC 超时时间，默认 `60000`

未配置 `DASHSCOPE_API_KEY` 时，语言和视觉接口会返回降级提示，向量接口会返回业务错误。

## 3. 数据库

建表脚本位于：

```text
src/main/resources/db/schema.sql
```

包含表：

- `users`
- `roles`
- `user_roles`
- `devices`
- `knowledge_documents`
- `audit_records`
- `knowledge_document_chunks`
- `vector_index_tasks`

Docker MySQL 首次启动时会挂载该脚本自动初始化。

## 4. API 概览

公开接口：

- `GET /api/health`
- `POST /api/auth/register`
- `POST /api/auth/login`

登录后接口：

- `POST /api/auth/refresh`
- `GET /api/devices`
- `GET /api/devices/{id}`
- `POST /api/devices`，需要 `ADMINISTRATOR` 或 `REVIEWER`
- `POST /api/knowledge/documents`
- `GET /api/knowledge/documents`
- `POST /api/knowledge/documents/{id}/approve`，需要 `ADMINISTRATOR` 或 `REVIEWER`
- `POST /api/knowledge/documents/{id}/reject`，需要 `ADMINISTRATOR` 或 `REVIEWER`
- `POST /api/knowledge/search`
- `POST /api/ai/chat`
- `POST /api/ai/chat/stream`
- `POST /api/ai/embedding`
- `POST /api/ai/vision/extract`

认证方式：

```text
Authorization: Bearer <token>
```

## 5. 新增闭环说明

### 5.1 Token 续期

`POST /api/auth/refresh` 需要携带当前有效的 `Authorization: Bearer <token>`。后端会重新读取用户与角色状态，确认用户未删除、未禁用后签发新的 24 小时 JWT。

### 5.2 大模型会话上下文

`/api/ai/chat` 与 `/api/ai/chat/stream` 均支持 `conversationId`。后端使用内存上下文保存最近 10 条历史消息，并在下一次调用千问模型时拼接到 `messages` 中。未传 `conversationId` 时使用默认会话。

### 5.3 审核后文档解析与向量索引

知识库文档审核通过后会自动创建向量化任务，并同步执行解析、分块、Embedding 和向量写入：

- TXT 文件读取正文并按 800 字符、120 字符重叠切块。
- PDF、Word、图片当前建立元数据索引，全文解析待接入专用解析器或 OCR 服务。
- 分块写入 `knowledge_document_chunks`。
- `MilvusVectorStoreService` 使用 Milvus Java SDK 连接本地 Milvus 或 Zilliz Cloud，Collection 不存在时按 embedding 实际维度自动创建。
- 向量库字段包括 `id`、`embedding`、`document_id`、`chunk_id`、`device_id`、`chunk_text`，检索时支持按 `device_id` 过滤。

### 5.4 多模态知识检索

新增 `POST /api/knowledge/search`，支持 `multipart/form-data`：

- `text`：故障描述或检索文本，可选。
- `image`：现场图片，可选。
- `deviceModel`：设备型号，可选。
- `topK`：返回条数，可选，默认 5，最大 20。

接口会合并文本、设备型号和图片视觉提取结果；若未配置 `DASHSCOPE_API_KEY` 或向量服务不可用，则回退到本地文本匹配，只检索已审核文档的分块。

## 6. 开发阶段本地依赖启动

开发机仍可在项目根目录执行：

```bash
docker compose up -d
```

依赖端口：

- MySQL：`3306`
- Redis：`6379`
- Milvus：`19530`
- Milvus HTTP/管理端口：`9091`
- MinIO API：`9000`
- MinIO Console：`9001`

## 7. 比赛部署策略

最终迁移时不要求目标服务器运行 Docker。建议在目标服务器安装 Java 17 和可用 MySQL，后端使用 jar 包启动：

```bash
java -jar Aifix-0.0.1-SNAPSHOT.jar
```

向量库通过 `MILVUS_URI`、`MILVUS_TOKEN`、`MILVUS_COLLECTION` 指向云端服务。

## 8. 当前风险与后续任务

- 向量写入与召回已接入 Milvus Java SDK，但仍需要用真实 Zilliz 实例完成端到端联调和异常重试打磨。
- PDF、Word、图片全文解析尚未接入专用解析器或 OCR 服务，当前只建立元数据索引。
- 用户注册默认只有 `USER` 角色，管理员和审核员账号需要通过数据库初始化或后续用户管理接口创建。
- JWT 续期已实现，但尚未接入 Redis 黑名单、单点登出或服务端 Token 会话状态。
- Redis Token 管理、接口限流尚未接入。
- SSE 已支持内存级 `conversationId` 对话上下文，但服务重启后上下文会丢失，后续可迁移到 Redis 或数据库。
- SOP 标准化作业流程、作业报告导出、AI 修正内容审核入库闭环仍待实现。
