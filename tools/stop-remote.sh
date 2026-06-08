#!/usr/bin/env bash
set -euo pipefail

ROOT="$HOME/ruanjianbei"

stop_pidfile() {
  local pidfile="$1"
  if [ -f "$pidfile" ]; then
    local pid
    pid="$(cat "$pidfile" 2>/dev/null || true)"
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
      kill "$pid" || true
      for _ in 1 2 3 4 5; do
        kill -0 "$pid" 2>/dev/null || break
        sleep 1
      done
      kill -9 "$pid" 2>/dev/null || true
    fi
    rm -f "$pidfile"
  fi
}

stop_pidfile "$ROOT/backend/aifix-remote.pid"
stop_pidfile "$ROOT/frontend/frontend-remote.pid"
pkill -f 'target/Aifix-0.0.1-SNAPSHOT.jar' 2>/dev/null || true
pkill -f 'node .*/vite --host 0.0.0.0' 2>/dev/null || true
sleep 1
echo "stopped remote app processes"
