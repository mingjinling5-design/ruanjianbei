#!/usr/bin/env bash
# ? LoongArch64 ??? llama.cpp?llama-server?
# ??: bash build-llama-cpp-loong64.sh [??????? /home/vmuser/llama-cpp]
set -euo pipefail
BASE="${1:-/home/vmuser/llama-cpp}"
mkdir -p "$BASE"
cd "$BASE"

echo "[1/3] ?? llama.cpp ???codeload?github ????????"
curl -fL --retry 5 --retry-all-errors --retry-delay 3 -o llama.cpp.tar.gz   "https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/heads/master"
rm -rf src && mkdir src
tar -xzf llama.cpp.tar.gz -C src --strip-components=1

echo "[2/3] cmake ???GGML_LOONGARCH=ON ?? loong64 SIMD?"
cmake -B build -S src -DCMAKE_BUILD_TYPE=Release -DGGML_NATIVE=OFF -DGGML_LOONGARCH=ON

echo "[3/3] ?? llama-server"
cmake --build build --target llama-server -j"$(nproc)"

ls -la build/bin/llama-server
echo "???????bash scripts/download-models.sh && ?? docs/local-llm-rerank-embed-2026-08-08.md ????"
