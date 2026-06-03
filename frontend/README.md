# 前端说明

设备检修系统前端，包含员工端、管理员端、知识库页面和 Vue 业务模块。

## 技术栈

- Vue 3
- Vite
- TypeScript
- Element Plus
- Axios
- ECharts

## 目录

```text
frontend/
├─ index.html              静态页面入口
├─ admin/index.html        管理员页面
├─ api-interface.js        静态页面接口预留层
├─ public/                 Vite 静态资源镜像
├─ src/api/modules.ts      Vue 接口层
└─ src/                    Vue 业务模块
```

`frontend/` 根目录下的静态页面和 `public/` 镜像需要保持一致。修改静态页面后，应同步对应的 `public/` 文件。

## 本地开发

```powershell
npm install
npm run dev
```

默认地址：

- 普通入口：`http://localhost:5173`
- 管理员页：`http://localhost:5173/admin/index.html`

构建：

```powershell
npm run build
```

## 后端对接

开发环境通过 Vite 代理访问后端：

```text
/api -> http://localhost:8080
```

环境变量：

```env
VITE_API_BASE_URL=/api
VITE_USE_MOCK=false
```

接口说明见 [API_INTERFACE.md](API_INTERFACE.md)。

## 页面入口

- 首页与工作台：`index.html`
- 管理员端：`admin/index.html`
- AI 知识库：`ai知识库.html`
- 工单详情：`workorder-detail.html`
- 设备详情：`device-detail.html`

## 约束

- 静态页面统一通过 `api-interface.js` 预留接口。
- Vue 页面统一通过 `src/api/modules.ts` 调用接口。
- 不在页面中新增分散的 `fetch('/api/...')`。
- 生产构建前执行 `npm run build`。
