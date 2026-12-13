#!/usr/bin/env bash
# Tests for bounds.sh against a saved uiautomator hierarchy. Needs no device.
# Usage: bash maestro/scripts/test/bounds_test.sh
set -u

TEST_DIR="$(cd "$(dirname "$0")" && pwd)"
BOUNDS="$TEST_DIR/../bounds.sh"
FIXTURE="$TEST_DIR/fixtures/all_screen.xml"
failures=0

expect() {
  local name="$1" expected="$2"
  shift 2
  local actual status
  actual="$(bash "$BOUNDS" --dump "$FIXTURE" "$@" 2>/dev/null)"
  status=$?
  if [[ "$expected" == "FAIL" ]]; then
    if [[ $status -ne 0 ]]; then echo "ok   $name"; else echo "FAIL $name: expected an error, got '$actual'"; failures=$((failures + 1)); fi
    return
  fi
  if [[ $status -eq 0 && "$actual" == "$expected" ]]; then
    echo "ok   $name"
  else
    echo "FAIL $name: expected '$expected', got '$actual' (exit $status)"
    failures=$((failures + 1))
  fi
}

expect "plain id matches package-qualified View id" "60 370" --id button_complete
expect "index picks the nth match in document order" "60 521" --id button_complete --index 1
expect "compose test tag matches the bare resource id" "1010 150" --id schedule_list_toolbar_menu
expect "near-text picks the match in the row holding the text" "60 521" --id button_complete --near-text A2-2
expect "edges prints left top right bottom" "0 450 1080 601" --id layout_content --near-text A2-2 --edges
expect "text alone finds the node with that text" "510 360" --text A2-1
expect "all prints every match" "60 370
60 521" --id button_complete --all
expect "all with no match fails" "FAIL" --id button_missing --all
expect "an id that is not on screen fails" "FAIL" --id button_missing
expect "an index past the matches fails" "FAIL" --id button_complete --index 5
expect "near-text with no row holding the text fails" "FAIL" --id button_complete --near-text A9-9
expect "missing selector fails" "FAIL"

if [[ $failures -ne 0 ]]; then
  echo "$failures test(s) failed"
  exit 1
fi
echo "all bounds tests passed"
