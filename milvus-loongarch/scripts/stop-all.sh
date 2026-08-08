#!/usr/bin/env bash
# ?? milvus / etcd / minio???????
set -euo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"

echo "[1/3] ?? Milvus ..."
if command -v tmux >/dev/null 2>&1; then
    tmux kill-session -t milvus-connectivity 2>/dev/null || true
fi
pkill -f 'milvus run standalone' 2>/dev/null || true
sleep 2

echo "[2/3] ?? etcd ..."
if [ -f "$BASE/connectivity-independent/etcd.pid" ]; then
    kill "$(cat "$BASE/connectivity-independent/etcd.pid")" 2>/dev/null || true
fi
pkill -f 'tools/etcd/etcd' 2>/dev/null || true
sleep 1

echo "[3/3] ?? minio ..."
if [ -f "$BASE/connectivity-independent/minio.pid" ]; then
    kill "$(cat "$BASE/connectivity-independent/minio.pid")" 2>/dev/null || true
fi
pkill -f 'tools/minio/minio' 2>/dev/null || true
sleep 1

echo "=== ???? ==="
ps aux | grep -E 'milvus run|tools/etcd/etcd|tools/minio/minio' | grep -v grep || echo "(?)"
