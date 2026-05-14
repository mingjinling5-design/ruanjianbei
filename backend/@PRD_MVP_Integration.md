# 核心需求 - MVP联调集成基建 (PRD_MVP_Integration)

## 1. 跨域与静态资源映射 (CORS & WebMvcConfig)
- 编写全局 `WebMvcConfig`。
- 允许所有源（`*` 或特定前端端口）、所有 Header、所有请求方法（GET/POST/PUT/DELETE/OPTIONS）跨域。
- 配置文件本地上传路径的虚拟映射（如将 `/api/files/**` 映射到本地磁盘的 `./uploads/` 目录）。

## 2. 基础通用文件上传 (File Upload)
- 提供接口：`POST /api/upload`。
- 接收 `MultipartFile` 文件，生成 UUID 文件名保存至本地 `./uploads/` 目录。
- 统一返回格式中 `data` 携带文件的访问 URL，供前端入库保存。

## 3. 接口文档集成 (Knife4j / Swagger3)
- 引入 `knife4j-openapi3-jakarta-spring-boot-starter` 依赖。
- 编写配置类，生成标准的在线接口文档。
- 接口按功能分组：认证模块、知识库模块、SOP模块、设备模块、大模型模块。

## 4. 大模型 SSE 接口兜底 (Mock 流式输出)
- 确保此前规划的 `POST /api/ai/chat` 接口能正常返回 `text/event-stream`。
- 暂时不直连云端真实大模型，直接在 Service 中用 `Thread.sleep` 模拟网络延迟，循环输出一段固定的 Mock 文本（如：“您好，我是设备检修智能助手。根据您的描述，建议检查变频器负载...”），让前端顺利联调打字机效果。