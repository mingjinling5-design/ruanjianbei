# 前后端接口契约审计报告

更新时间：2026-06-06

## 审计范围

- 后端：`backend/src/main/java/com/it/g/aifix/controller`、`backend/doc/ai_core_api_contract.md`
- 前端：`frontend/src/api/modules.ts`、`frontend/api-interface.js`、`frontend/public/api-interface.js`
- 演示入口：Vue 用户端、Vue 管理入口 iframe、静态工作台、任务中心、知识库、工单详情和管理端页面

## 接口契约表

| 模块 | 前端调用 | 后端真实接口 | 状态 | P0 处理 |
| --- | --- | --- | --- | --- |
| 登录 | `POST /api/auth/login` | `POST /api/auth/login` | 真实可用 | 保持并验证 |
| 注册 | `POST /api/auth/register` | `POST /api/auth/register` | 真实可用 | 保持并验证 |
| 退出 | `POST /api/auth/logout` | `POST /api/auth/logout` | 真实可用 | 保持并验证 |
| 找回密码 | `POST /api/auth/reset-password` | 无 | 前端预留/疑似缺失 | Vue 演示页降级为提示，不请求后端 |
| 当前用户 | `GET /api/auth/me` | 无 | 前端预留 | 非 P0，保留标记 |
| 设备列表 | `GET /api/devices` | `GET /api/devices` | 真实可用 | 保持并验证 |
| 设备详情 | `GET /api/devices/{id}` | `GET /api/devices/{id}` | 真实可用 | 保持并验证 |
| 设备创建 | `POST /api/devices` | `POST /api/devices` | 真实可用，需管理员/审核员 | 保持并验证管理端 |
| 设备更新 | `PUT /api/devices/{id}` | 无 | 前端预留 | 非 P0 |
| 设备健康 | `GET /api/devices/{id}/health` | 无 | 前端预留 | 非 P0 |
| 知识库列表 | `GET /api/knowledge` / `GET /api/knowledge/documents` | 两者均存在 | 真实可用 | 保持并验证 |
| 知识详情 | `GET /api/knowledge/{id}` / `GET /api/knowledge/documents/{id}/viewer` | 两者均存在 | 真实可用 | 保持并验证 |
| 知识上传 | `POST /api/knowledge/documents` | `POST /api/knowledge/documents` | 真实可用 | 保持并验证 |
| 通用上传 | `POST /api/upload` | `POST /api/upload` | 真实可用但不入知识库 | 标记为非知识入库接口 |
| 知识审核 | `POST /api/knowledge/documents/{id}/approve` / `reject`，`POST /api/experiences/{id}/approve` / `reject` | 均存在 | 真实可用 | 保持并验证管理端 |
| 知识检索 | `POST /api/knowledge/search` | `POST /api/knowledge/search` | 真实可用 | 保持并验证 |
| 混合检索 | `POST /api/knowledge/search/hybrid` | `POST /api/knowledge/search/hybrid` | 真实可用 | 保持并验证 |
| 旧多模态检索 | `POST /api/search/multimodal` | `POST /api/search/multimodal` | 兼容可用 | 保持并验证 |
| AI SSE 问答 | `POST /api/ai/chat` | `POST /api/ai/chat` | 真实可用 SSE | 保持并验证 `text/event-stream` |
| 工单列表/详情/创建 | `GET/POST /api/work-orders...` | 对应存在 | 真实可用 | 保持并验证 |
| 工单更新 | `PUT /api/work-orders/{id}` | Service 已有，Controller 原未暴露 | 路径不一致/P0 | 已补兼容 Controller |
| 工单关闭 | `POST /api/work-orders/{id}/close` | Service 已有，Controller 原未暴露 | 路径不一致/P0 | 已补兼容 Controller |
| AI 反馈 | `POST /api/ai/feedback` | `POST /api/ai/feedback` | 真实可用 | 保持并验证 |
| 反馈审核 | `GET /api/audit/feedbacks`，`POST /api/audit/feedback/{id}` | 均存在 | 真实可用 | 保持并验证 |
| 管理员总览 | `GET /api/admin/overview` | `GET /api/admin/overview` | 真实可用，需权限 | 保持并验证管理员 |
| 用户 | `GET /api/users`，`PATCH /api/users/{id}/status`，`POST /api/admin/users` | 均存在 | 真实可用，部分需管理员 | `PATCH` 已加入 CORS 方法 |
| 日志 | `GET/POST /api/admin/logs` | 均存在 | 真实可用 | 保持并验证 |
| 图片识别 | `POST /api/ai/image-recognition` | 无；真实视觉为 `POST /api/ai/vision/extract` | 前端预留/路径不一致 | 非 P0，后续统一 |

