#!/usr/bin/env bash
# 在 LoongArch64 上编译 llama.cpp（llama-server）
# 用法: bash build-llama-cpp-loong64.sh [工作目录，默认 /home/vmuser/llama-cpp]
set -euo pipefail
BASE="${1:-/home/vmuser/llama-cpp}"
mkdir -p "$BASE"
cd "$BASE"

echo "[1/3] 下载 llama.cpp 源码（codeload，github 直连不通时可用）"
curl -fL --retry 5 --retry-all-errors --retry-delay 3 -o llama.cpp.tar.gz \
  "https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/heads/master"
rm -rf src && mkdir src
tar -xzf llama.cpp.tar.gz -C src --strip-components=1

echo "[2/3] cmake 配置（GGML_LOONGARCH=ON 启用 loong64 SIMD）"
cmake -B build -S src -DCMAKE_BUILD_TYPE=Release -DGGML_NATIVE=OFF -DGGML_LOONGARCH=ON

echo "[3/3] 编译 llama-server"
cmake --build build --target llama-server -j"$(nproc)"

ls -la build/bin/llama-server
echo "完成。下一步：bash scripts/download-models.sh && 参考 docs/local-llm-rerank-embed-2026-08-08.md 启动服务"