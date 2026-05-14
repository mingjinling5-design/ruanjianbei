# MVP 前后端联调说明

## 运行方式

1. 启动 MySQL：
   ```powershell
   $env:MYSQL_PORT='3307'
   docker compose up -d mysql
   ```
2. 启动后端：
   ```powershell
   $env:MYSQL_URL='jdbc:mysql://localhost:3307/aifix?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai'
   $env:MYSQL_USERNAME='root'
   $env:MYSQL_PASSWORD='root'
   .\mvnw.cmd spring-boot:run
   ```
3. 启动前端真实接口模式：
   ```powershell
   $env:VITE_USE_MOCK='false'
   $env:VITE_API_BASE_URL='http://localhost:8080/api'
   npm run dev -- --port 5173
   ```

## 演示账号

后端启动时会初始化三个账号，密码均为 `123456`：

- `admin`：管理员
- `auditor`：审核员
- `worker`：维修人员

## 已对齐接口

- `POST /api/auth/login`
- `GET /api/dashboard`
- `GET /api/equipment/models`
- `POST /api/search/multimodal`
- `POST /api/chat`
- `GET /api/workflow/repair-steps`
- `GET /api/knowledge`
- `POST /api/upload`
- `POST /api/cases`
- `GET /api/audit/list`
- `POST /api/audit/{id}/approve`
- `POST /api/audit/{id}/reject`
- `GET /api/feedback`
- `POST /api/feedback/{id}`
- `GET /api/users`
- `GET /api/devices`

## 安全配置

`DASHSCOPE_API_KEY` 默认不再写入配置文件。未配置时，问答接口返回本地 mock 响应，SSE 接口会模拟分段输出。
