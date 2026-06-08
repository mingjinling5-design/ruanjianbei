# 前端说明

这个前端现在只保留一个正式入口：`index.html`。
普通用户和管理员都必须通过 Vue 路由进入，历史静态页和旧封装都已经归档到 `frontend/del/`，不再作为正式入口。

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
├─ index.html
├─ src/
│  ├─ api/modules.ts
│  └─ views/
└─ del/
   └─ ...旧静态页、旧脚本、旧视图归档
```

## 本地启动

```powershell
npm install
npm run dev
```

默认地址：

- 普通用户登录：`http://localhost:5173/user/login`
- 普通用户工作台：`http://localhost:5173/user/dashboard`
- 管理员登录：`http://localhost:5173/admin/login`
- 管理员工作台：`http://localhost:5173/admin/overview`

## 构建

```powershell
npm run build
```

## 约束

- 不再把 `frontend/del/` 中的旧页接回正式路由。
- Vue 页面统一通过 `src/api/modules.ts` 调用接口。
- 发布前必须先通过构建。
