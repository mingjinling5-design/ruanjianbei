#!/usr/bin/env bash
# 龙芯一键启动：llama 模型服务/OCR/aifix(systemd) + etcd/minio/milvus(后台) + 端口验证
# 用法: bash start-all-loongarch.sh    （非 root 时 systemd 操作会提示输入 sudo 密码）
set -euo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
CONF_DIR="${MILVUS_CONF_DIR:-$BASE/connectivity-independent/config}"
LOG_DIR="${MILVUS_LOG_DIR:-$BASE/connectivity-independent/logs}"
PID_DIR="$BASE/connectivity-independent"
mkdir -p "$LOG_DIR" "$PID_DIR"

GREEN='\033[0;32m'; RED='\033[0;31m'; YELLOW='\033[1;33m'; NC='\033[0m'
info()  { echo -e "${GREEN}[INFO]${NC}  $*"; }
warn()  { echo -e "${YELLOW}[WARN]${NC}  $*"; }
error() { echo -e "${RED}[ERROR]${NC} $*" >&2; }

start_systemd() {
    if [ "$(id -u)" = "0" ]; then
        systemctl start "$@"
    else
        sudo systemctl start "$@"
    fi
}

stop_systemd() {
    if [ "$(id -u)" = "0" ]; then
        systemctl stop "$@"
    else
        sudo systemctl stop "$@"
    fi
}

# ---------------------------------------------------------------------------
# 1. 模型服务 + OCR + 应用（systemd，幂等）
# ---------------------------------------------------------------------------
echo ""
echo "== [1/4] 模型服务 / OCR / 应用 (systemd) =="
for svc in llama-embed llama-rerank local-ocr aifix; do
    if systemctl is-active --quiet "$svc" 2>/dev/null; then
        info "$svc 已在运行"
    else
        info "启动 $svc ..."
        start_systemd "$svc"
    fi
done

# ---------------------------------------------------------------------------
# 2. etcd（幂等：PID 文件存活检查）
# ---------------------------------------------------------------------------
echo ""
echo "== [2/4] etcd =="
ETCD_PID_FILE="$PID_DIR/etcd.pid"
if [ -f "$ETCD_PID_FILE" ] && kill -0 "$(cat "$ETCD_PID_FILE")" 2>/dev/null; then
    info "etcd 已在运行 (pid $(cat "$ETCD_PID_FILE"))"
else
    DATA_DIR="${ETCD_DATA_DIR:-$BASE/connectivity-independent/etcd-data}"
    if [ -d "$DATA_DIR/member" ]; then INITIAL_STATE=existing; else INITIAL_STATE=new; fi
    info "启动 etcd (state=$INITIAL_STATE) ..."
    ETCD_UNSUPPORTED_ARCH=loong64 nohup "$BASE/tools/etcd/etcd" \
        --name default \
        --data-dir "$DATA_DIR" \
        --listen-client-urls http://127.0.0.1:2379 \
        --advertise-client-urls http://127.0.0.1:2379 \
        --listen-peer-urls http://127.0.0.1:2380 \
        --initial-advertise-peer-urls http://127.0.0.1:2380 \
        --initial-cluster default=http://127.0.0.1:2380 \
        --initial-cluster-state "$INITIAL_STATE" \
        >> "$LOG_DIR/etcd.log" 2>&1 &
    echo $! > "$ETCD_PID_FILE"
    info "etcd pid: $(cat "$ETCD_PID_FILE")"
fi

# ---------------------------------------------------------------------------
# 3. minio（幂等：PID 文件存活检查）
# ---------------------------------------------------------------------------
echo ""
echo "== [3/4] minio =="
MINIO_PID_FILE="$PID_DIR/minio.pid"
if [ -f "$MINIO_PID_FILE" ] && kill -0 "$(cat "$MINIO_PID_FILE")" 2>/dev/null; then
    info "minio 已在运行 (pid $(cat "$MINIO_PID_FILE"))"
else
    info "启动 minio ..."
    nohup "$BASE/tools/minio/minio" server "$BASE/connectivity-independent/minio-data" \
        --address 127.0.0.1:9000 --console-address 127.0.0.1:9001 \
        >> "$LOG_DIR/minio.log" 2>&1 &
    echo $! > "$MINIO_PID_FILE"
    info "minio pid: $(cat "$MINIO_PID_FILE")"
fi

# ---------------------------------------------------------------------------
# 4. milvus standalone（幂等：19530 端口检查，tmux 会话）
# ---------------------------------------------------------------------------
echo ""
echo "== [4/4] milvus standalone =="
if ss -ltn 2>/dev/null | grep -q ':19530'; then
    info "milvus 已在运行 (19530 已监听)"
else
    info "启动 milvus (tmux 会话 milvus-connectivity) ..."
    if command -v tmux >/dev/null 2>&1; then
        tmux kill-session -t milvus-connectivity 2>/dev/null || true
        tmux new-session -d -s milvus-connectivity \
            "cd $BASE && export MILVUSCONF=$CONF_DIR && exec $BASE/src/bin/milvus run standalone >> $LOG_DIR/milvus-sync-log.log 2>&1"
    else
        warn "未找到 tmux，改用 nohup 后台启动"
        nohup env MILVUSCONF="$CONF_DIR" "$BASE/src/bin/milvus" run standalone \
            >> "$LOG_DIR/milvus-sync-log.log" 2>&1 &
        echo $! > "$PID_DIR/milvus.pid"
    fi
fi

# ---------------------------------------------------------------------------
# 端口等待（最多 180 秒）
# ---------------------------------------------------------------------------
echo ""
echo "等待服务端口就绪 ..."
declare -A PORTS=(
    [etcd]=2379 [minio]=9000 [milvus]=19530
    [llama-embed]=18081 [llama-rerank]=18080 [ocr]=18082 [aifix]=8080
)
for name in etcd minio milvus llama-embed llama-rerank ocr aifix; do
    port="${PORTS[$name]}"
    deadline=$((SECONDS + 180))
    while [ $SECONDS -lt $deadline ]; do
        if ss -ltn 2>/dev/null | grep -q ":$port "; then break; fi
        sleep 3
    done
    if ss -ltn 2>/dev/null | grep -q ":$port "; then
        info "$name 就绪 (127.0.0.1:$port)"
    else
        error "$name 未就绪 (127.0.0.1:$port)，请查看 $LOG_DIR 下日志"
    fi
done

echo ""
info "龙芯服务已启动。"
info "  Milvus : 19530 (console 9091)"
info "  bge-m3 : 18081 / rerank: 18080 / OCR: 18082"
info "  Aifix  : http://127.0.0.1:8080"
