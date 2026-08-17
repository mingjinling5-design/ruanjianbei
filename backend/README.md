# 后端说明

Spring Boot 后端，负责认证、设备、知识库、RAG、AI 问答、工单、SOP、审核、Agent 和质量回归。

## 技术栈

- Java 17
- Spring Boot
- MyBatis-Plus
- MySQL
- Redis
- Flyway
- Knife4j / OpenAPI

## 目录

```text
backend/
├─ src/main/java/        业务代码
├─ src/main/resources/   配置、Flyway 迁移和 Prompt
├─ scripts/              启动、验证和回归脚本
├─ docker/               镜像与 Nginx 配置
├─ docker-compose.yml    最小联调环境
└─ doc/                  专题文档
```

## 启动

优先从仓库根目录启动：

```powershell
.\start.ps1 -Minimal
```

只维护后端容器时：

```powershell
docker compose --env-file .\.env up -d --build
```

停止：

```powershell
docker compose down
```

## 必要配置

本地 Docker 配置统一读取 `backend/.env`。如需临时覆盖，必须显式传入 `--env-file`，不会自动读取 `.env.local`。

至少配置：

```env
OPENAI_API_KEY=sk-your-openai-compatible-key
# 若任一 provider 明确选择 qwen，再配置 DASHSCOPE_API_KEY
DASHSCOPE_API_KEY=sk-your-dashscope-key
AIFIX_JWT_SECRET=replace-with-a-strong-random-secret
```

生产配置、数据库迁移和验证脚本见 [doc/README.md](doc/README.md)。

## 接口

- 健康检查：`GET /api/health`
- Knife4j：`http://localhost:8080/doc.html`
- 核心接口摘要：[doc/ai_core_api_contract.md](doc/ai_core_api_contract.md)

在线 Knife4j 和当前 Controller 实现优先级高于 Markdown 文档。
