# 智能设备检修系统

面向设备检修场景的前后端分离系统，包含知识检索、AI 问答、工单、SOP、审核闭环和管理员治理页面。

## 目录

```text
ruanjianbei/
├─ frontend/           前端页面、Vue 模块和接口预留层
├─ backend/            Spring Boot 后端、Docker 编排和运维脚本
├─ start.ps1           一键启动（全量/最小联调，自动拉起向量服务）
├─ start.bat           start.ps1 的批处理入口（双击可用）
└─ stop.ps1            一键停止所有服务
```

## 快速启动

### Docker 联调环境

前置条件：

- Docker Desktop
- Docker Compose V2
- `backend/.env`

首次启动：

```powershell
Copy-Item backend/.env.example backend/.env
```

至少配置：

```env
OPENAI_API_KEY=sk-your-openai-compatible-key
# 若任一 provider 明确选择 qwen，再配置 DASHSCOPE_API_KEY
DASHSCOPE_API_KEY=sk-your-dashscope-key
AIFIX_JWT_SECRET=replace-with-a-strong-random-secret
```

启动：

```powershell
.\start.ps1            # 全量：Docker -> 打包 -> 向量服务(etcd/minio/milvus) -> MySQL/Redis/backend/frontend -> 健康检查
.\start.ps1 -Minimal   # 最小联调：额外验证登录/设备/chat
```

常用选项：`-SkipPackage`（跳过打包）、`-SkipVector`（跳过向量服务）、`-NoDockerAutoStart`（不自动拉起 Docker Desktop）。

停止：

```powershell
.\stop.ps1
```

### 仅启动前端

```powershell
cd .\frontend
npm install
npm run dev
```

默认地址：

- 前端：`http://localhost:5173`
- 普通用户登录：`http://localhost:5173/user/login`
- 普通用户工作台：`http://localhost:5173/user/dashboard`
- 管理员登录：`http://localhost:5173/admin/login`
- 管理员工作台：`http://localhost:5173/admin/overview`
- 后端：`http://localhost:8080`
- 健康检查：`http://localhost:8080/api/health`
- Knife4j：`http://localhost:8080/doc.html`

## 默认账号

- `admin / 123456`
- `auditor / 123456`
- `worker / 123456`

仅用于本地演示。生产环境必须关闭演示数据并更换密码。

## 文档入口

- 前端开发：[frontend/README.md](frontend/README.md)
- 前端接口预留：[frontend/API_INTERFACE.md](frontend/API_INTERFACE.md)
- 后端开发：[backend/README.md](backend/README.md)
- 后端专题文档：[backend/doc/文档索引.md](backend/doc/文档索引.md)

在线接口以 Knife4j 和当前 Controller 实现为准。

## 常见问题

### 缺少 DashScope Key

先复制模板并在 `backend/.env` 中配置：

```powershell
Copy-Item backend/.env.example backend/.env
```

至少配置：

```env
DASHSCOPE_API_KEY=sk-your-dashscope-key
```

### 端口占用

在 `backend/.env` 中修改：

```env
BACKEND_PORT=8080
FRONTEND_PORT=5173
MYSQL_PORT=3306
REDIS_PORT=6379
```

### 前端可访问但接口失败

依次检查：

```text
http://localhost:8080/api/health
http://localhost:5173/api/health
```

前者异常时检查后端容器；只有后者异常时检查前端反向代理。
