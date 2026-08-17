#!/usr/bin/env bash
set -euo pipefail

ROOT="$HOME/ruanjianbei"
JAVA_BIN="/usr/lib/jvm/java-17-openjdk-17.0.18.8-8.p01.ky11.loongarch64/bin/java"

systemctl is-active --quiet mariadb || sudo systemctl start mariadb
systemctl is-active --quiet redis || sudo systemctl start redis

is_backend_running() {
  local pidfile="$ROOT/backend/aifix-remote.pid"
  [ -f "$pidfile" ] || return 1
  local pid
  pid="$(cat "$pidfile" 2>/dev/null || true)"
  [ -n "$pid" ] || return 1
  kill -0 "$pid" 2>/dev/null || return 1
  ps -p "$pid" -o args= 2>/dev/null | grep -q 'Aifix-0.0.1-SNAPSHOT.jar'
}

is_frontend_running() {
  local pidfile="$ROOT/frontend/frontend-remote.pid"
  [ -f "$pidfile" ] || return 1
  local pid
  pid="$(cat "$pidfile" 2>/dev/null || true)"
  [ -n "$pid" ] || return 1
  kill -0 "$pid" 2>/dev/null || return 1
  ps -p "$pid" -o args= 2>/dev/null | grep -q 'vite --host 0.0.0.0'
}

cd "$ROOT/backend"
set -a
ENV_FILE="${AIFIX_ENV_FILE:-./.env}"
if [ ! -f "$ENV_FILE" ]; then
  echo "Missing canonical backend environment file: $ENV_FILE" >&2
  echo "Set AIFIX_ENV_FILE only when an explicit temporary override is required." >&2
  exit 1
fi
. "$ENV_FILE"
set +a
if ! is_backend_running; then
  rm -f aifix-remote.pid
  nohup "$JAVA_BIN" -jar target/Aifix-0.0.1-SNAPSHOT.jar > aifix-remote.log 2>&1 &
  echo $! > aifix-remote.pid
fi

cd "$ROOT/frontend"
if ! is_frontend_running; then
  rm -f frontend-remote.pid
  nohup npm run dev > frontend-remote.log 2>&1 &
  echo $! > frontend-remote.pid
fi

echo "backend pid: $(cat "$ROOT/backend/aifix-remote.pid")"
echo "frontend pid: $(cat "$ROOT/frontend/frontend-remote.pid")"
