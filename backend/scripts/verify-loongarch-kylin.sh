#!/usr/bin/env bash
#
# LoongArch + 银河麒麟现场验收脚本。
# 该脚本不读取 .env 文件，也不会输出任何密钥值。
#
# 默认要求：
#   1. CPU 架构为 loongarch64
#   2. 操作系统可识别为银河麒麟/Kylin
#   3. Java 主版本 >= 17
#   4. 后端健康检查通过
#
# 可选检查：MySQL、Redis、前端和云端 AI/向量服务。
# 在开发机做语法/流程演练时可设置 ALLOW_NON_LOONGARCH=1，
# 但该模式不能作为比赛部署验收证据。

set -u

PASS=0
WARN=0
FAIL=0
STRICT="${AIFIX_VERIFY_STRICT:-0}"

pass() { PASS=$((PASS + 1)); printf '[PASS] %s\n' "$*"; }
warn() { WARN=$((WARN + 1)); printf '[WARN] %s\n' "$*"; }
fail() { FAIL=$((FAIL + 1)); printf '[FAIL] %s\n' "$*" >&2; }

command_exists() { command -v "$1" >/dev/null 2>&1; }

check_architecture() {
    local arch
    arch="$(uname -m 2>/dev/null || true)"
    if [ "$arch" = "loongarch64" ] || [ "$arch" = "loong64" ]; then
        pass "CPU 架构: $arch"
    elif [ "${ALLOW_NON_LOONGARCH:-0}" = "1" ]; then
        warn "当前 CPU 架构为 $arch；ALLOW_NON_LOONGARCH=1 仅用于开发机演练"
    else
        fail "CPU 架构必须为 loongarch64/loong64，当前为: ${arch:-unknown}"
    fi
}

check_kylin() {
    local release=""
    [ -f /etc/kylin-release ] && release="$(cat /etc/kylin-release 2>/dev/null || true)"
    if [ -z "$release" ] && [ -f /etc/os-release ]; then
        release="$(cat /etc/os-release 2>/dev/null || true)"
    fi
    if printf '%s' "$release" | grep -Eiq 'kylin|银河麒麟|neokylin'; then
        pass "操作系统识别为银河麒麟/Kylin"
    else
        fail "未识别到银河麒麟/Kylin 操作系统。请提供 /etc/kylin-release 或 /etc/os-release 证据"
    fi
}

check_java() {
    if ! command_exists java; then
        fail "未找到 java 命令"
        return
    fi
    local raw major
    raw="$(java -version 2>&1 | head -n 1)"
    major="$(printf '%s' "$raw" | sed -nE 's/.*"([0-9]+)(\..*)?".*/\1/p')"
    if [ -n "$major" ] && [ "$major" -ge 17 ] 2>/dev/null; then
        pass "Java 版本: $raw"
    else
        fail "Java 主版本必须 >= 17，当前为: ${raw:-unknown}"
    fi
}

check_http() {
    local name="$1" url="$2" required="$3"
    if ! command_exists curl; then
        if [ "$required" = "1" ]; then fail "缺少 curl，无法检查 $name"; else warn "缺少 curl，跳过 $name"; fi
        return
    fi
    if curl --fail --silent --show-error --max-time "${AIFIX_VERIFY_TIMEOUT_SECONDS:-10}" "$url" >/dev/null 2>&1; then
        pass "$name: $url"
    elif [ "$required" = "1" ] || [ "$STRICT" = "1" ]; then
        fail "$name 检查失败: $url"
    else
        warn "$name 检查失败（可选）: $url"
    fi
}

check_command_service() {
    local name="$1" command_line="$2"
    if ! command_exists "${3:-$name}"; then
        if [ "$STRICT" = "1" ]; then fail "$name 未安装"; else warn "$name 未安装（可选）"; fi
        return
    fi
    if sh -c "$command_line" >/dev/null 2>&1; then pass "$name 服务可用"; else
        if [ "$STRICT" = "1" ]; then fail "$name 服务不可用"; else warn "$name 服务不可用（可选）"; fi
    fi
}

printf '===== AIFIX LoongArch + 银河麒麟验收 =====\n'
printf '时间: %s\n' "$(date '+%Y-%m-%d %H:%M:%S %z')"
check_architecture
check_kylin
check_java

BACKEND_URL="${AIFIX_BACKEND_URL:-http://127.0.0.1:${SERVER_PORT:-8080}}"
FRONTEND_URL="${AIFIX_FRONTEND_URL:-http://127.0.0.1:${FRONTEND_PORT:-80}}"
check_http "后端存活检查" "$BACKEND_URL/api/health/live" 1
check_http "后端依赖健康检查" "$BACKEND_URL/api/health" 0
check_http "前端页面检查" "$FRONTEND_URL" 0
if [ "${AIFIX_LOCAL_INFERENCE_ENABLED:-false}" = "true" ]; then
    check_http "LoongArch 本地轻量推理服务" "${AIFIX_LOCAL_INFERENCE_ENDPOINT:-http://127.0.0.1:8091}/health" 0
fi

check_command_service "MySQL" "mysqladmin ping -h '${MYSQL_HOST:-127.0.0.1}' -P '${MYSQL_PORT:-3306}' -u '${MYSQL_USERNAME:-root}' --silent" mysql
check_command_service "Redis" "redis-cli -h '${REDIS_HOST:-127.0.0.1}' -p '${REDIS_PORT:-6379}' ping | grep -q PONG" redis-cli

printf '\n===== 汇总 =====\n'
printf '通过: %s  警告: %s  失败: %s\n' "$PASS" "$WARN" "$FAIL"
if [ "$FAIL" -gt 0 ]; then
    printf '结果: FAIL（不能作为比赛部署验收证据）\n' >&2
    exit 1
fi
printf '结果: PASS（请将本机架构、系统版本和完整日志一并归档）\n'
