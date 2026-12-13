#!/usr/bin/env bash
# Runs one gesture scenario: setup flow, then the scenario's gesture script,
# then the assertion flow. Stops at the first step that fails.
#
# Usage: run-scenario.sh SCENARIO_DIR [maestro test options...]
#
# SCENARIO_DIR holds setup.yaml, gesture.sh and assert.yaml.
# Extra options (for example --format junit --output out.xml) go to both
# `maestro test` calls. Set DRY_RUN=1 to print the steps without running them.
set -euo pipefail

DRY_RUN="${DRY_RUN:-0}"
[[ $# -ge 1 ]] || { sed -n '2,10p' "$0" | sed 's/^# \{0,1\}//' >&2; exit 2; }
scenario_dir="${1%/}"
shift

for file in setup.yaml gesture.sh assert.yaml; do
  [[ -f "$scenario_dir/$file" ]] || { echo "run-scenario: $scenario_dir/$file is missing" >&2; exit 2; }
done

run() {
  echo "==> $*"
  [[ "$DRY_RUN" == "1" ]] || "$@"
}

run maestro test "$@" "$scenario_dir/setup.yaml"
run bash "$scenario_dir/gesture.sh"
run maestro test "$@" "$scenario_dir/assert.yaml"
