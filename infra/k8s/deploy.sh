#!/usr/bin/env bash
# 사용법: ./infra/k8s/deploy.sh [helm 옵션]
set -euo pipefail
cd "$(dirname "$0")/../.."
helm upgrade --install fitpay infra/helm/fitpay --namespace fitpay "$@"
kubectl wait --for=condition=Available deploy --all --timeout=420s
