# 设备检修知识检索与作业系统

本仓库采用前后端分离结构：

- `frontend/`：Vue 3 + Vite + Element Plus 前端
- `backend/`：Spring Boot 后端

当前目标是先跑通 MVP 联调基线，保证前端真实接口模式可以连通后端最小系统。

## 仓库结构

```text
ruanjianbei/
├─ frontend/   # 前端项目
└─ backend/    # 后端项目
```

## 环境要求

### 前端

- Node.js 20+
- npm 10+

### 后端

- Java 17+
- Maven Wrapper
- Docker Desktop

### 基础服务

- MySQL 8.x

当前本仓库默认通过 `backend/docker-compose.yml` 启动 MySQL。

## 本地运行

### 1. 启动 MySQL

如果本机 `3306` 已被占用，建议像下面这样映射到 `3307`：

```powershell
cd backend
$env:MYSQL_PORT='3307'
docker compose up -d mysql
```

### 2. 启动后端

```powershell
cd backend
$env:MYSQL_URL='jdbc:mysql://localhost:3307/aifix?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai'
$env:MYSQL_USERNAME='root'
$env:MYSQL_PASSWORD='root'
.\mvnw.cmd spring-boot:run
```

默认地址：

```text
http://localhost:8080
```

健康检查：

```text
GET http://localhost:8080/api/health
```

### 3. 启动前端

#### Mock 模式

前端默认是 mock 模式：

```powershell
cd frontend
npm install
npm run dev
```

访问地址：

```text
http://localhost:5173
```

#### 真实后端联调模式

如需连接本地后端，运行前先覆盖环境变量：

```powershell
cd frontend
$env:VITE_USE_MOCK='false'
$env:VITE_API_BASE_URL='http://localhost:8080/api'
npm run dev -- --port 5173
```

## 演示账号

后端启动后会自动初始化三个账号，密码统一为 `123456`：

- `admin`
- `auditor`
- `worker`

## 构建

### 前端构建

```powershell
cd frontend
npm run build
```

产物目录：

```text
frontend/dist/
```

### 后端构建

```powershell
cd backend
.\mvnw.cmd test
.\mvnw.cmd package
```

产物目录：

```text
backend/target/
```

## 部署说明

### 前端部署

前端构建后将 `frontend/dist/` 部署到 Nginx 静态目录。

Nginx 至少需要完成两件事：

1. 直接托管前端静态资源
2. 将 `/api` 反向代理到 Spring Boot 服务

示例：

```nginx
server {
    listen 80;
    server_name your-domain-or-ip;

    root /opt/ruanjianbei/frontend/dist;
    index index.html;

    location / {
        try_files $uri $uri/ /index.html;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080/api/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

### 后端部署

建议在 Linux 服务器上使用以下方式部署后端：

1. 安装 Java 17
2. 准备 MySQL
3. 设置环境变量
4. 运行打包后的 jar

示例：

```bash
export MYSQL_URL='jdbc:mysql://127.0.0.1:3306/aifix?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai'
export MYSQL_USERNAME='root'
export MYSQL_PASSWORD='root'
export AIFIX_JWT_SECRET='please-change-this-secret-before-production'
java -jar backend/target/Aifix-0.0.1-SNAPSHOT.jar
```

### 上传文件目录

后端默认将上传文件保存到：

```text
backend/storage/uploads/
```

生产环境建议改成独立挂载目录，并做好备份、权限控制和清理策略。

## 当前状态

当前已经跑通：

- 前后端分离目录结构
- 本地前后端启动
- 登录联调
- Dashboard 最小接口
- 聊天最小接口
- 文件上传最小接口

当前尚未完全完成：

- Swagger / Knife4j 在线接口文档
- 完整 Redis 接入
- 完整 Milvus 向量检索闭环
- PDF 解析、分块、向量化完整流程
- 生产级 CI/CD

## 参考文档

- [frontend/README.md](./frontend/README.md)
- [backend/doc/mvp_frontend_integration.md](./backend/doc/mvp_frontend_integration.md)
- [backend/doc/mvp_status_and_next_plan.md](./backend/doc/mvp_status_and_next_plan.md)
