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
.\start.ps1 -SkipTunnel           # 不自动开启模型 SSH 隧道（自己管理时用）
.\start.ps1 -DockerTimeoutSeconds 300 -ServiceTimeoutSeconds 300
```

## 模型 SSH 隧道（自动）

本地后端通过 SSH 隧道访问龙芯模型（rerank 28080→龙芯 18080、embedding 18081→龙芯 18081）。`start.ps1` 启动时会自动检测隧道端口，未就绪则自动开启（免密主机 `***REMOVED***`，可用 `AIFIX_TUNNEL_HOST` 环境变量覆盖，如 `root@***REMOVED*** -p ***REMOVED***` 需先在 SSH 配置中配好免密）。

隧道断开时本地 rerank/embedding 会失败（检索降级、warn 刷屏），自动开启后即恢复。也可手动运行：`milvus-loongarch/scripts/start-tunnel-windows.ps1`。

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

- 本地环境变量：`backend/.env.local`（存在时优先）或 `backend/.env`，模板见 `backend/.env.example`
- 模型调用约定：Windows 本地不跑模型，经 SSH 隧道借用龙芯已部署模型（bge-m3 18081 / rerank 18080 / OCR 18082 / 视觉 18083），chat/vision 走 OpenAI 兼容网关（`OPENAI_*` 配置）
- 端口：BACKEND_PORT（默认 8080）、FRONTEND_PORT（默认 5173）、MYSQL_PORT（默认 3306）、REDIS_PORT（默认 6379）

## 龙芯版

龙芯（LoongArch）生产环境脚本与本文档独立：

- **一键启停**：`milvus-loongarch/scripts/start-all-loongarch.sh`（启动 llama 模型服务/OCR/aifix systemd 服务 + etcd/minio/milvus + 端口验证）、`stop-all-loongarch.sh`（停止，`-k` 保留模型服务）。部署位置：龙芯 `/home/vmuser/`，用法 `bash start-all-loongarch.sh`
- 基础设施（构建）：`milvus-loongarch/scripts/`（build-*.sh / download-models.sh）
- 应用部署（打包/启动/验证）：`backend/scripts/`（package-loongarch.sh / start-prod.sh / verify-prod.ps1 / verify-loongarch-kylin.sh）
- Windows 侧 SSH 隧道：`milvus-loongarch/scripts/start-tunnel-windows.ps1`
- 详细文档：`milvus-loongarch/docs/`
