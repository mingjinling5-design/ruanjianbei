# ruanjianbei 最小系统启动说明

## 项目概览

本仓库采用前后端分离结构：

- `frontend/`：前端，工具链为 Vue 3 + Vite
- `backend/`：Spring Boot 3 + MyBatis-Plus 后端

> **改前端前请先看这条。** `frontend/index.html` 是一个静态外壳，用 iframe
> 加载一组手写页面（`工作台.html`、`工单中心.html` 等），页面逻辑在
> `api-interface.js` / `chart-data.js` / `interactive.js` 里。Vite 只负责把这些
> 静态文件复制到 `dist/`。`frontend/src/` 下的 Vue 组件、路由和 store 目前
> **不参与构建**（`index.html` 没有引用 `src/main.ts`，`dist/` 中也没有任何 Vue
> 产物）。因此修改界面请改根目录的静态页面和上述三个 js；只改 `src/` 不会
> 影响线上效果。

当前交付目标是让用户从仓库根目录直接启动最小可运行系统，并完成前后端联调验证。

## 最小系统组成

最小系统启动后会包含以下服务：

- `frontend`：前端静态站点，由 Nginx 提供访问入口
- `backend`：Spring Boot 后端服务
- `mysql`：业务数据库
- `redis`：预留缓存依赖

默认不启动 `Milvus / MinIO / Etcd`。这些服务仍保留在 `backend/docker-compose.yml` 中，但仅在需要向量基础设施时再启用。

## 目录说明

```text
ruanjianbei/
├─ frontend/
├─ backend/
├─ start-minimal.ps1
└─ verify-minimal.ps1
```

## 环境准备

### 必需软件

- Windows PowerShell 5.1 或 PowerShell 7+
- Docker Desktop
- Docker Compose V2

### 建议软件

- Git
- Java 17
- Node.js 20+

说明：

- 最小系统正常启动不依赖宿主机本地安装 Maven、MySQL、Redis。
- Java 和 Node.js 主要用于本地二次开发或脱离 Docker 调试，不是本次一键启动的前置条件。

## 关键环境变量

启动脚本会优先读取 `backend/.env.local`，如果不存在，再回退到 `backend/.env`。

至少必须配置：

- `DASHSCOPE_API_KEY`

强烈建议检查：

- `AIFIX_JWT_SECRET`
- `BACKEND_PORT`
- `FRONTEND_PORT`
- `MYSQL_PORT`
- `REDIS_PORT`
- `MYSQL_DATABASE`
- `MYSQL_USER`
- `MYSQL_PASSWORD`
- `QWEN_CHAT_MODEL`

建议新建 `backend/.env.local`，示例：

```env
DASHSCOPE_API_KEY=sk-your-dashscope-key
AIFIX_JWT_SECRET=replace-with-your-jwt-secret
BACKEND_PORT=8080
FRONTEND_PORT=5173
MYSQL_PORT=3306
REDIS_PORT=6379
MYSQL_ROOT_PASSWORD=root
MYSQL_DATABASE=aifix
MYSQL_USER=aifix
MYSQL_PASSWORD=aifix123
QWEN_CHAT_MODEL=qwen3.6-flash
QWEN_VISION_MODEL=qwen-vl-plus
QWEN_EMBEDDING_MODEL=text-embedding-v4
QWEN_TIMEOUT_SECONDS=60
QWEN_MAX_RETRIES=2
AIFIX_UPLOAD_DIR=/app/storage/uploads
AIFIX_FILE_PUBLIC_PREFIX=/files
AIFIX_DEMO_DATA_ENABLED=true
```

## 启动方式

在仓库根目录执行：

```powershell
.\start-minimal.ps1
```

脚本会按以下顺序执行：

1. 读取 `backend/.env.local` 或 `backend/.env`
2. 展示关键环境变量状态
3. 要求用户确认后继续
4. 使用 Docker Compose 构建并启动最小系统
5. 自动执行联调验证

只有当你在提示中输入 `YES`，脚本才会继续启动。

## 联调验证内容

启动后会自动验证：

- 后端健康检查 `/api/health`
- 前端 `/api` 反向代理
- 默认账号登录
- `/api/devices` 真实数据返回
- `/api/chat` 的 Qwen 模型调用

如果只需要重复执行验证，可在根目录运行：

```powershell
.\verify-minimal.ps1
```

## 默认访问地址

- 前端：`http://localhost:5173`
- 后端：`http://localhost:8080`
- 后端健康检查：`http://localhost:8080/api/health`
- 前端反代健康检查：`http://localhost:5173/api/health`
- Knife4j：`http://localhost:8080/doc.html`

## 默认测试账号

- `admin / 123456`
- `auditor / 123456`
- `worker / 123456`

## 常见问题

### 1. 启动时报 `Missing DASHSCOPE_API_KEY`

原因：

- 没有在 `backend/.env.local` 配置 DashScope API Key
- 或当前 PowerShell 进程没有注入该环境变量

处理：

```powershell
notepad .\backend\.env.local
```

补上：

```env
DASHSCOPE_API_KEY=sk-your-dashscope-key
```

### 2. 启动时报 Docker API 连接失败

原因：

- Docker Desktop 未启动
- Docker Engine 未就绪

处理：

1. 启动 Docker Desktop
2. 等待状态变为 Running
3. 重新执行 `.\start-minimal.ps1`

### 3. 端口被占用

可在 `backend/.env.local` 中修改：

- `BACKEND_PORT`
- `FRONTEND_PORT`
- `MYSQL_PORT`
- `REDIS_PORT`

修改后重新启动。

### 4. 前端页面能打开，但接口请求异常

先检查：

- `http://localhost:8080/api/health`
- `http://localhost:5173/api/health`

如果前者正常、后者异常，通常是前端容器或 Nginx 反代未正常启动。

### 5. `/api/chat` 验证失败

常见原因：

- `DASHSCOPE_API_KEY` 无效
- 账户额度不足
- DashScope 网络不可达
- 模型名配置错误

建议优先检查：

- `DASHSCOPE_API_KEY`
- `QWEN_CHAT_MODEL`

## 停止系统

在仓库根目录执行：

```powershell
cd .\backend
docker compose down
```

如果还需要清理数据卷：

```powershell
cd .\backend
docker compose down -v
```

## 补充说明

- 后端容器化启动方案位于 `backend/docker-compose.yml`
- 后端子模块说明位于 `backend/README.md`
- 本次改动优先保证可运行移植适配，不包含无关重构
