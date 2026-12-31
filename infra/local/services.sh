#!/usr/bin/env bash
# 사용법: ./infra/local/services.sh start | stop | start 이름 | stop 이름
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p build/run
ALL="member product order payment wallet settlement"

start() {
  nohup java -Xmx256m -jar "$1-service/build/libs/$1-service-0.0.1-SNAPSHOT.jar" > "build/run/$1.log" 2>&1 &
  echo $! > "build/run/$1.pid"
}

stop() {
  [ -f "build/run/$1.pid" ] && kill "$(cat "build/run/$1.pid")" 2>/dev/null || true
  rm -f "build/run/$1.pid"
}

wait_up() {
  for _ in $(seq 60); do
    curl -sf "localhost:$1/actuator/health" > /dev/null && return
    sleep 1
  done
  echo "$1 포트의 서비스가 뜨지 않습니다" && exit 1
}

port() {
  case $1 in member) echo 8081 ;; product) echo 8082 ;; order) echo 8083 ;; payment) echo 8084 ;; wallet) echo 8085 ;; settlement) echo 8086 ;; esac
}

for s in ${2:-$ALL}; do "$1" "$s"; done
if [ "$1" = start ]; then
  for s in ${2:-$ALL}; do wait_up "$(port "$s")" && echo "$s 준비됨"; done
fi
