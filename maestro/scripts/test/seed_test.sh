#!/usr/bin/env bash
# Tests for seed.sh against saved `am broadcast` output. Needs no device.
# Usage: bash maestro/scripts/test/seed_test.sh
set -u

TEST_DIR="$(cd "$(dirname "$0")" && pwd)"
SEED="$TEST_DIR/../seed.sh"
failures=0

expect() { # NAME EXPECTED_STATUS EXPECTED_OUTPUT ARGS...
  local name="$1" expected_status="$2" expected="$3"
  shift 3
  local actual status
  actual="$(bash "$SEED" "$@" 2>/dev/null)"
  status=$?
  if [[ $status -eq $expected_status && "$actual" == "$expected" ]]; then
    echo "ok   $name"
  else
    echo "FAIL $name: expected exit $expected_status \"$expected\", got exit $status \"$actual\""
    failures=$((failures + 1))
  fi
}

ok_tags=$'Broadcasting: Intent { act=com.nlab.reminder.debug.action.MAESTRO_SEED flg=0x400000 cmp=com.nlab.reminder.debug/com.nlab.reminder.apps.maestro.MaestroSeedReceiver (has extras) }\nBroadcast completed: result=-1, data="seeded tags 2"'
ok_many=$'Broadcasting: Intent { act=com.nlab.reminder.debug.action.MAESTRO_SEED }\nBroadcast completed: result=-1, data="seeded many 20"'
failed=$'Broadcasting: Intent { act=com.nlab.reminder.debug.action.MAESTRO_SEED }\nBroadcast completed: result=1, data="failed: tags: disk full"'
no_receiver=$'Broadcasting: Intent { act=com.nlab.reminder.debug.action.MAESTRO_SEED }\nBroadcast completed: result=0'

expect "a seeded result prints the summary" 0 "seeded tags 2" tags --result "$ok_tags"
expect "the many fixture is accepted" 0 "seeded many 20" many --result "$ok_many"
expect "a result for another fixture is a failure" 1 "" tags --result "$ok_many"
expect "a failure reported by the app is exit 1" 1 "" tags --result "$failed"
expect "no receiver in the build is could-not-seed" 3 "" tags --result "$no_receiver"
expect "output without a result line is could-not-seed" 3 "" tags --result "Error: Activity not started"
expect "an unknown fixture is rejected" 2 "" others --result "$ok_tags"
expect "a missing fixture is rejected" 2 ""
expect "an unknown option is rejected" 2 "" tags --wait 3
# adb failing is "could not seed", not "the app failed".
ADB=false expect "a failing adb is could-not-seed" 3 "" tags

if [[ $failures -ne 0 ]]; then
  echo "$failures test(s) failed"
  exit 1
fi
echo "all seed tests passed"
