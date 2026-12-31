#!/usr/bin/env bash
# 사용법: ./infra/k8s/cluster.sh create | delete
set -euo pipefail
if [ "$1" = create ]; then
  k3d cluster create fitpay -p "8080:80@loadbalancer" --wait
  kubectl create namespace fitpay
  kubectl config set-context --current --namespace=fitpay
else
  k3d cluster delete fitpay
fi
