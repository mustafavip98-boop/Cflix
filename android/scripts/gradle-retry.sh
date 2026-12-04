#!/usr/bin/env bash
set -uo pipefail

MAX_ATTEMPTS="${GRADLE_MAX_ATTEMPTS:-5}"
DELAY_SECONDS="${GRADLE_INITIAL_DELAY_SECONDS:-15}"
LOG_FILE="$(mktemp -t ciflix-gradle-XXXXXX.log)"
trap 'rm -f "$LOG_FILE"' EXIT

is_transient_error() {
  grep -Eqi \
    '(status code:? *429|HTTP 429|Too Many Requests|status code:? *50[234]|Could not GET .*https?://|Could not HEAD .*https?://|Could not transfer artifact|Read timed out|Connect timed out|SocketTimeoutException|Connection reset|UnknownHostException|Temporary failure in name resolution)' \
    "$1"
}

attempt=1
while true; do
  : > "$LOG_FILE"
  echo ">>> [Attempt ${attempt}/${MAX_ATTEMPTS}] Running: ./gradlew $*"

  ./gradlew "$@" 2>&1 | tee "$LOG_FILE"
  exit_code="${PIPESTATUS[0]}"

  if [ "$exit_code" -eq 0 ]; then
    exit 0
  fi

  if [ "$attempt" -ge "$MAX_ATTEMPTS" ]; then
    echo ">>> Gradle failed after ${attempt} attempts (exit code ${exit_code})."
    exit "$exit_code"
  fi

  if is_transient_error "$LOG_FILE"; then
    echo ">>> Transient rate-limit or network error detected (HTTP 429 / 5xx / timeout). Waiting ${DELAY_SECONDS}s before retry..."
    sleep "$DELAY_SECONDS"
    DELAY_SECONDS=$((DELAY_SECONDS * 2))
    attempt=$((attempt + 1))
  else
    echo ">>> Non-transient Gradle failure (exit code ${exit_code}); skipping retry."
    exit "$exit_code"
  fi
done
