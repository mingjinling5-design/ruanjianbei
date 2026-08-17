#!/usr/bin/env bash
#
# LoongArch64 一键构建/启动/验收 Milvus v2.6.14。
#
# 默认面向已经准备好的 POC 工作区：
#   /home/vmuser/milvus-loongarch-poc
#
# 特性：
#   - 只接受 loongarch64，避免在 x86/ARM 上误执行；
#   - 构建过程可续跑，默认复用已验证的 bin/milvus，不清理数据；
#   - 自动检查/应用 LoongArch 补丁和 Conan 缓存补丁；
#   - 启动 etcd、MinIO、Milvus 后执行 REST v2 全链路验收；
#   - 每次运行写独立日志，并用锁避免两次构建并发写同一工作区。
#
# 常用用法：
#   bash scripts/bootstrap-loongarch.sh
#   MILVUS_FORCE_BUILD=1 MILVUS_BUILD_JOBS=1 bash scripts/bootstrap-loongarch.sh
#   MILVUS_SKIP_BUILD=1 bash scripts/bootstrap-loongarch.sh
#
set -Eeuo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_DIR="$(cd -- "$SCRIPT_DIR/.." && pwd)"
BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
SRC="${MILVUS_SRC_DIR:-$BASE/src}"
PATCH_DIR="${MILVUS_PATCH_DIR:-$REPO_DIR/patches}"
CONF_DIR="${MILVUS_CONF_DIR:-$BASE/connectivity-independent/config}"
LOG_DIR="${MILVUS_BOOTSTRAP_LOG_DIR:-$BASE/connectivity-independent/logs}"
BUILD_JOBS="${MILVUS_BUILD_JOBS:-1}"
SKIP_BUILD="${MILVUS_SKIP_BUILD:-0}"
FORCE_BUILD="${MILVUS_FORCE_BUILD:-0}"
SKIP_DEPENDENCY_BUILD="${MILVUS_SKIP_DEPENDENCY_BUILD:-0}"
SKIP_VERIFY="${MILVUS_SKIP_VERIFY:-0}"
MILVUS_COMMIT="${MILVUS_COMMIT:-8222eca}"
MILVUS_REPO_URL="${MILVUS_REPO_URL:-https://github.com/milvus-io/milvus.git}"

# systemd/runuser 的非登录环境可能没有把 sbin 放入 PATH；ss 等验收命令通常位于这里。
export PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:${PATH:-}"

die() {
    echo "[FAIL] $*" >&2
    exit 1
}

warn() {
    echo "[WARN] $*" >&2
}

need_cmd() {
    command -v "$1" >/dev/null 2>&1 || die "缺少命令：$1"
}

arch="$(uname -m)"
[ "$arch" = "loongarch64" ] || die "当前架构为 $arch，本脚本只允许在 loongarch64 上运行"

mkdir -p "$BASE" "$LOG_DIR"
RUN_LOG="$LOG_DIR/bootstrap-$(date +%Y%m%d-%H%M%S).log"
exec > >(tee -a "$RUN_LOG") 2>&1

LOCK_DIR=""
BOOST_PATCH_TMP=""
release_lock() {
    if [ -n "$BOOST_PATCH_TMP" ]; then
        rm -f "$BOOST_PATCH_TMP"
    fi
    if [ -n "$LOCK_DIR" ]; then
        rmdir "$LOCK_DIR" 2>/dev/null || true
    fi
}

on_exit() {
    rc=$?
    release_lock
    if [ "$rc" -eq 0 ]; then
        echo "[OK] LoongArch Milvus 流程完成，日志：$RUN_LOG"
    else
        echo "[FAIL] 流程退出码 $rc，日志：$RUN_LOG" >&2
    fi
}
trap on_exit EXIT

for cmd in git curl tar make patch file ldd ss python3 tee; do
    need_cmd "$cmd"
done

if command -v flock >/dev/null 2>&1; then
    exec 9>"$BASE/.bootstrap.lock"
    flock -n 9 || die "已有另一实例在运行：$BASE/.bootstrap.lock"
else
    LOCK_DIR="$BASE/.bootstrap.lock.d"
    mkdir "$LOCK_DIR" 2>/dev/null || die "已有另一实例在运行：$LOCK_DIR"
fi

echo "=== LoongArch Milvus bootstrap ==="
echo "base=$BASE"
echo "source=$SRC"
echo "commit=$MILVUS_COMMIT"
echo "jobs=$BUILD_JOBS skip_build=$SKIP_BUILD force_build=$FORCE_BUILD"

