#!/usr/bin/env bash
# ?? MinIO (loong64)
set -euo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
DATA_DIR="${MINIO_DATA_DIR:-$BASE/connectivity-independent/minio-data}"
LOG_FILE="${MINIO_LOG_FILE:-$BASE/connectivity-independent/logs/minio.log}"
PID_FILE="${MINIO_PID_FILE:-$BASE/connectivity-independent/minio.pid}"

mkdir -p "$DATA_DIR" "$(dirname "$LOG_FILE")"

if [ -f "$PID_FILE" ] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
    echo "minio ???? (pid $(cat "$PID_FILE"))"
    exit 0
fi

echo "?? minio ..."
nohup "$BASE/tools/minio/minio" server "$DATA_DIR" \
    --address 127.0.0.1:9000 --console-address 127.0.0.1:9001 \
    >> "$LOG_FILE" 2>&1 &

echo $! > "$PID_FILE"
sleep 2
curl -s -o /dev/null -w "minio/ready %{http_code}\n" http://127.0.0.1:9000/minio/health/ready || true
echo "minio pid: $(cat "$PID_FILE")"
