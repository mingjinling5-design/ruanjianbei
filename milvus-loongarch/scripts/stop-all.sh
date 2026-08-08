#!/usr/bin/env bash
# 停止 milvus / etcd / minio（按依赖顺序）
set -euo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"

echo "[1/3] 停止 Milvus ..."
if command -v tmux >/dev/null 2>&1; then
    tmux kill-session -t milvus-connectivity 2>/dev/null || true
fi
pkill -f 'milvus run standalone' 2>/dev/null || true
sleep 2

echo "[2/3] 停止 etcd ..."
if [ -f "$BASE/connectivity-independent/etcd.pid" ]; then
    kill "$(cat "$BASE/connectivity-independent/etcd.pid")" 2>/dev/null || true
fi
pkill -f 'tools/etcd/etcd' 2>/dev/null || true
sleep 1

echo "[3/3] 停止 minio ..."
if [ -f "$BASE/connectivity-independent/minio.pid" ]; then
    kill "$(cat "$BASE/connectivity-independent/minio.pid")" 2>/dev/null || true
fi
pkill -f 'tools/minio/minio' 2>/dev/null || true
sleep 1

echo "=== 剩余进程 ==="
ps aux | grep -E 'milvus run|tools/etcd/etcd|tools/minio/minio' | grep -v grep || echo "(无)"