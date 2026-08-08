# 踩坑记录（LoongArch64）

## 1. RocksMQ 启动失败：`[FATAL] fail to init rocksmq` / `mkdir /var/lib/milvus: permission denied`

- **现象**：Milvus standalone 初始化 MixCoord 时 FATAL，`path=/var/lib/milvus/rdb_data`。
- **原因**：`localStorage.path` 只改缓存路径；RocksMQ 仍使用默认路径 `/var/lib/milvus/rdb_data`，普通用户无权限创建 `/var/lib/milvus`。
- **修复**：`user.yaml` 中显式设置：
  ```yaml
  rocksmq:
    path: /home/vmuser/milvus-loongarch-poc/connectivity-independent/rdb_data
  ```
- **验证**：重启后 `rdb_data/` 出现 `CURRENT`、`*.log`、`IDENTITY` 等 RocksDB 文件，日志不再 FATAL。

## 2. etcd：`running etcd on unsupported architecture since ETCD_UNSUPPORTED_ARCH is set`

- 上游 etcd 未声明支持 loong64，运行时必须：
  ```bash
  export ETCD_UNSUPPORTED_ARCH=loong64
  ```
- 不设置会直接拒绝启动；设置后为预期日志（error 级别但属正常提示）。

## 3. Go 链接：`multiple definition of make_fcontext/jump_fcontext/ontop_fcontext`（boost_context）

- **现象**：`make milvus` 的 build-go 阶段，`libboost_context.a` 与其它对象重复定义 fcontext 符号。
- **修复**：`Makefile` 对 loong64 增加：
  ```make
  LOONGARCH_CGO_LDFLAGS := -L$(PWD)/internal/core/output/lib64 -Wl,-u,make_fcontext -Wl,-u,jump_fcontext -Wl,-u,ontop_fcontext -lboost_context
  ```
  并在 build-go 的 `CGO_LDFLAGS` 中追加该变量（见 `patches/milvus-loongarch.patch`）。

## 4. autotools 不识别 loongarch64（flex / libunwind）

- `config.guess`/`config.sub` 版本过旧导致 `unrecognized: loongarch64`。
- 修复：conan recipe 构建时从 `/usr/share/automake-1.16` 复制新版 `config.guess/sub` 到源码目录（见 `flex-loongarch.patch`、`libunwind-loongarch.patch`）。

## 5. 上游脚本硬编码 `CPU_TARGET=avx`

- `scripts/3rdparty_build.sh` 原为 `export CPU_TARGET=avx`，loong64 不支持 AVX。
- 修复：`uname -m == loongarch64` 时 `CPU_TARGET=""`（见 `milvus-loongarch.patch`）。

## 6. 依赖下载不稳定（boost 等）

- jfrog/sourceforge 下载失败导致 conan 构建中断。
- 修复：`boost-file-source.patch` 将 `conandata.yml` 的 URL 改为本地已验证压缩包 `file:///home/vmuser/milvus-loongarch-poc/downloads/boost_1_83_0.verified.tar.bz2`；tantivy 设置 `.cargo/config.toml` 的 `git-fetch-with-cli=true`。

## 7. `sonic/ast` 不支持 loong64

- 启动日志 WARNING：`sonic/ast only supports (go1.17~1.24 && amd64 CPU) or (go1.20~1.24 && arm64 CPU)... fallback to encoding/json`。
- 影响：JSON 序列化性能回退，功能正常，可忽略。

## 8. etcd 重启时 `--initial-cluster-state new` 报错

- 已有 `etcd-data/` 时用 `new` 会报 cluster ID 不匹配；重启使用 `existing`（`start-etcd.sh` 已自动判断）。

## 9. MinIO 版本显示 `DEVELOPMENT.GOGET`

- 从源码 tarball `go build` 未注入版本号所致，属正常；不影响功能。