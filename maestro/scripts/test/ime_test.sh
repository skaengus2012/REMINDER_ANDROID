#!/usr/bin/env bash
# Tests for ime.sh against saved `dumpsys input_method` output. Needs no device.
# Usage: bash maestro/scripts/test/ime_test.sh
set -u

TEST_DIR="$(cd "$(dirname "$0")" && pwd)"
IME="$TEST_DIR/../ime.sh"
FIXTURES="$TEST_DIR/fixtures"
failures=0

expect() { # NAME EXPECTED_STATUS EXPECTED_OUTPUT ARGS...
  local name="$1" expected_status="$2" expected="$3"
  shift 3
  local actual status
  actual="$(bash "$IME" "$@" 2>/dev/null)"
  status=$?
  if [[ $status -eq $expected_status && "$actual" == "$expected" ]]; then
    echo "ok   $name"
  else
    echo "FAIL $name: expected exit $expected_status \"$expected\", got exit $status \"$actual\""
    failures=$((failures + 1))
  fi
}

expect "a shown keyboard prints shown" 0 "shown" --dump "$FIXTURES/ime_shown.txt"
expect "a hidden keyboard prints hidden" 0 "hidden" --dump "$FIXTURES/ime_hidden.txt"
expect "a dump without the IME state fails" 3 "" --dump "$FIXTURES/ime_unknown.txt"
expect "expect shown passes when shown" 0 "shown" --dump "$FIXTURES/ime_shown.txt" --expect shown
expect "expect hidden fails when shown" 1 "shown" --dump "$FIXTURES/ime_shown.txt" --expect hidden
expect "expect shown fails when hidden" 1 "hidden" --dump "$FIXTURES/ime_hidden.txt" --expect shown
expect "an unknown expected state is rejected" 2 "" --dump "$FIXTURES/ime_shown.txt" --expect up
expect "an unknown option is rejected" 2 "" --wait 3
expect "a missing dump file is rejected" 2 "" --dump "$FIXTURES/no_such_file.txt"
# adb failing is "could not read", not "not the expected state".
ADB=false expect "a failing adb is could-not-read" 3 "" --expect shown

if [[ $failures -ne 0 ]]; then
  echo "$failures test(s) failed"
  exit 1
fi
echo "all ime tests passed"
