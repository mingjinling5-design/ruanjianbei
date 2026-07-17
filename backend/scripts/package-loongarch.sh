#!/usr/bin/env bash
# 构建不依赖 Docker 的 LoongArch/银河麒麟部署包。

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
BACKEND_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
PROJECT_ROOT="$(cd "$BACKEND_ROOT/.." && pwd)"
OUTPUT_DIR="${AIFIX_PACKAGE_DIR:-$BACKEND_ROOT/target/aifix-loongarch-package}"
PACKAGE_NAME="${AIFIX_PACKAGE_NAME:-aifix-loongarch-$(date +%Y%m%d%H%M%S)}"
PACKAGE_DIR="$OUTPUT_DIR/$PACKAGE_NAME"

mkdir -p "$PACKAGE_DIR/backend" "$PACKAGE_DIR/frontend" "$PACKAGE_DIR/scripts" "$PACKAGE_DIR/docs"

if [ "${AIFIX_SKIP_BACKEND_BUILD:-0}" != "1" ]; then
    cd "$BACKEND_ROOT"
    if [ -x ./mvnw ]; then
        ./mvnw -DskipTests package
    elif command -v mvn >/dev/null 2>&1; then
        mvn -DskipTests package
    else
        echo '[ERROR] 未找到 Maven，请先构建后设置 AIFIX_SKIP_BACKEND_BUILD=1' >&2
        exit 1
    fi
fi

JAR_FILE="${AIFIX_JAR_PATH:-$BACKEND_ROOT/target/Aifix-0.0.1-SNAPSHOT.jar}"
[ -f "$JAR_FILE" ] || { echo "[ERROR] Jar 不存在: $JAR_FILE" >&2; exit 1; }
cp "$JAR_FILE" "$PACKAGE_DIR/backend/Aifix-0.0.1-SNAPSHOT.jar"

if [ "${AIFIX_SKIP_FRONTEND_BUILD:-0}" != "1" ]; then
    cd "$PROJECT_ROOT/frontend"
    if ! command -v npm >/dev/null 2>&1; then
        echo '[ERROR] 未找到 npm，请先构建前端后设置 AIFIX_SKIP_FRONTEND_BUILD=1' >&2
        exit 1
    fi
    VITE_API_BASE_URL="${VITE_API_BASE_URL:-/api}" VITE_USE_MOCK=false npm run build
fi

FRONTEND_DIST="${AIFIX_FRONTEND_DIST:-$PROJECT_ROOT/frontend/dist}"
[ -f "$FRONTEND_DIST/index.html" ] || { echo "[ERROR] 前端产物不存在: $FRONTEND_DIST/index.html" >&2; exit 1; }
cp -R "$FRONTEND_DIST/." "$PACKAGE_DIR/frontend/"
cp "$SCRIPT_DIR/start-prod.sh" "$PACKAGE_DIR/scripts/"
cp "$SCRIPT_DIR/verify-loongarch-kylin.sh" "$PACKAGE_DIR/scripts/"
cp "$SCRIPT_DIR/local-inference-server.py" "$PACKAGE_DIR/scripts/"
cp "$PROJECT_ROOT/backend/doc/production_deployment_runbook.md" "$PACKAGE_DIR/docs/"
cp "$PROJECT_ROOT/backend/docker/frontend.nginx.conf" "$PACKAGE_DIR/docs/frontend.nginx.conf"

cat > "$PACKAGE_DIR/README.txt" <<'EOF'
AIFIX LoongArch + 银河麒麟部署包

1. 将 backend/Aifix-0.0.1-SNAPSHOT.jar 部署到目标服务器。
2. 按 docs/production_deployment_runbook.md 配置环境变量。
3. 使用 scripts/start-prod.sh start 启动后端。
4. 使用 scripts/verify-loongarch-kylin.sh 执行现场验收。
5. frontend/ 为静态前端产物，请使用麒麟环境的 Nginx 或其他 Web 服务器部署。

本包不包含任何密钥、Cookie、Token 或演示密码。
EOF

printf '部署包已生成: %s\n' "$PACKAGE_DIR"