if [ ! -d "$SRC/.git" ]; then
    [ ! -e "$SRC" ] || die "源码路径存在但不是 Git 仓库：$SRC"
    mkdir -p "$(dirname "$SRC")"
    echo "[1/7] 拉取 Milvus $MILVUS_COMMIT"
    git clone "$MILVUS_REPO_URL" "$SRC"
    git -C "$SRC" checkout --detach "$MILVUS_COMMIT"
else
    echo "[1/7] 校验 Milvus 源码提交"
fi

HEAD="$(git -C "$SRC" rev-parse --short=7 HEAD 2>/dev/null)" || die "无法读取源码 Git 提交：$SRC"
[ "$HEAD" = "$MILVUS_COMMIT" ] || die "源码提交为 $HEAD，期望 $MILVUS_COMMIT；请先切换到固定提交，脚本不会替你丢弃本地修改"

MAIN_PATCH="$PATCH_DIR/milvus-loongarch.patch"
[ -f "$MAIN_PATCH" ] || die "缺少主补丁：$MAIN_PATCH"
if git -C "$SRC" apply --check "$MAIN_PATCH" 2>/dev/null; then
    git -C "$SRC" apply "$MAIN_PATCH"
    echo "已应用主补丁：$(basename "$MAIN_PATCH")"
elif git -C "$SRC" apply --reverse --check "$MAIN_PATCH" 2>/dev/null; then
    echo "主补丁已应用"
else
    die "主补丁无法应用，也无法判定为已应用：$MAIN_PATCH"
fi

apply_recipe_patch() {
    local package="$1"
    local filename="$2"
    local patch_file="$3"
    local marker="$4"
    local found=0
    local target
    local root

    for root in "$BASE/recipes/$package" "$BASE/conan-home/.conan/data/$package"; do
        [ -d "$root" ] || continue
        while IFS= read -r -d '' target; do
            found=1
            if patch --dry-run --batch --forward -p0 -d "$(dirname "$target")" < "$patch_file" >/dev/null 2>&1; then
                patch --batch --forward -p0 -d "$(dirname "$target")" < "$patch_file" >/dev/null
                echo "已应用 Conan 补丁：$package -> $target"
            elif grep -Fq "$marker" "$target" 2>/dev/null; then
                echo "Conan 补丁已存在：$target"
            else
                warn "Conan 目标存在但补丁不匹配，保留现场供排查：$target"
            fi
        done < <(find "$root" -type f -name "$filename" -print0 2>/dev/null)
    done

    if [ "$found" -eq 0 ]; then
        warn "未找到 $package/$filename；若是全新 Conan 缓存，需要先准备 POC recipes/cache，再续跑本脚本"
    fi
}

echo "[2/7] 准备 Conan/ Cargo 的 LoongArch 补丁"
BOOST_PATCH_TMP="$(mktemp)"
sed "s|/home/vmuser/milvus-loongarch-poc|$BASE|g" "$PATCH_DIR/boost-file-source.patch" > "$BOOST_PATCH_TMP"
apply_recipe_patch flex conanfile.py "$PATCH_DIR/flex-loongarch.patch" "automake-1.16"
apply_recipe_patch libunwind conanfile.py "$PATCH_DIR/libunwind-loongarch.patch" "automake-1.16"
apply_recipe_patch boost conandata.yml "$BOOST_PATCH_TMP" "boost_1_83_0.verified.tar.bz2"

CARGO_CONFIG="$SRC/internal/core/thirdparty/tantivy/tantivy-binding/.cargo/config.toml"
mkdir -p "$(dirname "$CARGO_CONFIG")"
if [ ! -f "$CARGO_CONFIG" ]; then
    cp "$PATCH_DIR/cargo-config.toml" "$CARGO_CONFIG"
elif ! grep -Fq 'git-fetch-with-cli = true' "$CARGO_CONFIG"; then
    printf '\n' >> "$CARGO_CONFIG"
    cat "$PATCH_DIR/cargo-config.toml" >> "$CARGO_CONFIG"
fi

export PATH="$BASE/tools/go/bin:$BASE/tools/conan-venv/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:${PATH:-}"
export GOPATH="${GOPATH:-$HOME/go}"
export GOMODCACHE="${GOMODCACHE:-$GOPATH/pkg/mod}"
export GOPROXY="${GOPROXY:-https://goproxy.cn,direct}"
export GOSUMDB="${GOSUMDB:-sum.golang.org https://goproxy.cn/sumdb/sum.golang.org}"
export CONAN_USER_HOME="${CONAN_USER_HOME:-$BASE/conan-home}"
export CMAKE_BUILD_PARALLEL_LEVEL="$BUILD_JOBS"
export ETCD_UNSUPPORTED_ARCH=loong64

