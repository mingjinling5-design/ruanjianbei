# 模型与 Milvus 如何同步给队友（团队协作方案）

原则：**代码/脚本进 GitHub，二进制/大模型走 Release 或模型仓库，不进 Git 历史。**

## 1. 代码、补丁、脚本、配置 → GitHub（本仓库 frontend 分支）

`milvus-loongarch/` 已包含：构建脚本、loong64 补丁、运行配置、验收记录、llama.cpp 构建/模型下载脚本、部署文档。队友 `git pull` 即可。

## 2. 本地模型（GGUF，GB 级）→ 不进 Git，用一键脚本下载

队友/现场执行（已入库）：

```bash
bash milvus-loongarch/scripts/download-models.sh
# 下载 bge-reranker-v2-m3-Q8_0.gguf (582MB) + bge-m3-Q4_K_M.gguf (418MB)
# 自动走 HuggingFace 直连，失败切 hf-mirror.com
```

- 模型文件从 HuggingFace / ModelScope 拉取，天然跨平台（x86_64/loong64 通用 GGUF）。
- 若比赛要求完全离线分发：把两个 gguf 打进 GitHub Releases 附件（各 <2GB，可传）或网盘。

## 3. Milvus 二进制 → 不提交 Git，走 GitHub Releases（或 Windows 用 Docker）

| 场景 | 方式 |
|---|---|
| Windows 开发 | 不需要二进制：`docker compose --profile vector up -d`（milvusdb/milvus:v2.6.14，与龙芯同版本） |
| 龙芯/麒麟现场部署 | GitHub Releases 附件：`milvus-loong64.tar.gz`（含 bin + 运行时动态库 + config + scripts） |

Release 打包命令（构建机上执行，README 已含）：

```bash
BASE=/home/vmuser/milvus-loongarch-poc
REL=/tmp/milvus-release; rm -rf "$REL" && mkdir -p "$REL/milvus"
cp -a "$BASE/src/bin/milvus" "$REL/milvus/"
cp -a "$BASE/src/internal/core/output/lib" "$REL/milvus/lib"
cp -a "$BASE/src/internal/core/output/lib64" "$REL/milvus/lib64"
cp -a "$BASE/connectivity-independent/config" "$REL/milvus/config"
cp -a milvus-loongarch/scripts "$REL/milvus/scripts"
tar -czf "$REL/milvus-loong64.tar.gz" -C "$REL" milvus
```

> ⚠️ lib+lib64 约 3GB，GitHub Releases 单文件上限 2GB → 建议用 `ldd bin/milvus` 只打包运行所需的 .so（约 1GB 内），或分卷，或走网盘/对象存储。
> ⚠️ 二进制 rpath 指向构建机绝对路径，目标机需 `export LD_LIBRARY_PATH=$PWD/lib:$PWD/lib64`。

发布动作（需要 GitHub 认证）：

```bash
gh release create v0.1.0-loong64 milvus-loong64.tar.gz \
  --title "Milvus LoongArch64 本地化二进制" --notes "见 milvus-loongarch/README.md"
# 或直接在 GitHub Releases 网页上传附件
```

## 4. 队友拿到后怎么用

```bash
# 1) 代码
git pull origin frontend
# 2) 模型（每台机器一次）
bash milvus-loongarch/scripts/download-models.sh
# 3) Windows：Docker Milvus（同 v2.6.14）+ 本地 llama.cpp（x86_64 有官方预编译版，同样跑两个 server）
# 4) 龙芯：bash milvus-loongarch/scripts/build-llama-cpp-loong64.sh && 按 docs/local-llm-rerank-embed-2026-08-08.md 起服务
```

## 5. 不建议做的事

- ❌ 把 `.gguf` / `milvus` 二进制 / `etcd` / `minio` 提交进 Git（体积大、历史膨胀、仓库会被拒）。
- ❌ 把龙芯机器的数据库/模型目录直接拷进仓库（含密钥与运行时数据）。