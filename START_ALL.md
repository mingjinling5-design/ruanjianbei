# 一键启动（Windows Docker 版）

统一启动脚本：`start.ps1`（或双击 `start.bat`），整合了原 start-all / start-minimal / verify-minimal，并自动拉起向量服务（etcd/minio/milvus）。

## 使用

```powershell
# 全量启动（默认）：Docker Desktop -> 打包后端 -> 起向量服务 -> 起 MySQL/Redis/backend/frontend -> 健康检查
.\start.bat
# 或
.\start.ps1

# 最小联调模式：启动前需输入 YES 确认，启动后额外验证 登录/设备/chat/前端代理
.\start.ps1 -Minimal

# 常用选项
.\start.ps1 -SkipPackage          # 跳过 Maven 打包（已构建过时用）
.\start.ps1 -NoDockerAutoStart    # 不自动拉起 Docker Desktop
.\start.ps1 -SkipVector           # 跳过 etcd/minio/milvus（已运行时用）
.\start.ps1 -SkipModelEndpointCheck           # 跳过模型端点连通性检查（旧开关，保留兼容）
.\start.ps1 -EnvFile backend\.env.temp        # 仅在明确需要临时覆盖时使用
.\start.ps1 -DockerTimeoutSeconds 300 -ServiceTimeoutSeconds 300
```

## 模型网关（frp 单端口）

龙芯 `127.0.0.1:18000` 运行 nginx 模型网关，本地通过 frp HTTPS 网关访问三个模型服务：

| 路径 | 后端 |
|---|---|
| `/v1/embeddings` | 18081 bge-m3（embedding） |
| `/rerank` | 18080 bge-reranker（rerank） |
| `/v1/image-embeddings` | 18083 图文塔（预留） |

Windows 本地后端通过 `https://***REMOVED***:31780` 访问网关（`OPENAI_EMBEDDING_BASE_URL=https://***REMOVED***:31780/v1`、`AIFIX_AI_RERANK_BASE_URL=https://***REMOVED***:31780`）。`start.ps1` 启动时会检测模型端点连通性并提示。生产（龙芯）后端同机直连 `127.0.0.1:18080/18081`，不走 frp。

> 注：樱花 TCP 隧道带自动 TLS，网关为**自签证书**，后端 HttpClient 必须 trust-all（`OpenAiCompatibleModelService`/`LocalHttpRerankService` 已支持）；**新增的任何 HTTP 客户端也要同样处理**，否则证书校验失败。

## 停止

```powershell
.\stop.ps1
```

## 启动后访问

- 前端：http://localhost:5173
- 用户登录：http://localhost:5173/user/login
- 管理端登录：http://localhost:5173/admin/login
- 后端健康：http://localhost:8080/api/health
- Knife4j 文档：http://localhost:8080/doc.html
- Milvus 控制台（Attu）：http://localhost:9091
- 默认账号：admin / 123456、auditor / 123456、worker / 123456

## 配置

- 本地环境变量：统一使用 `backend/.env`，模板见 `backend/.env.example`；`.env.local` 不会被自动读取
- 模型调用约定：Windows 本地不跑模型，embedding/rerank/视觉经 `https://***REMOVED***:31780` 访问，chat/vision 经 `https://opencode.ai/zen/go/v1` 访问；生产龙芯仍按 `/opt/aifix/shared/aifix.env` 直连本机模型端口
- 端口：BACKEND_PORT（默认 8080）、FRONTEND_PORT（默认 5173）、MYSQL_PORT（默认 3306）、REDIS_PORT（默认 6379）

## 龙芯版

龙芯（LoongArch）生产环境脚本与本文档独立：

- **一键启停**：`milvus-loongarch/scripts/start-all-loongarch.sh`（启动 llama 模型服务/OCR/aifix systemd 服务 + etcd/minio/milvus + 端口验证）、`stop-all-loongarch.sh`（停止，`-k` 保留模型服务）。部署位置：龙芯 `/home/vmuser/`，用法 `bash start-all-loongarch.sh`
- 基础设施（构建）：`milvus-loongarch/scripts/`（build-*.sh / download-models.sh）
- 应用部署（打包/启动/验证）：`backend/scripts/`（package-loongarch.sh / start-prod.sh / verify-prod.ps1 / verify-loongarch-kylin.sh）
- 详细文档：`milvus-loongarch/docs/`
