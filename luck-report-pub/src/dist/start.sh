#!/bin/sh
set -eu

APP_HOME=$(cd "$(dirname "$0")" && pwd)
PID_FILE="$APP_HOME/luck-report.pid"
LOG_DIR="$APP_HOME/logs"
JAR_FILE="$APP_HOME/lib/luck-report-pub.jar"
JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/}java"

if [ ! -f "$JAR_FILE" ]; then
    echo "[ERROR] 未找到 $JAR_FILE，请先执行 mvn -Pdist clean package" >&2
    exit 1
fi

if [ -f "$PID_FILE" ]; then
    OLD_PID=$(cat "$PID_FILE")
    if [ -n "$OLD_PID" ] && kill -0 "$OLD_PID" 2>/dev/null; then
        echo "[INFO] Luck-Report 已在运行，PID=$OLD_PID"
        exit 0
    fi
    rm -f "$PID_FILE"
fi

mkdir -p "$LOG_DIR"
cd "$APP_HOME"

# shellcheck disable=SC2086
nohup "$JAVA_BIN" ${JAVA_OPTS:-} \
    -Dlogging.config=file:./config/log4j2.xml \
    -cp "lib/*" com.luck.report.pub.LuckReportApplication "$@" \
    >> "$LOG_DIR/console.log" 2>&1 &

NEW_PID=$!
echo "$NEW_PID" > "$PID_FILE"
sleep 1

if ! kill -0 "$NEW_PID" 2>/dev/null; then
    echo "[ERROR] Luck-Report 启动失败，请查看 $LOG_DIR/console.log" >&2
    rm -f "$PID_FILE"
    exit 1
fi

echo "[INFO] Luck-Report 已启动，PID=$NEW_PID"
echo "[INFO] 日志目录：$LOG_DIR"
