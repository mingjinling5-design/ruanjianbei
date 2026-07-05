#!/usr/bin/env bash
#
# Aifix 生产启动脚本
# 目标环境: LoongArch + 银河麒麟 V11/V10 + Java 17
# 只从环境变量读取配置，不读取任何 .env 文件。
#

set -euo pipefail

# ---------------------------------------------------------------------------
# 路径常量
# ---------------------------------------------------------------------------
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
BACKEND_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
JAR_FILE="${AIFIX_JAR_PATH:-$BACKEND_ROOT/target/Aifix-0.0.1-SNAPSHOT.jar}"
LOG_DIR="${AIFIX_LOG_DIR:-$BACKEND_ROOT/logs}"
PID_FILE="${AIFIX_PID_FILE:-$BACKEND_ROOT/aifix.pid}"
APP_NAME="Aifix"

# ---------------------------------------------------------------------------
# 颜色（仅终端使用）
# ---------------------------------------------------------------------------
if [ -t 1 ]; then
    RED='\033[0;31m'
    GREEN='\033[0;32m'
    YELLOW='\033[1;33m'
    NC='\033[0m'
else
    RED='' GREEN='' YELLOW='' NC=''
fi

info()  { echo -e "${GREEN}[INFO]${NC}  $*"; }
warn()  { echo -e "${YELLOW}[WARN]${NC}  $*"; }
error() { echo -e "${RED}[ERROR]${NC} $*" >&2; }

# ---------------------------------------------------------------------------
# 校验: Java 17
# ---------------------------------------------------------------------------
check_java() {
    if ! command -v java &>/dev/null; then
        error "未找到 java 命令，请先安装 Java 17。"
        exit 1
    fi

    local java_version
    java_version="$(java -version 2>&1 | head -n 1)"
    # 提取主版本号 (支持 "17.0.x" 和 "17" 两种格式)
    local major
    major="$(echo "$java_version" | sed -E 's/.*"([0-9]+)(\..*)?".*/\1/')"

    if [ "$major" -lt 17 ]; then
        error "需要 Java 17，当前版本: $java_version"
        exit 1
    fi
    info "Java 版本校验通过: $java_version"
}

# ---------------------------------------------------------------------------
# 校验: jar 文件
# ---------------------------------------------------------------------------
check_jar() {
    if [ ! -f "$JAR_FILE" ]; then
        error "jar 文件不存在: $JAR_FILE"
        error "请先执行 mvn clean package -DskipTests，或设置 AIFIX_JAR_PATH 环境变量。"
        exit 1
    fi
    info "jar 文件: $JAR_FILE"
}

is_default_jwt_secret() {
    local normalized
    normalized="$(printf '%s' "$1" | sed 's/^[[:space:]]*//;s/[[:space:]]*$//' | tr '[:upper:]' '[:lower:]')"

    case "$normalized" in
        please-change-this-secret-before-production|please-change-this-jwt-secret|change-this-secret|test-secret|test-secret-for-context-load-only)
            return 0
            ;;
        *)
            return 1
            ;;
    esac
}

is_default_database_password() {
    local normalized
    normalized="$(printf '%s' "$1" | sed 's/^[[:space:]]*//;s/[[:space:]]*$//' | tr '[:upper:]' '[:lower:]')"

    case "$normalized" in
        123456|root|aifix123|password|admin|mysql)
            return 0
            ;;
        *)
            return 1
            ;;
    esac
}

