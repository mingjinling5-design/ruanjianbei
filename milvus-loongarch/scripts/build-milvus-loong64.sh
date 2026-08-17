#!/usr/bin/env bash
# 复现 Milvus v2.6.14 LoongArch64 构建（银河麒麟 V11 / loongarch64）
# 用法：
#   bash build-milvus-loong64.sh [milvus-src-dir] [patch-dir]
# 环境要求（见 docs/build-guide.md）：
#   Go 1.25.8 linux/loong64、gcc 12、cmake 3.27.9、conan 1.x venv、ccache
set -euo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
SRC="${1:-$BASE/src}"
PATCH_DIR="${2:-$(cd "$(dirname "$0")/.." && pwd)/patches}"

export PATH="$BASE/tools/go/bin:$BASE/tools/conan-venv/bin:/usr/bin:/bin"
export GOPATH="$HOME/go"
export GOMODCACHE="$HOME/go/pkg/mod"
export GOPROXY="https://goproxy.cn,direct"
export GOSUMDB="sum.golang.org https://goproxy.cn/sumdb/sum.golang.org"
export CONAN_USER_HOME="$BASE/conan-home"

cd "$SRC"

echo "[1/4] 校验/应用 milvus-loongarch.patch"
if git apply --check "$PATCH_DIR/milvus-loongarch.patch" 2>/dev/null; then
    git apply "$PATCH_DIR/milvus-loongarch.patch"
    echo "已应用补丁"
elif git apply --reverse --check "$PATCH_DIR/milvus-loongarch.patch" 2>/dev/null; then
    echo "补丁已经应用，继续构建"
else
    echo "[FAIL] 补丁既不能正向应用，也不能判定为已应用：$PATCH_DIR/milvus-loongarch.patch" >&2
    echo "请检查源码提交是否为 8222eca，以及工作区是否存在未完成的手工修改。" >&2
    exit 1
fi

echo "[2/4] 检查依赖构建产物 (etcd/minio)"
"$BASE/tools/etcd/etcd" --version >/dev/null 2>&1 || {
    echo "缺少 etcd，先执行 scripts/build-deps.sh"
    exit 1
}

echo "[3/4] 构建 C++ 核心 (cmake, 由 make milvus 触发)"
echo "[4/4] 构建 Go 二进制并产出 bin/milvus"
make -j"${MILVUS_BUILD_JOBS:-1}" milvus

echo
echo "=== 构建完成 ==="
ls -lh bin/milvus
file bin/milvus
