# backend 子模块说明

`backend/` 目录负责保存最小系统的 Docker Compose 编排、Spring Boot 后端源码、Nginx 反代配置和后端侧验证脚本。

## 当前约定

- 对外统一启动入口已经提升到仓库根目录：`.\start-minimal.ps1`
- 后端仍然必须通过 Docker Compose 启动
- 根目录脚本最终会调用本目录下的 `docker-compose.yml` 和 `scripts\verify-minimal.ps1`

## 本目录主要内容

- `docker-compose.yml`：最小系统容器编排
- `docker/backend.Dockerfile`：后端镜像构建
- `docker/frontend.nginx.conf`：前端站点与 `/api` 反代
- `scripts/verify-minimal.ps1`：后端侧联调验证脚本
- `src/main/resources/application.yml`：后端环境变量映射

## 手动维护方式

如果只想在 `backend/` 目录手动维护容器，也可以执行：

```powershell
docker compose --env-file .\.env.local up -d --build
```

停止：

```powershell
docker compose down
```

## 环境变量来源

默认由仓库根目录脚本统一读取：

- `backend/.env.local`
- 不存在时回退到 `backend/.env`

关键变量仍然包括：

- `DASHSCOPE_API_KEY`
- `AIFIX_JWT_SECRET`
- `BACKEND_PORT`
- `FRONTEND_PORT`
- `MYSQL_PORT`
- `REDIS_PORT`
