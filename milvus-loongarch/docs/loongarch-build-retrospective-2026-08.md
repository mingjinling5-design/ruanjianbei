# 龙芯 LoongArch64 本地编译复盘与比赛说明

更新时间：2026-08-18
适用版本：Milvus v2.6.14，源码提交 `8222eca`
目标环境：银河麒麟 V11 / `loongarch64`

## 一句话结论

我们不是把 Milvus 当作黑盒镜像运行，而是在龙芯机器上针对 LoongArch64 从源码完成了依赖、C++ 核心和 Go 主程序的本地编译，并用 etcd + MinIO + standalone Milvus 完成了 REST v2 全链路验收。最终产物是约 243 MB 的 LoongArch ELF，可执行文件的动态库依赖全部可解析。

现场一键恢复、启动和验收：

```bash
cd /home/vmuser/ruanjianbei/milvus-loongarch
bash scripts/bootstrap-loongarch.sh
```

脚本默认复用已经验证的 `bin/milvus`，不会删除 etcd、MinIO、Milvus 或 RocksMQ 数据；需要从源码重新编译时才显式执行：

```bash
MILVUS_FORCE_BUILD=1 MILVUS_BUILD_JOBS=1 bash scripts/bootstrap-loongarch.sh
```

## 构建环境

| 项目 | 实测值 |
| --- | --- |
| CPU/ABI | `loongarch64` / Linux LP64D |
| 系统 | 银河麒麟 V11，内核 `6.6.0-32.7.v2505.ky11.loongarch64` |
| Go | 1.25.8，`linux/loong64` |
| GCC | 12.3.1 |
| CMake | 3.27.9 |
| Conan | 1.x，Python 3.11 虚拟环境 |
| 构建策略 | CCache + `jobs=1`/串行关键阶段，允许断点续跑 |

龙芯 POC 工作区：`/home/vmuser/milvus-loongarch-poc`。完整原始日志不提交仓库，构建机上保留在该目录；仓库只保留关键摘录和脚本。

## “失败十多次”到底发生了什么

日志中的轮次是构建阶段的检查点，不是十几种互不相关的方案。现场记录为 Conan 依赖安装至少 14 轮、Milvus C++ 阶段 16 轮（`milvus-build-15..30`）、Go 链接阶段 6 轮（`milvus-go-build-1..6`），每次修复后都复用了前一轮已经完成的缓存。

| 阶段 | 日志证据 | 根因 | 最终处理 |
| --- | --- | --- | --- |
| 网络/依赖下载 | `conan-install-6.log`、`conan-install-7.log` | GitHub 超时；Boost 的 JFrog/SourceForge 下载失败或校验失败 | 保留已验证的 `boost_1_83_0.verified.tar.bz2`，Conan recipe 改为本地 `file://`；Go 使用 `goproxy.cn`，Cargo 使用系统 Git CLI |
| OpenSSL/LDAP ABI | `milvus-build-15.log`、`conan-install-14.log` | CMake 启动时 `libldap.so.2: undefined symbol: EVP_md2` | 依赖失败定位到宿主机 ABI 组合，修复/绕开该次错误后继续复用成功缓存 |
| autotools 架构识别 | `conan-install-4.log`、`conan-install-5.log`、`conan-install-8.log`、`conan-install-9.log` | 老版本 `config.guess/config.sub` 不认识 `loongarch64`，涉及 libbacktrace、libiberty、flex、libunwind | 对 flex/libunwind recipe 注入 `/usr/share/automake-1.16` 的新版脚本 |
| Conan recipe/补丁不完整 | `conan-install-10..13.log` | RocksDB 补丁缺失、路径不对或 patch stream 不完整 | 固化 POC recipes 和补丁缓存；脚本对可见 Conan cache 自动检查/应用补丁 |
| LoongArch 不支持 AVX | `milvus-build-19.log` 及 CMake 输出 | 上游第三方脚本默认 `CPU_TARGET=avx` | LoongArch 分支将 `CPU_TARGET` 置空，关闭不适用的 x86 指令路径 |
| Boost Context 链接 | `milvus-go-build-5.log` | `make_fcontext/jump_fcontext/ontop_fcontext/stack_traits` 多重定义，同时中间产物阶段提示找不到 `libmilvus_core.so` | Makefile 增加 LoongArch 专用 `CGO_LDFLAGS`，显式从 `lib64` 引入 `boost_context`，并取消 LoongArch 的 `with_jemalloc` 构建标签 |
| 运行时权限 | `verification/logs/milvus.log`、`troubleshooting.md` | RocksMQ 默认尝试创建 `/var/lib/milvus/rdb_data`，普通用户无权限 | `rocksmq.path` 指向工作区内可写的 `connectivity-independent/rdb_data` |
| etcd 架构保护 | `tools/dependency-build/etcd-build.log` | etcd 上游没有声明 Loong64 支持，默认会拒绝启动 | 运行 etcd 时固定设置 `ETCD_UNSUPPORTED_ARCH=loong64` |
| 配置与启动模式 | `verification/logs/mixcoord.log` | 误用 cluster 配置会触发 `rocksmq is only valid in standalone mode` | 固定使用 standalone，显式设置 `MILVUSCONF`，启动顺序为 etcd → MinIO → Milvus |

