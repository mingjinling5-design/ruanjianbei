# Milvus LoongArch64 构建指南

本文档记录在 **LoongArch64 + 银河麒麟 V11 (Swan25)** 上从源码构建 Milvus v2.6.14 的完整过程，用于比赛复现与验收。

## 1. 构建环境（实测）

| 项 | 值 |
|---|---|
| 操作系统 | Kylin Linux Advanced Server V11 (Swan25) |
| 架构 | `loongarch64`（`uname -m`） |
| Go | `go1.25.8 linux/loong64`（`tools/go`，官方 loong64 工具链） |
| GCC | `12.3.1 (kylin 12.3.1-62.p04.ky11)` |
| CMake | `3.27.9` |
| Conan | 1.x（`tools/conan-venv`，Python 3.11 venv） |
| ccache | 已启用（`MILVUS_USE_CCACHE=ON`） |
| 其他 | OpenBLAS 头文件、automake 1.16（提供 loong64 版 `config.guess/sub`）、rust/cargo（tantivy） |

## 2. 源码

- 上游：`https://github.com/milvus-io/milvus.git`
- 提交：`8222eca enhance: Bump milvus & proto to v2.6.14 (#48727)`（对应 v2.6.14）
- POC 工作区：`/home/vmuser/milvus-loongarch-poc/src`（内部为独立 git 仓库，9 个文件有本地改动）

## 3. 补丁清单

### 3.1 `patches/milvus-loongarch.patch`（必须）

对上游 `8222eca` 的 9 个文件改动，全部为 loong64 适配：

| 文件 | 改动 |
|---|---|
| `Makefile` | 新增 `LOONGARCH_CGO_LDFLAGS`（`-L internal/core/output/lib64 -Wl,-u,make_fcontext -Wl,-u,jump_fcontext -Wl,-u,ontop_fcontext -lboost_context`），解决 boost_context 符号重复定义；loong64 下 `MILVUS_GO_BUILD_TAGS` 去 `with_jemalloc` |
| `internal/core/CMakeLists.txt` | loongarch64 架构判断与编译选项 |
| `internal/core/conanfile.py` | 依赖版本/选项适配（如 zstd、openssl 等覆盖） |
| `internal/core/thirdparty/CMakeLists.txt` | loong64 依赖构建参数 |
| `internal/core/thirdparty/bsoncxx/CMakeLists.txt` | 链接参数适配 |
| `internal/core/thirdparty/jemalloc/CMakeLists.txt` | loong64 构建适配 |
| `internal/core/thirdparty/knowhere/CMakeLists.txt` | 禁用/适配不支持指令 |
| `internal/core/thirdparty/tantivy/CMakeLists.txt` | cargo/rust 构建适配 |
| `scripts/3rdparty_build.sh` | `CPU_TARGET` 在 loongarch64 下置空（避免 `-mavx`），并保留 conan install 命令 |

应用方式：

```bash
cd src
git apply ../patches/milvus-loongarch.patch
```

### 3.2 conan recipe 补丁（依赖源码构建时需要）

- `patches/flex-loongarch.patch`：flex 的 conan recipe 在 loongarch64 下把系统 `config.guess`/`config.sub`（automake-1.16）复制进源码 `build-aux/`，否则 autotools 不认识 loongarch64。
- `patches/libunwind-loongarch.patch`：libunwind 的 conan recipe 同上，复制到 `config/`。
- `patches/boost-file-source.patch`：`conandata.yml` 将 boost 1.83.0 源码 URL 指向本地已验证压缩包（`downloads/boost_1_83_0.verified.tar.bz2`），规避 jfrog/sourceforge 下载不稳定。
- `patches/cargo-config.toml`：tantivy 绑定的 `.cargo/config.toml` 设置 `git-fetch-with-cli = true`（网络受限环境用系统 git 拉取依赖）。

这些补丁应用在 conan cache 的 recipe 源码目录中（`.conan/data/<pkg>/...`），由 conan 构建时生效；若完整复现依赖构建请参考 POC 机的 `conan-home` 与 `recipes/` 目录。

## 4. 依赖构建（etcd + MinIO）

