#!/usr/bin/env bash
set -euxo pipefail
base=/home/vmuser/milvus-loongarch-poc
work=$base/tools/dependency-build
go=$base/tools/go/bin/go
export PATH=$base/tools/go/bin:/usr/bin:/bin GOPATH=$HOME/go GOMODCACHE=$HOME/go/pkg/mod GOPROXY=https://goproxy.cn,direct GOSUMDB="sum.golang.org https://goproxy.cn/sumdb/sum.golang.org" GOOS=linux GOARCH=loong64 CGO_ENABLED=0
mkdir -p "$work/src"
if [ ! -d "$base/tools/dependency-build/src/minio-RELEASE.2025-10-15T17-29-55Z" ]; then curl -fL --retry 5 --retry-all-errors --retry-delay 2 -o "$base/tools/dependency-build/minio.tar.gz" https://codeload.github.com/minio/minio/tar.gz/refs/tags/RELEASE.2025-10-15T17-29-55Z; tar -xzf "$base/tools/dependency-build/minio.tar.gz" -C "$base/tools/dependency-build/src"; fi
cd "$base/tools/dependency-build/src/minio-RELEASE.2025-10-15T17-29-55Z"
"$go" build -trimpath -o "$base/tools/minio/minio" .
"$base/tools/minio/minio" --version
