# AIFix V1.0.0 安装包

1. 复制 .env.example 为 .env。
2. 将所有 CHANGE_ME 值替换为真实配置，尤其是数据库密码、JWT 密钥和 DashScope Key。
3. Windows 执行 .\start.ps1；Linux 执行 docker compose up -d。
4. 用户入口为 http://localhost:5173/user/login，管理员入口为 http://localhost:5173/admin/login。
5. 健康检查执行 .\health-check.ps1 或访问 http://localhost:8080/api/health。
6. 停止服务执行 .\stop.ps1；脚本不会删除数据卷。

生产部署、备份、升级、故障和安全要求见交付材料/05_软件安装部署文档.md。
