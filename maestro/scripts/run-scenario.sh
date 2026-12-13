#!/usr/bin/env bash
# Runs one gesture scenario: setup flow, then the scenario's gesture script,
# then the assertion flow. Stops at the first step that fails.
#
# Usage: run-scenario.sh SCENARIO_DIR [maestro test options...]
#
# SCENARIO_DIR holds setup.yaml, gesture.sh and assert.yaml.
# Extra options (for example -e SCHEDULE_LIST_IMPL=compose) go to both `maestro test` calls.
# Environment:
#   DEBUG_DIR=path  keep Maestro's debug output in path/setup and path/assert.
#   DRY_RUN=1       print the steps without running them.
set -euo pipefail

DRY_RUN="${DRY_RUN:-0}"
[[ $# -ge 1 ]] || { sed -n '/^set -euo pipefail/q;2,$p' "$0" | sed 's/^# \{0,1\}//' >&2; exit 2; }
scenario_dir="${1%/}"
shift

for file in setup.yaml gesture.sh assert.yaml; do
  [[ -f "$scenario_dir/$file" ]] || { echo "run-scenario: $scenario_dir/$file is missing" >&2; exit 2; }
done

run() {
  echo "==> $*"
  [[ "$DRY_RUN" == "1" ]] || "$@"
}

maestro_test() { # PART FLOW [options...]
  local part="$1" flow="$2"
  shift 2
  if [[ -n "${DEBUG_DIR:-}" ]]; then
    run maestro test --debug-output "$DEBUG_DIR/$part" "$@" "$flow"
  else
    run maestro test "$@" "$flow"
  fi
}

maestro_test setup "$scenario_dir/setup.yaml" "$@"
run bash "$scenario_dir/gesture.sh"
maestro_test assert "$scenario_dir/assert.yaml" "$@"
