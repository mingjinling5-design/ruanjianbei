#!/usr/bin/env bash
# 龙芯一键停止：aifix/llama/OCR(systemd) + milvus/etcd/minio(后台进程)
# 用法: bash stop-all-loongarch.sh [-k]   (-k 保留模型服务与 OCR，只停应用与向量库)
set -euo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
PID_DIR="$BASE/connectivity-independent"
KEEP_MODELS=false
[ "${1:-}" = "-k" ] && KEEP_MODELS=true

RED='\033[0;31m'; NC='\033[0m'
info()  { echo -e "\033[0;32m[INFO]\033[0m  $*"; }
error() { echo -e "${RED}[ERROR]${NC} $*" >&2; }

stop_systemd() {
    if [ "$(id -u)" = "0" ]; then
        systemctl stop "$@" 2>/dev/null || true
    else
        sudo systemctl stop "$@" 2>/dev/null || true
    fi
}

echo "== [1/3] 应用与模型服务 (systemd) =="
stop_systemd aifix
if [ "$KEEP_MODELS" = "false" ]; then
    stop_systemd llama-embed llama-rerank local-ocr
else
    info "-k 已指定，保留 llama-embed / llama-rerank / local-ocr"
fi

echo "== [2/3] milvus =="
if command -v tmux >/dev/null 2>&1; then
    tmux kill-session -t milvus-connectivity 2>/dev/null || true
fi
pkill -f 'milvus run standalone' 2>/dev/null || true
sleep 2

echo "== [3/3] etcd / minio =="
for name in etcd minio; do
    PID_FILE="$PID_DIR/$name.pid"
    if [ -f "$PID_FILE" ]; then
        kill "$(cat "$PID_FILE")" 2>/dev/null || true
        rm -f "$PID_FILE"
    fi
done
pkill -f 'tools/etcd/etcd' 2>/dev/null || true
pkill -f 'tools/minio/minio' 2>/dev/null || true
sleep 1

echo ""
info "剩余相关进程:"
ps aux | grep -E 'milvus run|tools/etcd/etcd|tools/minio/minio' | grep -v grep || echo "(无)"
