# 部署与连通性验收手册（LoongArch64 standalone）

> ⚠️ **Milvus 是应用后端的必需环境**：没有 Milvus 不启动应用后端（先按本手册部署 Milvus，或本地 docker compose --profile vector up -d），不以降级启动替代。

## 1. 部署拓扑（POC 实测）

```
Milvus standalone (loong64, 19530 gRPC/REST, 9091 health)
 ├── etcd 3.5.17 (127.0.0.1:2379)   —— 元数据 / 服务发现
 └── MinIO      (127.0.0.1:9000/9001) —— 对象存储（remote 模式）
```

- 所有数据目录都在 **vmuser 可写路径**下（这是本次修复的关键）：
  - etcd：`<BASE>/connectivity-independent/etcd-data`
  - MinIO：`<BASE>/connectivity-independent/minio-data`
  - Milvus 缓存：`<BASE>/connectivity-independent/milvus-data`（`localStorage.path`）
  - **RocksMQ：`<BASE>/connectivity-independent/rdb_data`（`rocksmq.path`）**

## 2. 配置文件

运行时配置目录：`<BASE>/connectivity-independent/config`，通过 `MILVUSCONF` 环境变量指定。

- `config/milvus.yaml`：完整配置（默认值 + 注释），实际运行即此文件。
- `config/user.yaml`：覆盖文件（`user.yaml` 优先于 `milvus.yaml`），内容：

```yaml
etcd:
  endpoints: 127.0.0.1:2379
  rootPath: by-dev-loongarch-connectivity   # 独立前缀，便于清理/隔离
minio:
  address: 127.0.0.1:9000
  port: 9000
  accessKeyID: minioadmin
  secretAccessKey: minioadmin
  bucketName: milvus
  rootPath: milvus-connectivity
common:
  storageType: remote
localStorage:
  path: <BASE>/connectivity-independent/milvus-data
log:
  level: debug
  asyncWriteEnable: false
rocksmq:
  path: <BASE>/connectivity-independent/rdb_data   # 关键修复
```

> ⚠️ **RocksMQ 路径陷阱**：`localStorage.path` 只改缓存目录；RocksMQ 默认仍用 `/var/lib/milvus/rdb_data`，
> 非 root 运行会 `mkdir /var/lib/milvus: permission denied` 导致 `[FATAL] fail to init rocksmq`。
> 必须显式设置 `rocksmq.path` 到可写目录（见 `docs/troubleshooting.md`）。

## 3. 启动步骤

```bash
BASE=/home/vmuser/milvus-loongarch-poc

# 1) etcd（必须带 ETCD_UNSUPPORTED_ARCH=loong64）
ETCD_UNSUPPORTED_ARCH=loong64 $BASE/tools/etcd/etcd \
  --name default \
  --data-dir $BASE/connectivity-independent/etcd-data \
  --listen-client-urls http://127.0.0.1:2379 \
  --advertise-client-urls http://127.0.0.1:2379 \
  --listen-peer-urls http://127.0.0.1:2380 \
  --initial-advertise-peer-urls http://127.0.0.1:2380 \
  --initial-cluster default=http://127.0.0.1:2380 \
  --initial-cluster-state new    # 已有数据时改为 existing

# 2) MinIO
$BASE/tools/minio/minio server $BASE/connectivity-independent/minio-data \
  --address 127.0.0.1:9000 --console-address 127.0.0.1:9001

# 3) Milvus standalone
export MILVUSCONF=$BASE/connectivity-independent/config
$BASE/src/bin/milvus run standalone
```

也可直接使用仓库脚本：`scripts/start-etcd.sh`、`scripts/start-minio.sh`、`scripts/start-milvus-standalone.sh`、`scripts/stop-all.sh`。

## 4. 清理与重建（干净环境）

```bash
export ETCDCTL_API=3
$BASE/tools/etcd/etcdctl --endpoints=http://127.0.0.1:2379 \
  del by-dev-loongarch-connectivity --prefix
# 然后重启 Milvus（元数据会自动重建）
```

## 5. 验收命令

```bash
# 端口
ss -ltnp | grep -E ':19530|:9091|:2379|:9000|:9001'

# Milvus 健康
curl -i http://127.0.0.1:9091/healthz
# 期望：HTTP 200，JSON 含 mixcoord/querynode/datanode/proxy/streamingnode 均 code=1

# etcd 健康
$BASE/tools/etcd/etcdctl --endpoints=http://127.0.0.1:2379 endpoint health

# MinIO 健康
curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:9000/minio/health/live
curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:9000/minio/health/ready

# 客户端连通性（REST v2，HTTP 与 gRPC 同端口 19530）
curl -s -X POST http://127.0.0.1:19530/v2/vectordb/collections/list \
  -H 'Content-Type: application/json' -d '{}'
# 期望：{"code":0,"data":[]}
```

一键验收：`bash scripts/verify-connectivity.sh`。

## 6. 客户端连通性测试（真实数据链路）

使用 Milvus REST v2 API（`proxy.http.enabled=true` 时与 gRPC 共用 19530 端口）执行：
`list → create → insert → load → search → query count → drop`，全部 `code:0`，且向量检索返回正确近邻。

原始输出见 `verification/rest-connectivity-test.txt`，报告见 `verification/report-2026-08-08.md`。

> 说明：`pymilvus`/`grpcio` 在 loong64 暂无 PyPI wheel（实测 `pip download --only-binary` 无匹配），
> 故客户端测试使用 Milvus 官方 REST v2 接口（HTTP/1.1，curl/urllib 即可），同样覆盖 proxy→coordinator→存储全链路。