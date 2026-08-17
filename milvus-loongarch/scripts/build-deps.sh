#!/usr/bin/env bash
set -euo pipefail

base="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
work="$base/tools/dependency-build"
go="$base/tools/go/bin/go"
export PATH=$base/tools/go/bin:/usr/bin:/bin
export GOPATH=$HOME/go
export GOMODCACHE=$HOME/go/pkg/mod
export GOPROXY=https://goproxy.cn,direct
export GOSUMDB="sum.golang.org https://goproxy.cn/sumdb/sum.golang.org"
export GOOS=linux GOARCH=loong64 CGO_ENABLED=0
mkdir -p "$work/src" "$base/tools/etcd" "$base/tools/minio"
if [ ! -d "$work/src/etcd-3.5.17" ]; then
    curl -fL --retry 5 --retry-all-errors --retry-delay 2 --connect-timeout 20 --max-time 900 \
        -o "$work/etcd-v3.5.17.tar.gz" https://codeload.github.com/etcd-io/etcd/tar.gz/refs/tags/v3.5.17
    tar -xzf "$work/etcd-v3.5.17.tar.gz" -C "$work/src"
fi
cd "$work/src/etcd-3.5.17"
if [ ! -x "$base/tools/etcd/etcd" ]; then "$go" build -trimpath -o "$base/tools/etcd/etcd" ./etcd; fi
if [ ! -x "$base/tools/etcd/etcdctl" ]; then "$go" build -trimpath -o "$base/tools/etcd/etcdctl" ./etcdctl; fi
if [ ! -d "$work/src/minio-RELEASE.2025-10-15T17-29-55Z" ]; then
    curl -fL --retry 5 --retry-all-errors --retry-delay 2 --connect-timeout 20 --max-time 900 \
        -o "$work/minio.tar.gz" https://codeload.github.com/minio/minio/tar.gz/refs/tags/RELEASE.2025-10-15T17-29-55Z
    tar -xzf "$work/minio.tar.gz" -C "$work/src"
fi
cd "$work/src/minio-RELEASE.2025-10-15T17-29-55Z"
if [ ! -x "$base/tools/minio/minio" ]; then "$go" build -trimpath -o "$base/tools/minio/minio" .; fi
"$base/tools/etcd/etcd" --version
"$base/tools/etcd/etcdctl" version
"$base/tools/minio/minio" --version
