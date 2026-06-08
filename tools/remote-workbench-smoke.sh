#!/usr/bin/env bash
set -euo pipefail

BACKEND_BASE_URL="${BACKEND_BASE_URL:-${1:-http://localhost:8080}}"
BACKEND_BASE_URL="${BACKEND_BASE_URL%/}"
USERNAME="${AIFIX_SMOKE_USERNAME:-worker}"
PASSWORD="${AIFIX_SMOKE_PASSWORD:-123456}"

printf '{"username":"%s","password":"%s"}' "$USERNAME" "$PASSWORD" >/tmp/aifix-login.json

login_response="$(curl -sS --max-time 10 \
  -X POST "$BACKEND_BASE_URL/api/auth/login" \
  -H 'Content-Type: application/json' \
  --data-binary @/tmp/aifix-login.json)"

token="$(printf '%s' "$login_response" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')"
if [ -z "$token" ]; then
  printf 'login_failed %s\n' "$login_response"
  exit 1
fi

printf 'target=%s\n' "$BACKEND_BASE_URL"
printf 'login_ok username=%s\n' "$USERNAME"
for path in /api/dashboard /api/work-orders/my /api/knowledge /api/devices /api/health; do
  status="$(curl -sS --max-time 15 -o /tmp/aifix-smoke-response.json -w '%{http_code}' \
    -H "Authorization: Bearer $token" \
    "$BACKEND_BASE_URL$path")"
  bytes="$(wc -c </tmp/aifix-smoke-response.json | tr -d ' ')"
  printf '%s status=%s bytes=%s\n' "$path" "$status" "$bytes"
  head -c 180 /tmp/aifix-smoke-response.json
  printf '\n'
done
