#!/usr/bin/env bash
# ?? Milvus v2.6.14 LoongArch64 ??????? V11 / loongarch64?
# ???
#   bash build-milvus-loong64.sh [milvus-src-dir] [patch-dir]
# ?????? docs/build-guide.md??
#   Go 1.25.8 linux/loong64?gcc 12?cmake 3.27.9?conan 1.x venv?ccache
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

echo "[1/4] ??/?? milvus-loongarch.patch"
if git apply --check "$PATCH_DIR/milvus-loongarch.patch" 2>/dev/null; then
    git apply "$PATCH_DIR/milvus-loongarch.patch"
    echo "?????"
else
    echo "????????????????????????git checkout . && git apply?"
fi

echo "[2/4] ???????? (etcd/minio)"
"$BASE/tools/etcd/etcd" --version >/dev/null 2>&1 || {
    echo "?? etcd???? scripts/build-deps.sh"
    exit 1
}

echo "[3/4] ?? C++ ?? (cmake, ? make milvus ??)"
echo "[4/4] ?? Go ?????? bin/milvus"
make milvus

echo
echo "=== ???? ==="
ls -lh bin/milvus
file bin/milvus
