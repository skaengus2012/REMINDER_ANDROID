#!/usr/bin/env bash
# Tests for tap-field.sh against a saved uiautomator dump, without sending taps. Needs no device.
# Usage: bash maestro/scripts/test/tap_field_test.sh
set -u

TEST_DIR="$(cd "$(dirname "$0")" && pwd)"
TAP_FIELD="$TEST_DIR/../tap-field.sh"
FIXTURE="$TEST_DIR/fixtures/all_screen.xml"
failures=0

expect() { # NAME EXPECTED_STATUS EXPECTED_OUTPUT ARGS...
  local name="$1" expected_status="$2" expected="$3"
  shift 3
  local actual status
  actual="$(DRY_RUN=1 bash "$TAP_FIELD" "$@" 2>/dev/null)"
  status=$?
  if [[ $status -eq $expected_status && "$actual" == "$expected" ]]; then
    echo "ok   $name"
  else
    echo "FAIL $name: expected exit $expected_status \"$expected\", got exit $status \"$actual\""
    failures=$((failures + 1))
  fi
}

# A2-2's title field is [120,470][900,550]: 80 px high, so half a line is 30 px from the edge.
expect "end taps right of the text on the last line" 0 "888 520" \
  --end --id edittext_title --near-text A2-2 --dump "$FIXTURE"
expect "start taps the first character on the first line" 0 "132 500" \
  --start --id edittext_title --near-text A2-2 --dump "$FIXTURE"
expect "inset moves the tap in from the side" 0 "165 500" \
  --start --inset 45 --id edittext_title --near-text A2-2 --dump "$FIXTURE"
expect "a bad inset is rejected" 2 "" --start --inset far --id edittext_title --near-text A2-2 --dump "$FIXTURE"
expect "a field that is not there is exit 1" 1 "" \
  --end --id edittext_detail --near-text A2-2 --dump "$FIXTURE"
expect "a row that is not there is exit 1" 1 "" \
  --end --id edittext_title --near-text A9-9 --dump "$FIXTURE"
expect "a missing side is rejected" 2 "" --id edittext_title --near-text A2-2 --dump "$FIXTURE"
expect "a missing row is rejected" 2 "" --end --id edittext_title --dump "$FIXTURE"
expect "a bad timeout is rejected" 2 "" --end --id edittext_title --near-text A2-2 --timeout-ms soon

if [[ $failures -ne 0 ]]; then
  echo "$failures test(s) failed"
  exit 1
fi
echo "all tap-field tests passed"
