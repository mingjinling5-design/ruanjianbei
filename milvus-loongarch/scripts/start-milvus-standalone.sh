#!/usr/bin/env bash
# 启动 Milvus standalone (loong64)
# 优先 tmux（便于现场查看日志），无 tmux 时回退 nohup
set -euo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
CONF_DIR="${MILVUS_CONF_DIR:-$BASE/connectivity-independent/config}"
LOG_FILE="${MILVUS_LOG_FILE:-$BASE/connectivity-independent/logs/milvus-sync-log.log}"
PID_FILE="${MILVUS_PID_FILE:-$BASE/connectivity-independent/milvus.pid}"

mkdir -p "$(dirname "$LOG_FILE")"

# 端口占用检查
if ss -ltn | grep -q ':19530'; then
    echo "19530 已被监听，Milvus 可能已在运行"
    exit 0
fi

export MILVUSCONF="$CONF_DIR"

if command -v tmux >/dev/null 2>&1; then
    tmux kill-session -t milvus-connectivity 2>/dev/null || true
    tmux new-session -d -s milvus-connectivity \
        "cd $BASE && export MILVUSCONF=$CONF_DIR && exec $BASE/src/bin/milvus run standalone >> $LOG_FILE 2>&1"
    echo "Milvus 已在 tmux 会话 milvus-connectivity 中启动"
else
    nohup "$BASE/src/bin/milvus" run standalone >> "$LOG_FILE" 2>&1 &
    echo $! > "$PID_FILE"
    echo "Milvus 已后台启动 (pid $(cat "$PID_FILE"))"
fi