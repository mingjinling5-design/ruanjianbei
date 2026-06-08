#!/usr/bin/env bash
set -euo pipefail

BACKEND_BASE_URL="${BACKEND_BASE_URL:-${1:-http://localhost:8080}}"
BACKEND_BASE_URL="${BACKEND_BASE_URL%/}"
USERNAME="${AIFIX_SMOKE_USERNAME:-worker}"
PASSWORD="${AIFIX_SMOKE_PASSWORD:-123456}"

printf '{"username":"%s","password":"%s"}' "$USERNAME" "$PASSWORD" >/tmp/aifix-login.json

curl -sS --max-time 10 \
  -X POST "$BACKEND_BASE_URL/api/auth/login" \
  -H 'Content-Type: application/json' \
  --data-binary @/tmp/aifix-login.json
