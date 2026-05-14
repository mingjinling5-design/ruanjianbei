# 比赛部署策略

## 1. 结论

最终部署不使用 Docker。目标环境采用：

```text
LoongArch + 银河麒麟 V11/V10
  ├─ Java 17
  ├─ Spring Boot jar
  ├─ 目标机可运行版本 MySQL
  └─ 云端 Milvus 兼容向量数据库
```

开发阶段保持不变，可以继续使用本地 Docker Compose 快速拉起 MySQL、Redis、Milvus 等依赖。

## 2. 为什么这样调整

LoongArch 上第三方 Docker 镜像的 `linux/loong64` 支持不稳定，尤其是 Milvus、etcd、MinIO 等镜像不能作为比赛最后阶段的确定交付基础。

比赛重点是后端业务闭环和演示效果，不适合把时间投入到 LoongArch 镜像适配。因此最终迁移只保证 Java jar 和 MySQL 本地运行，向量检索使用云端服务。

## 3. 部署配置

目标服务器需要配置：

```bash
export MYSQL_URL="jdbc:mysql://127.0.0.1:3306/aifix?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
export MYSQL_USERNAME="root"
export MYSQL_PASSWORD="your-password"
export AIFIX_JWT_SECRET="change-this-secret"
export DASHSCOPE_API_KEY="your-dashscope-api-key"
export MILVUS_URI="your-cloud-vector-uri"
export MILVUS_TOKEN="your-cloud-vector-token"
export MILVUS_DATABASE="default"
export MILVUS_COLLECTION="aifix_knowledge_chunks"
```

启动命令：

```bash
java -jar Aifix-0.0.1-SNAPSHOT.jar
```

## 4. 后续开发重点

- 接入云端 Milvus 兼容 SDK。
- 实现审核通过后的文档解析、分块、Embedding、向量写入。
- 增加一键初始化管理员和审核员账号能力。
- 编写目标服务器部署脚本和启动脚本。
