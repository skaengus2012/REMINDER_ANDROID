#!/usr/bin/env bash
# Tests for popups.sh against saved `dumpsys window windows` output. Needs no device.
# Usage: bash maestro/scripts/test/popups_test.sh
set -u

TEST_DIR="$(cd "$(dirname "$0")" && pwd)"
POPUPS="$TEST_DIR/../popups.sh"
FIXTURES="$TEST_DIR/fixtures"
failures=0

expect() { # NAME EXPECTED_STATUS EXPECTED_OUTPUT ARGS...
  local name="$1" expected_status="$2" expected="$3"
  shift 3
  local actual status
  actual="$(bash "$POPUPS" "$@" 2>/dev/null)"
  status=$?
  if [[ $status -eq $expected_status && "$actual" == "$expected" ]]; then
    echo "ok   $name"
  else
    echo "FAIL $name: expected exit $expected_status \"$expected\", got exit $status \"$actual\""
    failures=$((failures + 1))
  fi
}

# windows_selection.txt: 2 visible app popups, 1 hidden app popup, 1 popup of another app.
expect "counts the app's visible popups only" 0 "2" --dump "$FIXTURES/windows_selection.txt"
expect "no popups prints 0" 0 "0" --dump "$FIXTURES/windows_plain.txt"
expect "package picks whose popups to count" 0 "1" --dump "$FIXTURES/windows_selection.txt" --package com.example.other
expect "expect none passes with no popups" 0 "0" --dump "$FIXTURES/windows_plain.txt" --expect none
expect "expect none fails with popups" 1 "2" --dump "$FIXTURES/windows_selection.txt" --expect none
# windows_compose_selection.txt: the popup windows of a Compose title selection as the #1049 device
# run listed them (ko-KR): the toolbar (PopupWindow:, ABOVE_SUB_PANEL) and two handles titled
# "팝업 창" (SUB_PANEL), plus the Activity, a dialog (type APPLICATION) and the keyboard.
expect "counts Compose popups whatever their title" 0 "3" --dump "$FIXTURES/windows_compose_selection.txt"
expect "expect none fails with Compose popups" 1 "3" --dump "$FIXTURES/windows_compose_selection.txt" --expect none
expect "an unknown expected value is rejected" 2 "" --dump "$FIXTURES/windows_plain.txt" --expect some
expect "an unknown option is rejected" 2 "" --wait 3
expect "a missing dump file is rejected" 2 "" --dump "$FIXTURES/no_such_file.txt"
expect "a dump that is not a window list fails" 3 "" --dump "$FIXTURES/ime_shown.txt"
# adb failing is "could not read", not "popups found".
ADB=false expect "a failing adb is could-not-read" 3 "" --expect none

if [[ $failures -ne 0 ]]; then
  echo "$failures test(s) failed"
  exit 1
fi
echo "all popups tests passed"
