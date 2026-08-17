#!/usr/bin/env bash
# 一键验收：etcd/minio/milvus 健康 + 端口 + REST v2 全链路连通性
set -uo pipefail

BASE="${MILVUS_POC_BASE:-/home/vmuser/milvus-loongarch-poc}"
FAIL=0

echo "===== 1. 进程 ====="
ps -o pid,user,etime,cmd -C milvus,etcd,minio 2>/dev/null | cut -c1-110 || true

echo
echo "===== 2. 端口 ====="
ss -ltnp | grep -E ':19530|:9091|:2379|:9000|:9001' || { echo "[FAIL] 端口缺失"; FAIL=1; }

echo
echo "===== 3. etcd 健康 ====="
"$BASE/tools/etcd/etcdctl" --endpoints=http://127.0.0.1:2379 endpoint health 2>&1 | head -2 || FAIL=1

echo
echo "===== 4. MinIO 健康 ====="
curl -s -o /dev/null -w "minio/live  %{http_code}\n" http://127.0.0.1:9000/minio/health/live || FAIL=1
curl -s -o /dev/null -w "minio/ready %{http_code}\n" http://127.0.0.1:9000/minio/health/ready || FAIL=1

echo
echo "===== 5. Milvus healthz ====="
curl -s http://127.0.0.1:9091/healthz || FAIL=1
echo

echo
echo "===== 6. REST v2 全链路（list/create/insert/load/search/query/drop）====="
python3 - <<'PY'
import json, os, urllib.request, time
BASE = "http://127.0.0.1:19530"
COLLECTION = "aifix_connectivity_test_%s" % os.getpid()

def post(path, payload, timeout=30):
    data = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(BASE + path, data=data, headers={"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except Exception as e:
        return -1, "EXC: %r" % e

def ok(path, payload, label):
    st, body = post(path, payload)
    print("== %s -> HTTP %s" % (label, st))
    print("   %s" % body[:400])
    try:
        return json.loads(body).get("code", -1) == 0
    except Exception:
        return st == 200

r = True
r &= ok("/v2/vectordb/collections/list", {}, "LIST")
schema = {
    "collectionName": COLLECTION,
    "dimension": 8, "metricType": "L2",
    "primaryFieldName": "id", "vectorFieldName": "vector",
    "fields": [
        {"fieldName": "id", "dataType": "Int64", "isPrimary": True},
        {"fieldName": "vector", "dataType": "FloatVector", "elementTypeParams": {"dim": "8"}},
        {"fieldName": "text", "dataType": "VarChar", "elementTypeParams": {"max_length": "64"}},
    ],
}
r &= ok("/v2/vectordb/collections/create", schema, "CREATE")
r &= ok("/v2/vectordb/entities/insert", {
    "collectionName": COLLECTION,
    "data": [
        {"id": 1, "vector": [0.1,0.2,0.3,0.4,0.5,0.6,0.7,0.8], "text": "hello"},
        {"id": 2, "vector": [0.9,0.8,0.7,0.6,0.5,0.4,0.3,0.2], "text": "world"},
        {"id": 3, "vector": [0.5,0.5,0.5,0.5,0.5,0.5,0.5,0.5], "text": "milvus"},
    ],
}, "INSERT")
r &= ok("/v2/vectordb/collections/load", {"collectionName": COLLECTION}, "LOAD")
time.sleep(3)
r &= ok("/v2/vectordb/entities/search", {
    "collectionName": COLLECTION,
    "data": [[0.1,0.2,0.3,0.4,0.5,0.6,0.7,0.8]],
    "annsField": "vector", "limit": 2, "outputFields": ["id", "text"],
}, "SEARCH")
r &= ok("/v2/vectordb/entities/query", {
    "collectionName": COLLECTION, "filter": "id >= 0", "outputFields": ["count(*)"],
}, "QUERY_COUNT")
r &= ok("/v2/vectordb/collections/drop", {"collectionName": COLLECTION}, "DROP")
print("REST_V2_ALL_OK" if r else "REST_V2_FAILED")
if not r:
    raise SystemExit(1)
PY
REST_RC=$?
[ $REST_RC -ne 0 ] && FAIL=1

echo
if [ $FAIL -eq 0 ]; then
    echo "===== 验收通过 ✅ ====="
else
    echo "===== 验收存在失败项 ❌ ====="
fi
exit $FAIL
