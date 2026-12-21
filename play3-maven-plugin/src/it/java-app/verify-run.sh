#!/usr/bin/env bash
#
# Integration test for the play3:run goal.
#
# Starts the Play! server in development mode in the background, checks that the page is served, modifies a template
# and checks that the changed page is served after hot reload, then stops the server by sending Enter.
#
set -euo pipefail

MVN="${1:?maven executable not specified}"
LOCAL_REPO="${2:?local repository not specified}"
PORT="${3:?port not specified}"
PROJECT_DIR="${4:?project directory not specified}"
TARGET_DIR="${5:?target directory not specified}"

LOG_FILE="$TARGET_DIR/play3-run.log"
FIFO_FILE="$TARGET_DIR/play3-run.stdin"
TEMPLATE_FILE="$PROJECT_DIR/app/views/index.scala.html"
TEMPLATE_BACKUP="$TARGET_DIR/index.scala.html.orig"
ORIGINAL_TEXT="Play 3 Java sample"
CHANGED_TEXT="Play 3 Java sample (reloaded)"

rm -f "$FIFO_FILE" "$TEMPLATE_BACKUP"
mkfifo "$FIFO_FILE"
cp "$TEMPLATE_FILE" "$TEMPLATE_BACKUP"

RUN_PID=""
cleanup() {
    local status=$?
    trap - EXIT
    if [ -n "$RUN_PID" ] && kill -0 "$RUN_PID" 2>/dev/null; then
        kill "$RUN_PID" 2>/dev/null || true
        wait "$RUN_PID" 2>/dev/null || true
    fi
    cp "$TEMPLATE_BACKUP" "$TEMPLATE_FILE" 2>/dev/null || true
    rm -f "$FIFO_FILE" "$TEMPLATE_BACKUP"
    exit $status
}
trap cleanup EXIT

cd "$PROJECT_DIR"

"$MVN" -B -Dmaven.repo.local="$LOCAL_REPO" -Dplay3.httpPort="$PORT" play3:run \
    <"$FIFO_FILE" >"$LOG_FILE" 2>&1 &
RUN_PID=$!

# Keep the write end of the FIFO open so play3:run waits for Enter after startup.
exec 3>"$FIFO_FILE"

fetch_page() {
    curl -fsS --max-time 5 "http://127.0.0.1:$PORT/" 2>/dev/null || true
}

wait_for_text() {
    local expected="$1"
    local timeout="$2"
    local deadline=$((SECONDS + timeout))
    local content=""
    while [ $SECONDS -lt $deadline ]; do
        content="$(fetch_page)"
        if [[ "$content" == *"$expected"* ]]; then
            echo "Page contains \"$expected\""
            return 0
        fi
        if ! kill -0 "$RUN_PID" 2>/dev/null; then
            echo "play3:run exited unexpectedly" >&2
            tail -n 100 "$LOG_FILE" >&2 || true
            return 1
        fi
        sleep 1
    done
    echo "Timed out waiting for page text \"$expected\"" >&2
    echo "Last response: $content" >&2
    tail -n 100 "$LOG_FILE" >&2 || true
    return 1
}

wait_for_text "$ORIGINAL_TEXT" 120

sed -i "s|$ORIGINAL_TEXT|$CHANGED_TEXT|" "$TEMPLATE_FILE"

wait_for_text "$CHANGED_TEXT" 120

cp "$TEMPLATE_BACKUP" "$TEMPLATE_FILE"

# Send Enter to stop the development server.
printf '\n' >&3
exec 3>&-

if ! wait "$RUN_PID"; then
    echo "play3:run failed" >&2
    tail -n 100 "$LOG_FILE" >&2 || true
    exit 1
fi
echo "play3:run stopped"
