#!/usr/bin/env bash
# by AI.Coding：FileShareServer 单机部署启动脚本，保证运行目录固定在发布包根目录。
set -euo pipefail

APP_HOME="$(cd "$(dirname "$0")/.." && pwd)"
JAR_FILE="$APP_HOME/file-share-server.jar"
CONFIG_FILE="$APP_HOME/config/application.yml"
PID_FILE="$APP_HOME/file-share-server.pid"
LOG_DIR="$APP_HOME/logs"
LOG_FILE="$LOG_DIR/file-share-server.log"

# by AI.Coding：启动前创建运行时目录，避免首次部署时因日志或上传目录缺失而启动失败。
mkdir -p "$LOG_DIR" "$APP_HOME/data/uploads"

if [ -f "$PID_FILE" ]; then
  OLD_PID="$(cat "$PID_FILE")"
  if [ -n "$OLD_PID" ] && kill -0 "$OLD_PID" >/dev/null 2>&1; then
    echo "FileShareServer is already running, pid=$OLD_PID"
    exit 0
  fi
  rm -f "$PID_FILE"
fi

if [ ! -f "$JAR_FILE" ]; then
  echo "Jar not found: $JAR_FILE"
  exit 1
fi

if [ ! -f "$CONFIG_FILE" ]; then
  echo "Config not found: $CONFIG_FILE"
  exit 1
fi

JAVA_BIN="${JAVA_HOME:-}"
if [ -n "$JAVA_BIN" ]; then
  JAVA_BIN="$JAVA_BIN/bin/java"
else
  JAVA_BIN="java"
fi

cd "$APP_HOME"

# by AI.Coding：外置 application.yml 优先覆盖 jar 内配置，服务器上只需要改 config 目录。
nohup "$JAVA_BIN" ${JAVA_OPTS:-} -jar "$JAR_FILE" \
  --spring.config.additional-location="file:$CONFIG_FILE" \
  > "$LOG_FILE" 2>&1 &

PID="$!"
echo "$PID" > "$PID_FILE"
echo "FileShareServer started, pid=$PID"
echo "Log: $LOG_FILE"
