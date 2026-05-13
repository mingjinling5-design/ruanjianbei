# 国企设备检修知识检索与作业系统前端

一个从零搭建的 Vue3 + Vite + Element Plus 前端项目，面向“中国软件杯 A1 基于多模态大模型技术的设备检修知识检索与作业系统”。

## 技术栈

- Vue 3
- Vite
- TypeScript
- Vue Router
- Pinia
- Element Plus
- Axios
- ECharts

## 页面

1. 登录页
2. 首页仪表盘
3. 智能检修助手
4. 多模态检索
5. 标准化作业指引
6. 知识库管理
7. 检修案例上传
8. 审核管理
9. 模型反馈修正
10. 用户与设备管理

## 运行

```bash
npm install
npm run dev
```

浏览器打开：

```text
http://localhost:5173
```

## 打包

```bash
npm run build
```

生成 `dist/`，可上传到银河麒麟服务器，用 Nginx 部署。

## 后端对接

开发环境默认通过 Vite 代理：

```ts
/api -> http://localhost:8080
```

后端建议统一返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

## 账号说明

当前使用前端 Mock 登录，任意账号密码可进入。进入后可在左侧底部切换角色：维修人员、审核员、管理员。
