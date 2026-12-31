#!/usr/bin/env bash
# 일곱 개 이미지를 만들어 k3d 클러스터에 넣는다.
set -euo pipefail
cd "$(dirname "$0")/../.."
./gradlew bootJar --console=plain -q
IMAGES=()
for s in member-service product-service order-service payment-service wallet-service settlement-service gateway; do
  docker build -q -f infra/docker/Dockerfile --build-arg SERVICE=$s -t fitpay/$s:dev . > /dev/null
  IMAGES+=("fitpay/$s:dev")
done
k3d image import -c fitpay "${IMAGES[@]}"