# ---------------------------------------------------------------------------
# 校验: 必要环境变量（只检查是否设置，不输出值）
# ---------------------------------------------------------------------------
check_required_env() {
    local missing=()

    # 数据库
    [ -z "${MYSQL_URL:-}" ]       && missing+=("MYSQL_URL")
    [ -z "${MYSQL_USERNAME:-}" ]  && missing+=("MYSQL_USERNAME")
    [ -z "${MYSQL_PASSWORD:-}" ]  && missing+=("MYSQL_PASSWORD")

    # JWT
    [ -z "${AIFIX_JWT_SECRET:-}" ] && missing+=("AIFIX_JWT_SECRET")

    # DashScope
    [ -z "${DASHSCOPE_API_KEY:-}" ] && missing+=("DASHSCOPE_API_KEY")

    # Milvus 向量数据库
    [ -z "${MILVUS_URI:-}" ]   && missing+=("MILVUS_URI")
    [ -z "${MILVUS_TOKEN:-}" ] && missing+=("MILVUS_TOKEN")

    if [ ${#missing[@]} -gt 0 ]; then
        error "以下必要环境变量未设置:"
        for var in "${missing[@]}"; do
            error "  - $var"
        done
        exit 1
    fi

    # 校验 JWT secret 不能是默认开发值
    if is_default_jwt_secret "$AIFIX_JWT_SECRET"; then
        error "AIFIX_JWT_SECRET 仍为默认开发值，请更换为强密钥。"
        exit 1
    fi

    # 校验数据库密码不能是默认开发值
    if is_default_database_password "$MYSQL_PASSWORD"; then
        error "MYSQL_PASSWORD 仍为默认开发值，请更换为强密码。"
        exit 1
    fi

    info "必要环境变量校验通过 (共 7 项)"
}

# ---------------------------------------------------------------------------
# 停止已有进程
# ---------------------------------------------------------------------------
stop_existing() {
    if [ ! -f "$PID_FILE" ]; then
        return 0
    fi

    local old_pid
    old_pid="$(cat "$PID_FILE" 2>/dev/null || true)"

    if [ -z "$old_pid" ]; then
        rm -f "$PID_FILE"
        return 0
    fi

    if kill -0 "$old_pid" 2>/dev/null; then
        warn "发现已运行的 $APP_NAME 进程 (PID=$old_pid)，正在停止..."
        kill "$old_pid" 2>/dev/null || true

        # 等待进程退出，最多 30 秒
        local waited=0
        while kill -0 "$old_pid" 2>/dev/null && [ $waited -lt 30 ]; do
            sleep 1
            waited=$((waited + 1))
        done

        if kill -0 "$old_pid" 2>/dev/null; then
            warn "进程未在 30 秒内退出，发送 SIGKILL..."
            kill -9 "$old_pid" 2>/dev/null || true
            sleep 1
        fi

        info "旧进程已停止"
    else
        info "PID 文件存在但进程已退出，清理 PID 文件"
    fi

    rm -f "$PID_FILE"
}

# ---------------------------------------------------------------------------
# 启动
# ---------------------------------------------------------------------------
start_app() {
    mkdir -p "$LOG_DIR"

    local log_file="$LOG_DIR/aifix.log"
    local gc_log="$LOG_DIR/gc.log"

    info "日志目录: $LOG_DIR"
    info "PID 文件: $PID_FILE"
    info "启动 $APP_NAME ..."

    # JVM 参数
    local jvm_args=(
        "-server"
        "-Xms512m"
        "-Xmx1024m"
        "-XX:+UseG1GC"
        "-XX:MaxGCPauseMillis=200"
        "-XX:+HeapDumpOnOutOfMemoryError"
        "-XX:HeapDumpPath=$LOG_DIR/heapdump.hprof"
        "-Xlog:gc*:file=$gc_log:time,uptime,level,tags:filecount=5,filesize=10M"
        "-Dfile.encoding=UTF-8"
        "-Duser.timezone=Asia/Shanghai"
    )

    # Spring Boot 参数
    local spring_args=(
        "--server.port=${SERVER_PORT:-8080}"
        "--spring.profiles.active=${SPRING_PROFILES_ACTIVE:-prod}"
    )

    nohup java "${jvm_args[@]}" -jar "$JAR_FILE" "${spring_args[@]}" \
        >> "$log_file" 2>&1 &

    local pid=$!
    echo "$pid" > "$PID_FILE"

    # 等几秒确认进程存活
    sleep 3
    if kill -0 "$pid" 2>/dev/null; then
        info "$APP_NAME 启动成功 (PID=$pid)"
        info "日志: tail -f $log_file"
        info "端口: ${SERVER_PORT:-8080}"
    else
        error "$APP_NAME 启动失败，请查看日志: $log_file"
        rm -f "$PID_FILE"
        exit 1
    fi
}

# ---------------------------------------------------------------------------
# 主流程
# ---------------------------------------------------------------------------
main() {
    info "===== $APP_NAME 生产启动 ====="
    check_java
    check_jar
    check_required_env
    stop_existing
    start_app
}

# 支持 stop / status 子命令
case "${1:-start}" in
    start)
        main
        ;;
    stop)
        stop_existing
        info "$APP_NAME 已停止"
        ;;
    status)
        if [ -f "$PID_FILE" ] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
            info "$APP_NAME 正在运行 (PID=$(cat "$PID_FILE"))"
        else
            warn "$APP_NAME 未在运行"
            exit 1
        fi
        ;;
    *)
        echo "用法: $0 {start|stop|status}"
        exit 1
        ;;
esac
