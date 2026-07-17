# 智能设备检修系统

面向设备检修场景的前后端分离系统，包含知识检索、AI 问答、工单、SOP、审核闭环和管理员治理页面。

## 目录

```text
ruanjianbei/
├─ frontend/           前端页面、Vue 模块和接口预留层
├─ backend/            Spring Boot 后端、Docker 编排和运维脚本
├─ start-minimal.ps1   一键启动最小联调环境
└─ verify-minimal.ps1  一键验证最小联调环境
```

## 快速启动

### Docker 联调环境

前置条件：

- Docker Desktop
- Docker Compose V2
- `backend/.env.local`

至少配置：

```env
DASHSCOPE_API_KEY=sk-your-dashscope-key
AIFIX_JWT_SECRET=replace-with-a-strong-random-secret
```

启动：

```powershell
.\start-minimal.ps1
```

验证：

```powershell
.\verify-minimal.ps1
```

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

## 演示账号

仅当 `AIFIX_DEMO_DATA_ENABLED=true` 时，系统会幂等创建以下本地演示账号：

- `admin / 123456`
- `auditor / 123456`
- `worker / 123456`

仅用于本地演示。默认 Docker 配置关闭演示数据；关闭时请使用数据库中已有账号，或在管理员页面创建用户。生产环境必须保持演示数据关闭并更换密码。

## 文档入口

- 前端开发：[frontend/README.md](frontend/README.md)
- 前端接口预留：[frontend/API_INTERFACE.md](frontend/API_INTERFACE.md)
- 后端开发：[backend/README.md](backend/README.md)
- 后端专题文档：[backend/doc/README.md](backend/doc/README.md)

在线接口以 Knife4j 和当前 Controller 实现为准。

## LoongArch / 银河麒麟部署包

比赛目标环境不依赖 Docker 运行生产版本。构建包含后端 Jar、前端静态文件、Nginx 参考配置和现场验收脚本的部署包：

```bash
cd backend
chmod +x scripts/package-loongarch.sh scripts/verify-loongarch-kylin.sh
./scripts/package-loongarch.sh
```

目标虚机上执行：

```bash
./scripts/verify-loongarch-kylin.sh
```

验收脚本必须在 LoongArch + 银河麒麟 V10/V11 环境执行；开发机设置 `ALLOW_NON_LOONGARCH=1` 只能用于流程演练，不能替代比赛环境证明。

## 常见问题

### 缺少 DashScope Key

在 `backend/.env.local` 中配置：

```env
DASHSCOPE_API_KEY=sk-your-dashscope-key
```

### 端口占用

在 `backend/.env.local` 中修改：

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

## 运维增强能力

- 真实设备检测数据、健康度、趋势和阈值告警；
- 安全作业许可证、现场证据和双人签名复核；
- 工单真实用户分派、接单、暂停、恢复和 SLA；
- MTBF、MTTR、停机时间和重复故障分析；
- 真实知识图谱可视化；
- PWA 离线检修与联网自动同步；
- 备件库存、设备 BOM 和低库存提醒；
- AI 可信度、风险分级和人工确认；
- LoongArch 本地轻量推理适配器；
- 语音输入和周期性预防维护工单。

管理员功能入口：`/admin/operations`。