echo "[3/7] 检查/构建 etcd 与 MinIO"
if [ "$SKIP_DEPENDENCY_BUILD" != "1" ] && { [ ! -x "$BASE/tools/etcd/etcd" ] || [ ! -x "$BASE/tools/etcd/etcdctl" ] || [ ! -x "$BASE/tools/minio/minio" ]; }; then
    MILVUS_POC_BASE="$BASE" bash "$SCRIPT_DIR/build-deps.sh"
fi
[ -x "$BASE/tools/etcd/etcd" ] || die "缺少 etcd：$BASE/tools/etcd/etcd"
[ -x "$BASE/tools/etcd/etcdctl" ] || die "缺少 etcdctl：$BASE/tools/etcd/etcdctl"
[ -x "$BASE/tools/minio/minio" ] || die "缺少 MinIO：$BASE/tools/minio/minio"

echo "[4/7] 检查/构建 Milvus 主程序"
MILVUS_BIN="$SRC/bin/milvus"
if [ "$SKIP_BUILD" = "1" ]; then
    echo "跳过源码构建（MILVUS_SKIP_BUILD=1）"
elif [ "$FORCE_BUILD" = "1" ] || [ ! -x "$MILVUS_BIN" ]; then
    MILVUS_POC_BASE="$BASE" MILVUS_BUILD_JOBS="$BUILD_JOBS" \
        bash "$SCRIPT_DIR/build-milvus-loong64.sh" "$SRC" "$PATCH_DIR"
else
    echo "复用已存在的 Milvus 产物；如需重新编译请设置 MILVUS_FORCE_BUILD=1"
fi

[ -x "$MILVUS_BIN" ] || die "缺少 Milvus 可执行文件：$MILVUS_BIN"
FILE_INFO="$(file "$MILVUS_BIN")"
echo "$FILE_INFO"
echo "$FILE_INFO" | grep -qi 'loongarch' || die "产物不是 LoongArch ELF：$MILVUS_BIN"
if ldd "$MILVUS_BIN" 2>&1 | grep -q 'not found'; then
    ldd "$MILVUS_BIN" >&2 || true
    die "Milvus 动态库存在 not found"
fi

mkdir -p "$BASE/connectivity-independent" "$BASE/connectivity-independent/logs" \
    "$BASE/connectivity-independent/etcd-data" "$BASE/connectivity-independent/minio-data" \
    "$BASE/connectivity-independent/milvus-data" "$BASE/connectivity-independent/rdb_data"
[ -f "$CONF_DIR/user.yaml" ] || die "缺少运行时配置：$CONF_DIR/user.yaml"

echo "[5/7] 启动 etcd、MinIO、Milvus（不清理已有数据）"
MILVUS_POC_BASE="$BASE" bash "$SCRIPT_DIR/start-etcd.sh"
MILVUS_POC_BASE="$BASE" bash "$SCRIPT_DIR/start-minio.sh"
MILVUS_POC_BASE="$BASE" MILVUS_CONF_DIR="$CONF_DIR" bash "$SCRIPT_DIR/start-milvus-standalone.sh"

wait_port() {
    local port="$1"
    local attempt
    for attempt in $(seq 1 60); do
        if ss -ltn 2>/dev/null | grep -Eq ":${port}([[:space:]]|$)"; then
            return 0
        fi
        sleep 1
    done
    return 1
}

echo "[6/7] 等待服务就绪"
wait_port 2379 || die "etcd 2379 未就绪"
wait_port 9000 || die "MinIO 9000 未就绪"
wait_port 19530 || die "Milvus 19530 未就绪；请查看 $BASE/connectivity-independent/logs/milvus-sync-log.log"
for attempt in $(seq 1 60); do
    if [ "$(curl -sS -o /dev/null -w '%{http_code}' --max-time 3 http://127.0.0.1:9091/healthz || true)" = "200" ]; then
        break
    fi
    [ "$attempt" -lt 60 ] || die "Milvus 9091/healthz 未返回 200"
    sleep 1
done

echo "[7/7] 执行 REST v2 全链路验收"
if [ "$SKIP_VERIFY" = "1" ]; then
    echo "跳过验收（MILVUS_SKIP_VERIFY=1）"
else
    MILVUS_POC_BASE="$BASE" bash "$SCRIPT_DIR/verify-connectivity.sh"
fi

echo
echo "=== 验收完成 ==="
echo "Milvus: http://127.0.0.1:19530"
echo "Health : http://127.0.0.1:9091/healthz"
echo "Log    : $RUN_LOG"
