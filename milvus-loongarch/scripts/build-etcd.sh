#!/usr/bin/env bash
set -euxo pipefail
base=/home/vmuser/milvus-loongarch-poc
go=$base/tools/go/bin/go
export PATH=$base/tools/go/bin:/usr/bin:/bin GOPATH=$HOME/go GOMODCACHE=$HOME/go/pkg/mod GOPROXY=https://goproxy.cn,direct GOSUMDB="sum.golang.org https://goproxy.cn/sumdb/sum.golang.org" GOOS=linux GOARCH=loong64 CGO_ENABLED=0 ETCD_UNSUPPORTED_ARCH=loong64
cd "$base/tools/dependency-build/src/etcd-3.5.17/server"
"$go" build -trimpath -o "$base/tools/etcd/etcd" .
cd ../etcdctl
"$go" build -trimpath -o "$base/tools/etcd/etcdctl" .
"$base/tools/etcd/etcd" --version
"$base/tools/etcd/etcdctl" version
