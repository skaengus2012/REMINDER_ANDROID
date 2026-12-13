#!/usr/bin/env bash
# Tests for gesture.sh in dry-run mode. Needs no device.
# Usage: bash maestro/scripts/test/gesture_test.sh
set -u

TEST_DIR="$(cd "$(dirname "$0")" && pwd)"
GESTURE="$TEST_DIR/../gesture.sh"
failures=0

expect_output() {
  local name="$1" expected="$2"
  shift 2
  local actual
  actual="$(DRY_RUN=1 bash "$GESTURE" "$@" 2>&1)"
  if [[ "$actual" == "$expected" ]]; then
    echo "ok   $name"
  else
    echo "FAIL $name"
    diff <(echo "$expected") <(echo "$actual")
    failures=$((failures + 1))
  fi
}

expect_exit() {
  local name="$1" expected_status="$2"
  shift 2
  DRY_RUN=1 bash "$GESTURE" "$@" >/dev/null 2>&1
  local status=$?
  if [[ $status -eq $expected_status ]]; then
    echo "ok   $name"
  else
    echo "FAIL $name: expected exit $expected_status, got $status"
    failures=$((failures + 1))
  fi
}

expect_output "long-press drag holds, moves in even steps and releases at the end" "adb shell input motionevent DOWN 100 200
pause 700ms
adb shell input motionevent MOVE 100 250
pause 20ms
adb shell input motionevent MOVE 100 300
pause 20ms
pause 150ms
adb shell input motionevent UP 100 300" drag 100 200 100 300 --hold-ms 700 --steps 2 --step-ms 20

expect_output "cancel ends with CANCEL at the end point" "adb shell input motionevent DOWN 0 0
adb shell input motionevent MOVE 50 -10
adb shell input motionevent CANCEL 50 -10" cancel 0 0 50 -10 --steps 1 --step-ms 0 --end-pause-ms 0

expect_output "hold presses and releases at the same point" "adb shell input motionevent DOWN 5 6
pause 900ms
adb shell input motionevent UP 5 6" hold 5 6 --hold-ms 900

expect_output "down holds without releasing" "adb shell input motionevent DOWN 7 8
pause 1200ms" down 7 8 --hold-ms 1200

expect_output "move only sends MOVE events" "adb shell input motionevent MOVE 10 20
adb shell input motionevent MOVE 20 40" move 0 0 20 40 --steps 2 --step-ms 0 --end-pause-ms 0

expect_output "up and lift-cancel end the touch" "adb shell input motionevent UP 3 4" up 3 4
expect_output "lift-cancel sends CANCEL" "adb shell input motionevent CANCEL 3 4" lift-cancel 3 4

expect_exit "unknown command is rejected" 2 swipe 1 2 3 4
expect_exit "missing coordinates are rejected" 2 drag 1 2 3
expect_exit "non-numeric coordinates are rejected" 2 drag 1 2 3 x
expect_exit "unknown option is rejected" 2 drag 1 2 3 4 --speed 9
expect_exit "zero steps are rejected" 2 drag 1 2 3 4 --steps 0

if [[ $failures -ne 0 ]]; then
  echo "$failures test(s) failed"
  exit 1
fi
echo "all gesture tests passed"
