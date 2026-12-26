#!/usr/bin/env bash
# Runs one scenario: setup flow, then the seed (when the scenario has one), then the
# scenario's gesture script (when it has one), then the assertion flow. Stops at the
# first step that fails.
#
# Usage: run-scenario.sh SCENARIO_DIR [maestro test options...]
#
# SCENARIO_DIR holds setup.yaml and assert.yaml, and at least one of:
#   seed        one line naming a seed.sh fixture (tags, many), added after setup.yaml
#               has cleared the app data and opened the list
#   gesture.sh  raw touch, key and device steps that Maestro cannot do
# Extra options (for example -e SCHEDULE_LIST_IMPL=compose) go to both `maestro test` calls.
# Environment:
#   ANDROID_SERIAL  device to use, passed to adb and to Maestro (`--udid`), so every step
#                   runs on the same device when more than one is connected.
#   DEBUG_DIR=path  keep Maestro's debug output in path/setup and path/assert.
#   DRY_RUN=1       print the steps without running them.
set -euo pipefail

DRY_RUN="${DRY_RUN:-0}"
[[ $# -ge 1 ]] || { sed -n '/^set -euo pipefail/q;2,$p' "$0" | sed 's/^# \{0,1\}//' >&2; exit 2; }
scenario_dir="${1%/}"
shift

for file in setup.yaml assert.yaml; do
  [[ -f "$scenario_dir/$file" ]] || { echo "run-scenario: $scenario_dir/$file is missing" >&2; exit 2; }
done
if [[ ! -f "$scenario_dir/seed" && ! -f "$scenario_dir/gesture.sh" ]]; then
  echo "run-scenario: $scenario_dir needs a seed file or gesture.sh" >&2
  exit 2
fi
fixture=""
if [[ -f "$scenario_dir/seed" ]]; then
  fixture="$(tr -d '[:space:]' <"$scenario_dir/seed")"
  [[ -n "$fixture" ]] || { echo "run-scenario: $scenario_dir/seed is empty" >&2; exit 2; }
fi
SCRIPTS_DIR="$(cd "$(dirname "$0")" && pwd)"

run() {
  echo "==> $*"
  [[ "$DRY_RUN" == "1" ]] || "$@"
}

# Maestro does not read ANDROID_SERIAL, so pass it as --udid.
maestro_cmd=(maestro)
[[ -z "${ANDROID_SERIAL:-}" ]] || maestro_cmd+=(--udid "$ANDROID_SERIAL")

maestro_test() { # PART FLOW [options...]
  local part="$1" flow="$2"
  shift 2
  if [[ -n "${DEBUG_DIR:-}" ]]; then
    run "${maestro_cmd[@]}" test --debug-output "$DEBUG_DIR/$part" "$@" "$flow"
  else
    run "${maestro_cmd[@]}" test "$@" "$flow"
  fi
}

maestro_test setup "$scenario_dir/setup.yaml" "$@"
[[ -z "$fixture" ]] || run bash "$SCRIPTS_DIR/seed.sh" "$fixture"
[[ ! -f "$scenario_dir/gesture.sh" ]] || run bash "$scenario_dir/gesture.sh"
maestro_test assert "$scenario_dir/assert.yaml" "$@"
