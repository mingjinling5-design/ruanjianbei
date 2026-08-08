#!/usr/bin/env bash
# ?? Milvus standalone (loong64)
# ?? tmux???????????? tmux ??? nohup
set -euo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
CONF_DIR="${MILVUS_CONF_DIR:-$BASE/connectivity-independent/config}"
LOG_FILE="${MILVUS_LOG_FILE:-$BASE/connectivity-independent/logs/milvus-sync-log.log}"
PID_FILE="${MILVUS_PID_FILE:-$BASE/connectivity-independent/milvus.pid}"

mkdir -p "$(dirname "$LOG_FILE")"

# ??????
if ss -ltn | grep -q ':19530'; then
    echo "19530 ?????Milvus ??????"
    exit 0
fi

export MILVUSCONF="$CONF_DIR"

if command -v tmux >/dev/null 2>&1; then
    tmux kill-session -t milvus-connectivity 2>/dev/null || true
    tmux new-session -d -s milvus-connectivity \
        "cd $BASE && export MILVUSCONF=$CONF_DIR && exec $BASE/src/bin/milvus run standalone >> $LOG_FILE 2>&1"
    echo "Milvus ?? tmux ?? milvus-connectivity ???"
else
    nohup "$BASE/src/bin/milvus" run standalone >> "$LOG_FILE" 2>&1 &
    echo $! > "$PID_FILE"
    echo "Milvus ????? (pid $(cat "$PID_FILE"))"
fi
