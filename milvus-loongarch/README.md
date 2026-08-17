# Milvus LoongArch64 本地化编译与连通性测试（POC）

Milvus `v2.6.14`（milvus-io/milvus @ `8222eca`）在 **LoongArch64 + 银河麒麟 V11 (Swan25)** 上的源码级本地化编译、独立部署与客户端连通性验证材料。

> 本目录只包含**源码补丁、构建/部署脚本、配置与验收记录**，不包含二进制产物。
> 二进制（`milvus` / `etcd` / `minio`）通过 GitHub Releases 附件分发，见下方「二进制获取」。

## 已验证结论（2026-08-07/08 实测）

| 项 | 结果 |
|---|---|
| Milvus standalone 二进制 | ✅ 编译成功（`bin/milvus`，约 254 MB，loongarch64 ELF） |
| etcd 3.5.17 | ✅ 编译并运行（`ETCD_UNSUPPORTED_ARCH=loong64`） |
| MinIO | ✅ 编译并运行（API :9000 / Console :9001） |
| Milvus 服务 | ✅ `19530`(gRPC+REST) 与 `9091`(health/metrics) 监听 |
| 组件健康 | ✅ MixCoord / QueryNode / DataNode / Proxy / StreamingNode 全部 Healthy |
| 客户端连通性 | ✅ REST v2 全链路：建集合→插入→加载→向量检索→计数→删除，全部 `code:0`，检索结果正确 |
| RocksMQ | ✅ 数据写入 vmuser 可写路径 `rdb_data/`，不再报 `/var/lib/milvus` 权限错误 |

详细验收：见 [`verification/report-2026-08-08.md`](verification/report-2026-08-08.md)。
构建失败复盘与比赛讲解：见 [`docs/loongarch-build-retrospective-2026-08.md`](docs/loongarch-build-retrospective-2026-08.md)。

## 目录结构

```
milvus-loongarch/
├── README.md                      # 本文件
├── docs/
│   ├── build-guide.md             # 构建步骤（环境/依赖/补丁/命令）
│   ├── loongarch-build-retrospective-2026-08.md # 龙芯失败日志复盘与比赛说明
│   ├── loongarch-env-sync-2026-08.md # 本机 env 同步与龙芯本地模型地址规则
│   ├── deploy-and-verify.md       # 部署与连通性验收手册
│   ├── deploy-app-local-milvus-2026-08-08.md # 后端接入本机 Milvus 部署记录
│   ├── local-llm-rerank-embed-2026-08-08.md  # llama.cpp rerank/embedding 本地化
│   ├── local-ocr-tesseract-2026-08-08.md     # OCR 本地化（Tesseract）
│   ├── team-sync-guide.md         # 模型与 Milvus 团队同步方案
│   └── troubleshooting.md         # 踩坑记录与解决办法
├── patches/                       # loong64 适配补丁（源码级，不含二进制）
│   ├── milvus-loongarch.patch     # milvus-io/milvus @8222eca 上的 9 个文件改动
│   ├── boost-file-source.patch    # boost 源码本地化（conandata.yml）
│   ├── flex-loongarch.patch       # flex conan recipe：loong64 config.guess/sub
│   ├── libunwind-loongarch.patch  # libunwind conan recipe：loong64 config.guess/sub
│   └── cargo-config.toml          # tantivy cargo git-fetch-with-cli
├── scripts/
│   ├── bootstrap-loongarch.sh     # 一键构建/启动/验收（默认断点续跑、不清数据）
│   ├── build-deps.sh              # 一键构建 etcd 3.5.17 + MinIO（原始脚本）
│   ├── build-etcd.sh              # 单独构建 etcd
│   ├── build-minio.sh             # 单独构建 MinIO
│   ├── build-milvus-loong64.sh    # 复现 Milvus loong64 构建（新增，封装 make milvus）
│   ├── build-llama-cpp-loong64.sh # 编译 llama.cpp（loong64）
│   ├── download-models.sh         # 一键下载 bge-reranker/bge-m3 GGUF
│   ├── start-etcd.sh              # 启动 etcd（自动判断 new/existing）
│   ├── start-minio.sh             # 启动 MinIO
│   ├── start-milvus-standalone.sh # 启动 Milvus standalone（tmux/nohup）
│   ├── stop-all.sh                # 停止 milvus/etcd/minio
│   ├── verify-connectivity.sh     # 一键验收：etcd/minio/milvus 健康 + REST 全链路
│   └── scripts/                  # 模型网关相关辅助脚本（本地不再使用 SSH 隧道）
├── config/
│   ├── milvus.yaml                # 实际运行使用的完整配置（默认值）
│   ├── user.yaml                  # 关键覆盖：etcd/minio/localStorage/rocksmq 路径
│   ├── glog.conf                  # gRPC 日志配置
│   └── embedEtcd.yaml             # 备用：内嵌 etcd 配置（早期尝试）
└── verification/
    ├── report-2026-08-08.md       # 验收报告（推荐从这开始看）
    ├── rest-connectivity-test.txt # REST 全链路测试原始输出
    ├── versions.txt               # 目标机环境与产物版本
    ├── logs/                      # 运行日志（关键日志为 tail 摘录）
    └── build/                     # 构建日志摘录（完整日志在构建机）
```