## 不一致问题

| 优先级 | 问题 | 影响 | 处理 |
| --- | --- | --- | --- |
| P0 | 静态工单详情页和管理端调用 `PUT /api/work-orders/{id}`，后端 Controller 未暴露 | 点击状态流转或派工保存会 404 | 已补兼容端点 |
| P0 | 静态工单详情页关闭动作调用 `POST /api/work-orders/{id}/close`，后端 Controller 未暴露 | 点击闭环确认会 404 | 已补兼容端点 |
| P0 | Vue 找回密码调用 `POST /api/auth/reset-password`，后端无真实接口 | 点击后 404 | 已改为演示提示 |
| P0 | 管理员用户启停使用 `PATCH /api/users/{id}/status`，CORS 方法未包含 `PATCH` | 跨域直连时预检失败 | 已补 CORS 兼容 |
| P1 | `GET /api/auth/me` 仅前端本地模拟 | 刷新当前用户资料不能访问后端 | 后续补真实接口 |
| P1 | `POST /api/ai/image-recognition` 与真实视觉接口不一致 | 图片识别功能若启用会 404 | 后续统一为 `/api/ai/vision/extract` 或补别名 |
| P2 | `PUT /api/devices/{id}`、`GET /api/devices/{id}/health` 为前端预留 | 设备维护/健康详情按钮未来可能失败 | 后续按设备管理需求补齐 |

## 修复项

- `WorkOrderController` 增加 `PUT /api/work-orders/{id}`，复用现有 `WorkOrderService.update`。
- `WorkOrderController` 增加 `POST /api/work-orders/{id}/close`，复用现有 `WorkOrderService.close`。
- `AuthSiteView` 的忘记密码模式改为演示提示，不再请求不存在的后端接口。
- `WebConfig` CORS 允许方法加入 `PATCH`，支持管理端用户启停跨域预检。
- 新增 `WorkOrderControllerTest` 覆盖工单更新和关闭兼容入口。

## 验证结果

- 后端目标测试通过：`./mvnw.cmd "-Dtest=WorkOrderControllerTest" test`，2 个用例通过。
- 后端应用上下文测试通过：`./mvnw.cmd "-Dtest=AifixApplicationTests" test`，1 个用例通过。
- 后端服务测试通过：`./mvnw.cmd "-Dtest=WorkOrderControllerTest,WorkOrderServiceTest" test`，6 个用例通过。
- 前端构建通过：`npm run build`。
- 本地容器联调通过：已重建 `aifix-backend` 和 `aifix-frontend`，`GET /api/health`、`POST /api/auth/login`、`POST /api/work-orders`、`PUT /api/work-orders/{id}`、`POST /api/work-orders/{id}/close`、`GET /api/admin/overview` 均返回 `code=200`。
- AI SSE 入口验证通过：`POST /api/ai/chat` 返回 HTTP 200，`Content-Type` 为 `text/event-stream`。
- CORS 预检通过：`OPTIONS /api/users/1/status` 携带 `Access-Control-Request-Method: PATCH` 返回 200，`Access-Control-Allow-Methods` 包含 `PATCH`。
- 前端入口验证通过：`http://localhost:5173/#/user/forgot` 返回 200；找回密码页面点击提交只显示演示提示，不再请求 `/api/auth/reset-password`。

## 仍需后续完善

- `GET /api/auth/me` 当前仅前端本地模拟。
- `POST /api/auth/reset-password` 不在本次范围，后续如需真实找回密码需设计短信或邮件流程。
- `PUT /api/devices/{id}`、`GET /api/devices/{id}/health` 为前端预留。
- `POST /api/ai/image-recognition` 与真实 `/api/ai/vision/extract` 需要统一。
- 工单更新/关闭本次仅做演示兼容，未扩展复杂派工、流程流转和审计日志语义。
