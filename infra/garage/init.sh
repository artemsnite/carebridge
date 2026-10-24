#!/bin/sh
# Однократная настройка Garage через admin API: layout, бакет, ключ. Идемпотентно.
set -eu
set -o pipefail
API=http://garage:3903/v2
AUTH="Authorization: Bearer ${GARAGE_ADMIN_TOKEN}"
JSON="Content-Type: application/json"
# ответы Garage форматированы — сжимаем пробелы, чтобы разбирать их sed
call() { curl -fsS -H "$AUTH" -H "$JSON" "$@" | tr -d ' \n'; }

STATUS=$(call "$API/GetClusterStatus")
NODE=$(echo "$STATUS" | sed -n 's/.*"nodes":\[{"id":"\([0-9a-f]*\)".*/\1/p')

if echo "$STATUS" | grep -q '"layoutVersion":0'; then
  call -X POST "$API/UpdateClusterLayout" \
    -d "{\"roles\":[{\"id\":\"$NODE\",\"zone\":\"dc1\",\"capacity\":1073741824,\"tags\":[]}]}" >/dev/null
  call -X POST "$API/ApplyClusterLayout" -d '{"version":1}' >/dev/null
fi

call -X POST "$API/ImportKey" \
  -d "{\"name\":\"carebridge\",\"accessKeyId\":\"${S3_ACCESS_KEY}\",\"secretAccessKey\":\"${S3_SECRET_KEY}\"}" >/dev/null 2>&1 || true
call -X POST "$API/CreateBucket" -d "{\"globalAlias\":\"${S3_BUCKET}\"}" >/dev/null 2>&1 || true
BUCKET_ID=$(call "$API/GetBucketInfo?globalAlias=${S3_BUCKET}" | sed -n 's/^{"id":"\([0-9a-f]*\)".*/\1/p')
call -X POST "$API/AllowBucketKey" \
  -d "{\"bucketId\":\"$BUCKET_ID\",\"accessKeyId\":\"${S3_ACCESS_KEY}\",\"permissions\":{\"read\":true,\"write\":true,\"owner\":true}}" >/dev/null
echo "garage ready: bucket ${S3_BUCKET}"