## 快速开始

在 **LoongArch64 + 银河麒麟** 目标机上（已具备 Go 1.25.8 loong64、gcc 12、cmake 3.27.9、conan 1.x）：

```bash
# 推荐：一键检查补丁、复用/构建依赖、启动并验收（不会清理已有数据）
export MILVUS_POC_BASE=/home/vmuser/milvus-loongarch-poc
bash scripts/bootstrap-loongarch.sh

# 如果明确需要重新编译，再执行：
MILVUS_FORCE_BUILD=1 MILVUS_BUILD_JOBS=1 bash scripts/bootstrap-loongarch.sh
```

如需手动拆分步骤：

```bash
# 1. 准备源码（v2.6.14 对应提交）
git clone --depth 1 https://github.com/milvus-io/milvus.git src
cd src && git checkout 8222eca

# 2. 应用补丁
git apply ../patches/milvus-loongarch.patch
# flex/libunwind/boost 三个补丁按 docs/build-guide.md 应用

# 3. 构建依赖（etcd + minio）
bash scripts/build-deps.sh

# 4. 构建 Milvus（C++ core + Go 二进制）
bash scripts/build-milvus-loong64.sh "$PWD/src"

# 5. 部署并验收
bash scripts/start-etcd.sh
bash scripts/start-minio.sh
bash scripts/start-milvus-standalone.sh
bash scripts/verify-connectivity.sh
```

## 二进制获取

| 组件 | 版本 | 获取方式 |
|---|---|---|
| milvus | v2.6.14 loong64 | 本仓库 GitHub Releases 附件 `milvus-loong64.tar.gz` |
| etcd | v3.5.17 loong64 | 同上 `etcd-loong64.tar.gz` |
| minio | RELEASE.2025-10-15T17-29-55Z loong64 | 同上 `minio-loong64.tar.gz` |

发布流程（任选）：

```bash
# 方式 A：GitHub CLI
gh release create v0.1.0-loong64 \
  milvus-loong64.tar.gz etcd-loong64.tar.gz minio-loong64.tar.gz \
  --title "Milvus LoongArch64 本地化二进制" --notes "见 README"

# 方式 B：网页 Releases 页面上传附件
```

## 发布打包（Release 附件）

在构建机上打一个可运行的发布包（**必须包含动态库**，二进制 rpath 指向构建机绝对路径）：

```bash
BASE=/home/vmuser/milvus-loongarch-poc
REL=/tmp/milvus-release
rm -rf "$REL" && mkdir -p "$REL/milvus"
cp -a "$BASE/src/bin/milvus" "$REL/milvus/"
cp -a "$BASE/src/internal/core/output/lib" "$REL/milvus/lib"
cp -a "$BASE/src/internal/core/output/lib64" "$REL/milvus/lib64"
cp -a "$BASE/connectivity-independent/config" "$REL/milvus/config"
cp -a milvus-loongarch/scripts "$REL/milvus/scripts"
tar -czf "$REL/milvus-loong64.tar.gz" -C "$REL" milvus
ls -lh "$REL/milvus-loong64.tar.gz"
```

> ⚠️ 目标机运行前：
> 1. 解压后二进制自带 rpath 是构建机绝对路径，**目标机需设置**
>    `export LD_LIBRARY_PATH=$PWD/lib:$PWD/lib64`（或用 `patchelf --set-rpath` 改写）。
> 2. etcd 启动必须 `ETCD_UNSUPPORTED_ARCH=loong64`。
> 3. `config/user.yaml` 中的绝对路径按目标机实际位置修改。

## 环境与产物版本（实测）

- 系统：银河麒麟高级服务器操作系统 V11 (Swan25)，`uname -m` = `loongarch64`
- Go：go1.25.8 linux/loong64；GCC：12.3.1 (kylin)；CMake：3.27.9
- Milvus 二进制：`src/bin/milvus`，254303728 字节，链接 `libmilvus_core.so` 等动态库
- 详见 [`verification/versions.txt`](verification/versions.txt)

## 2026-08-08 本地化进展

> 📌 后端已部署到龙芯生产并接入本机原生 Milvus，见 [docs/deploy-app-local-milvus-2026-08-08.md](docs/deploy-app-local-milvus-2026-08-08.md)。
>
> 📌 rerank(bge-reranker-v2-m3) 与 embedding(bge-m3) 已在龙芯本地化（llama.cpp systemd），见 [docs/local-llm-rerank-embed-2026-08-08.md](docs/local-llm-rerank-embed-2026-08-08.md)；团队同步见 [docs/team-sync-guide.md](docs/team-sync-guide.md)。
>
> 📌 OCR 已本地化（Tesseract，18082），见 [docs/local-ocr-tesseract-2026-08-08.md](docs/local-ocr-tesseract-2026-08-08.md)。
