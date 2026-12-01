#!/usr/bin/env bash
# by AI.Coding：FileShareServer 单机部署停止脚本，优先优雅停止，超时后再强制结束。
set -euo pipefail

APP_HOME="$(cd "$(dirname "$0")/.." && pwd)"
PID_FILE="$APP_HOME/file-share-server.pid"

if [ ! -f "$PID_FILE" ]; then
  echo "FileShareServer is not running: pid file not found"
  exit 0
fi

PID="$(cat "$PID_FILE")"
if [ -z "$PID" ] || ! kill -0 "$PID" >/dev/null 2>&1; then
  rm -f "$PID_FILE"
  echo "FileShareServer is not running"
  exit 0
fi

kill "$PID"

# by AI.Coding：给 Spring Boot 留出关闭 H2 数据库和文件句柄的时间，降低数据损坏风险。
for _ in $(seq 1 30); do
  if ! kill -0 "$PID" >/dev/null 2>&1; then
    rm -f "$PID_FILE"
    echo "FileShareServer stopped"
    exit 0
  fi
  sleep 1
done

kill -9 "$PID" >/dev/null 2>&1 || true
rm -f "$PID_FILE"
echo "FileShareServer force stopped"