所以，真正的难点是“通用 x86 依赖链 + LoongArch 工具链 + 运行时拓扑”同时适配，而不是单纯把一个编译参数改成 `loong64`。

## 固化下来的修复点

仓库中的 `patches/milvus-loongarch.patch` 负责 Milvus 主源码适配：

- Makefile 增加 Boost Context 的 LoongArch CGO 链接参数；
- CMake 增加架构判断、禁用 LoongArch 不支持的 DiskANN/AVX 路径；
- LoongArch 跳过 vendored jemalloc 和 `with_jemalloc` 标签；
- Tantivy 优先使用工作区内 Cargo；
- 第三方依赖脚本在 LoongArch 下清空 `CPU_TARGET`。

`patches/flex-loongarch.patch`、`patches/libunwind-loongarch.patch`、`patches/boost-file-source.patch` 和 `patches/cargo-config.toml` 负责依赖侧适配。`scripts/bootstrap-loongarch.sh` 会在构建前对 POC 工作区里已经存在的 recipe/cache 做幂等检查，避免人工逐个定位补丁。

## 一键脚本做了什么

脚本不是一个不可解释的“黑盒按钮”，而是把现场顺序固定下来：

1. 校验 `loongarch64`、源码提交 `8222eca` 和构建锁；
2. 幂等应用主补丁、Conan recipe 补丁和 Cargo 网络配置；
3. 缺少 etcd/MinIO 时才构建，存在时直接复用；
4. 默认复用可执行的 Milvus，`MILVUS_FORCE_BUILD=1` 才重新执行 `make -j1 milvus`；
5. 不清理现有数据，按 etcd → MinIO → Milvus 顺序启动；
6. 等待 2379/9000/19530/9091 就绪；
7. 用随机测试集合执行 `list → create → insert → load → search → query → drop`，避免重复运行因固定集合名冲突。

每次运行日志位于：

```text
/home/vmuser/milvus-loongarch-poc/connectivity-independent/logs/bootstrap-*.log
```

## 比赛现场可直接展示的验收

```bash
BASE=/home/vmuser/milvus-loongarch-poc

uname -m
file "$BASE/src/bin/milvus"
ldd "$BASE/src/bin/milvus" | grep 'not found' || echo 'dynamic libraries: OK'

ss -ltnp | grep -E ':19530|:9091|:2379|:9000|:9001'
curl -i http://127.0.0.1:9091/healthz
"$BASE/tools/etcd/etcdctl" --endpoints=http://127.0.0.1:2379 endpoint health
bash scripts/verify-connectivity.sh
```

预期结果：`uname -m` 为 `loongarch64`，`file` 显示 `LoongArch`，`ldd` 没有 `not found`，Milvus healthz 返回 HTTP 200，验收脚本最后输出 `REST_V2_ALL_OK` 和 `验收通过`。

## 龙芯应用环境与本机的区别

龙芯上的应用不是直接读取本机 `.env`。当前生产服务使用：

```text
/opt/aifix/shared/aifix.env
```

龙芯环境的模型服务走本机 `127.0.0.1:18080/18081/18082/18083`，Milvus 走 `http://127.0.0.1:19530`；本机 Docker 开发环境则使用 Compose 服务名和本机的数据库/模型地址。发布应用时只替换 `/opt/aifix/releases/<release>` 中的 jar 和前端静态文件，保留并备份龙芯现有 `aifix.env`，禁止把本机 `.env` 覆盖过去，也禁止清空龙芯 Milvus 数据目录。

## 给评委的简短回答

> 我们遇到的不是业务代码层面的兼容性问题，而是 LoongArch 生态适配问题：旧 autotools 不识别架构、第三方脚本默认启用 AVX、Boost Context 在 CGO 链接阶段重复定义、Conan 外部源不稳定，以及 Milvus standalone 的 RocksMQ/etcd 运行时约束。我们把每一类失败都对应到源码补丁、依赖 recipe、环境变量或运行配置，并保留了完整日志和可续跑缓存。最后在龙芯上得到原生 LoongArch ELF，并通过 REST v2 从建集合、写入、加载到向量搜索的完整链路验收。

这体现的是可复现的工程化适配能力，而不是只在开发机上运行一个预编译容器。
