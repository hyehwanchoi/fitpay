#!/usr/bin/env bash
# 비밀 값은 파일로 저장하지 않는다. 실행할 때 환경변수에서 읽어 클러스터에만 넣는다.
set -euo pipefail
kubectl create secret generic fitpay-secret \
  --from-literal=DB_USERNAME=fitpay \
  --from-literal=DB_PASSWORD="${DB_PASSWORD:-fitpay}" \
  --from-literal=JWT_SECRET="${JWT_SECRET:-$(openssl rand -hex 32)}" \
  --from-literal=PG_SECRET_KEY="${PG_SECRET_KEY:-test}" \
  --dry-run=client -o yaml | kubectl apply -f -
