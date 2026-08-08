#!/usr/bin/env bash
# ?? etcd 3.5.17 (loong64)????? ETCD_UNSUPPORTED_ARCH=loong64
set -euo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
DATA_DIR="${ETCD_DATA_DIR:-$BASE/connectivity-independent/etcd-data}"
LOG_FILE="${ETCD_LOG_FILE:-$BASE/connectivity-independent/logs/etcd.log}"
PID_FILE="${ETCD_PID_FILE:-$BASE/connectivity-independent/etcd.pid}"

mkdir -p "$(dirname "$DATA_DIR")" "$(dirname "$LOG_FILE")"

if [ -f "$PID_FILE" ] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
    echo "etcd ???? (pid $(cat "$PID_FILE"))"
    exit 0
fi

# ?????? existing?????? new
if [ -d "$DATA_DIR/member" ]; then
    INITIAL_STATE=existing
else
    INITIAL_STATE=new
fi

echo "?? etcd (state=$INITIAL_STATE) ..."
ETCD_UNSUPPORTED_ARCH=loong64 nohup "$BASE/tools/etcd/etcd" \
    --name default \
    --data-dir "$DATA_DIR" \
    --listen-client-urls http://127.0.0.1:2379 \
    --advertise-client-urls http://127.0.0.1:2379 \
    --listen-peer-urls http://127.0.0.1:2380 \
    --initial-advertise-peer-urls http://127.0.0.1:2380 \
    --initial-cluster default=http://127.0.0.1:2380 \
    --initial-cluster-state "$INITIAL_STATE" \
    >> "$LOG_FILE" 2>&1 &

echo $! > "$PID_FILE"
sleep 2
"$BASE/tools/etcd/etcdctl" --endpoints=http://127.0.0.1:2379 endpoint health 2>&1 || true
echo "etcd pid: $(cat "$PID_FILE")"