`scripts/build-deps.sh` / `build-etcd.sh` / `build-minio.sh` 为实测脚本：

```bash
export PATH=$BASE/tools/go/bin:/usr/bin:/bin
export GOPATH=$HOME/go GOMODCACHE=$HOME/go/pkg/mod
export GOPROXY=https://goproxy.cn,direct
export GOSUMDB="sum.golang.org https://goproxy.cn/sumdb/sum.golang.org"
export GOOS=linux GOARCH=loong64 CGO_ENABLED=0
```

- **etcd v3.5.17**：`go build -trimpath -o tools/etcd/etcd ./etcd`（`ETCD_UNSUPPORTED_ARCH=loong64` 仅在**运行时**需要；构建时同样导出避免检查告警）
- **MinIO RELEASE.2025-10-15T17-29-55Z**：`go build -trimpath -o tools/minio/minio .`
- 构建产物：`tools/etcd/etcd`、`tools/etcd/etcdctl`、`tools/minio/minio`

## 5. Milvus 本体构建

### 5.1 关键命令（实测，来自构建日志）

C++ 核心（`internal/core`，cmake 配置）：

```bash
cd src/cmake_build
cmake -DBUILD_UNIT_TEST=OFF \
  -DCMAKE_INSTALL_PREFIX=$PWD/../internal/core/output \
  -DCMAKE_BUILD_TYPE=Release \
  -DCMAKE_CUDA_COMPILER=/usr/local/cuda/bin/nvcc \
  -DCMAKE_LIBRARY_ARCHITECTURE=loongarch64 \
  -DBUILD_COVERAGE=OFF -DMILVUS_GPU_VERSION=OFF -DMILVUS_CUDA_ARCH=DEFAULT \
  -DEMBEDDED_MILVUS=OFF -DBUILD_DISK_ANN=ON -DUSE_ASAN=OFF \
  -DUSE_DYNAMIC_SIMD=ON -DCPU_ARCH= -DUSE_OPENDAL=OFF \
  -DINDEX_ENGINE=KNOWHERE -DTANTIVY_FEATURES_LIST= \
  -DENABLE_GCP_NATIVE=OFF -DENABLE_AZURE_FS=ON \
  ../internal/core
```

依赖解析由 `scripts/3rdparty_build.sh` 内的 conan 完成：

```bash
conan install ${CPP_SRC_DIR} --install-folder conan --build=missing \
  -s build_type=Release -s compiler.version=12 -r default-conan-local -u
```

conan profile（实测）：`arch=loongarch64`、`compiler=gcc/12`、`compiler.libcxx=libstdc++11`、`tools.build:jobs=1`（loong64 上串行构建更稳）。

Go 二进制：

```bash
cd src
make milvus     # 目标 = build-cpp + print-build-info + build-go
```

产物：`src/bin/milvus`（约 254 MB，动态链接 `internal/core/output/lib*/`）。

### 5.2 一键复现脚本

`scripts/build-milvus-loong64.sh` 封装以上过程（含环境变量与补丁检查）。构建耗时参考：POC 机 4 核/11G 内存，C++ 依赖 + 核心编译约 1.5 天（分多次断点续传，`milvus-build-15..30`、`milvus-go-build-1..6` 共 22 轮日志）。

### 5.3 构建日志证据

`verification/build/` 收录关键日志摘录（完整日志在构建机 `/home/vmuser/milvus-loongarch-poc/`）：

- `conan-install-14.tail80.log`：conan 依赖安装（loongarch64 profile）
- `milvus-build-30.tail150.log`：C++ 核心最终编译
- `milvus-go-build-5.log`：Go 链接错误排查（boost_context 重复定义）
- `milvus-go-build-6.log`：最终成功

## 6. 已知提示

- `sonic/ast` 仅在 amd64/arm64 受支持，loong64 自动回退 `encoding/json`（启动日志 WARNING，不影响功能）。
- `make milvus` 的 `build-go` 需要 `CGO_ENABLED=1`，链接阶段依赖 `libmilvus_core.so` 与 `lib64/` 下的第三方动态库（Makefile 已通过 `LOONGARCH_CGO_LDFLAGS` 处理 boost_context 符号）。