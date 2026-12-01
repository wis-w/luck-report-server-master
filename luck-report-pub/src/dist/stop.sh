#!/bin/sh
set -eu

APP_HOME=$(cd "$(dirname "$0")" && pwd)
PID_FILE="$APP_HOME/luck-report.pid"

if [ ! -f "$PID_FILE" ]; then
    echo "[INFO] Luck-Report 未运行"
    exit 0
fi

APP_PID=$(cat "$PID_FILE")
if [ -z "$APP_PID" ] || ! kill -0 "$APP_PID" 2>/dev/null; then
    echo "[INFO] Luck-Report 未运行，清理过期 PID 文件"
    rm -f "$PID_FILE"
    exit 0
fi

echo "[INFO] 正在停止 Luck-Report，PID=$APP_PID"
kill "$APP_PID"

WAIT_COUNT=0
while kill -0 "$APP_PID" 2>/dev/null; do
    if [ "$WAIT_COUNT" -ge 30 ]; then
        echo "[WARN] 30 秒内未正常退出，执行强制停止"
        kill -9 "$APP_PID" 2>/dev/null || true
        break
    fi
    WAIT_COUNT=$((WAIT_COUNT + 1))
    sleep 1
done

rm -f "$PID_FILE"
echo "[INFO] Luck-Report 已停止"
