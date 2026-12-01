#!/usr/bin/env bash
# by AI.Coding：FileShareServer 单机部署状态脚本，用 pid 文件快速判断服务进程状态。
set -euo pipefail

APP_HOME="$(cd "$(dirname "$0")/.." && pwd)"
PID_FILE="$APP_HOME/file-share-server.pid"

if [ ! -f "$PID_FILE" ]; then
  echo "FileShareServer is stopped"
  exit 3
fi

PID="$(cat "$PID_FILE")"
if [ -n "$PID" ] && kill -0 "$PID" >/dev/null 2>&1; then
  echo "FileShareServer is running, pid=$PID"
  exit 0
fi

echo "FileShareServer is stopped, stale pid=$PID"
exit 1
