#!/usr/bin/env bash
# ??????????bge-reranker-v2-m3 + bge-m3?????/????
# ??: bash download-models.sh [??????? ./models]
set -uo pipefail
OUT="${1:-$(cd "$(dirname "$0")/.." && pwd)/models}"
mkdir -p "$OUT"
cd "$OUT"

dl() {
  local url=$1 out=$2
  echo "== $out =="
  if curl -fL --retry 5 --retry-all-errors --retry-delay 3 -o "$out" "$url" 2>/dev/null; then
    echo "OK $out"
  else
    echo "HF ??????? hf-mirror"
    curl -fL --retry 5 --retry-all-errors --retry-delay 3 -o "$out" "https://hf-mirror.com${url#https://huggingface.co}" && echo "OK(mirror) $out" || echo "FAIL $out"
  fi
}

dl "https://huggingface.co/sinjab/bge-reranker-v2-m3-Q8_0-GGUF/resolve/main/bge-reranker-v2-m3-Q8_0.gguf" "bge-reranker-v2-m3-Q8_0.gguf"
dl "https://huggingface.co/smarttasks/bge-m3-GGUF/resolve/main/bge-m3-Q4_K_M.gguf" "bge-m3-Q4_K_M.gguf"

ls -la "$OUT"
echo "?????????? docs/local-llm-rerank-embed-2026-08-08.md"
