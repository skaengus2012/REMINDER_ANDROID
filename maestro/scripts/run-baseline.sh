#!/usr/bin/env bash
# Runs every baseline flow and gesture scenario in order, records the device
# settings, and prints a pass/fail summary. Keeps going after a failure.
#
# Usage: run-baseline.sh [OUTPUT_DIR [maestro test options...]]
#   OUTPUT_DIR defaults to maestro/results/<timestamp>. Options, such as
#   -e SCHEDULE_LIST_IMPL=compose, go to every `maestro test` call.
# Set ANDROID_SERIAL when more than one device is connected; it is passed to adb and to
# Maestro (`--udid`).
#
# On the View list some scenarios fail because of known View defects that are not a
# baseline. They are listed below and counted as "expected failure" when they fail in the
# assertion flow (setup, seed and gesture passed); a failure anywhere else, or on the
# Compose list, is a real failure. An expected failure that passes is reported too.
# Exit status: 0 when nothing but expected failures failed, 1 otherwise.
set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
MAESTRO_DIR="$(dirname "$SCRIPT_DIR")"
FLOWS="$MAESTRO_DIR/flows"
out_dir="$MAESTRO_DIR/results/$(date +%Y%m%d-%H%M%S)"
if [[ $# -gt 0 && "$1" != -* ]]; then
  out_dir="$1"
  shift
fi
mkdir -p "$out_dir"

# Maestro does not read ANDROID_SERIAL, so pass it as --udid.
maestro_cmd=(maestro)
[[ -z "${ANDROID_SERIAL:-}" ]] || maestro_cmd+=(--udid "$ANDROID_SERIAL")

bash "$SCRIPT_DIR/env-record.sh" | tee "$out_dir/environment.txt"

# Flow files run with `maestro test`; directories are scenarios (run-scenario.sh).
targets=(
  "a/a1_add_items.yaml"
  "a/a2_undo_replay"
  "b/b1_completion_toggle.yaml"
  "d/d1_group_sticky_headers.yaml"
  "i/i1_selection_mode.yaml"
  "i/i2_tap_select.yaml"
  "i/i3_drag_select"
  "j/j2_drag_edited_row"
  "j/j3_drag_other_row"
  "h/h2_tag_confirm"
  "h/h3_tag_backspace"
  "h/h4_type_over_tag"
  "h/h5_timing_prefix"
  "h/h6_prefix_refresh"
  "m/m2_offscreen_edit"
  "m/m3_focus_move"
)

# Scenario name and the defect it hits on the View list.
expected_view_failures=(
  "h2_tag_confirm #1018"
)
impl=view
for arg in "$@"; do
  [[ "$arg" != *SCHEDULE_LIST_IMPL=compose* ]] || impl=compose
done
expected_defect() { # NAME: prints the defect when NAME is expected to fail on this list
  [[ "$impl" == view ]] || return 1
  local entry
  for entry in "${expected_view_failures[@]}"; do
    if [[ "${entry%% *}" == "$1" ]]; then
      echo "${entry#* }"
      return 0
    fi
  done
  return 1
}

passed=()
failed=()
expected=()
unexpected_passes=()
for target in "${targets[@]}"; do
  name="$(basename "${target%.yaml}")"
  echo
  echo "### $name"
  if [[ -d "$FLOWS/$target" ]]; then
    DEBUG_DIR="$out_dir/$name" bash "$SCRIPT_DIR/run-scenario.sh" "$FLOWS/$target" "$@" >"$out_dir/$name.log" 2>&1
  else
    "${maestro_cmd[@]}" test --debug-output "$out_dir/$name" "$@" "$FLOWS/$target" >"$out_dir/$name.log" 2>&1
  fi
  status=$?
  defect=""
  defect="$(expected_defect "$name")" || defect=""
  if [[ $status -eq 0 ]]; then
    passed+=("$name")
    if [[ -n "$defect" ]]; then
      unexpected_passes+=("$name")
      echo "pass, but expected to fail on the View list ($defect): check whether $defect is fixed"
    else
      echo "pass"
    fi
  elif [[ -n "$defect" ]] && grep -q "^==> .*/assert\.yaml" "$out_dir/$name.log"; then
    # run-scenario.sh prints "==> ... assert.yaml" only after setup, seed and gesture passed.
    expected+=("$name")
    echo "expected failure ($defect) in the assertion flow (see $out_dir/$name.log)"
  else
    failed+=("$name")
    echo "FAIL (see $out_dir/$name.log)"
  fi
done

echo
echo "passed: ${#passed[@]}  expected failures: ${#expected[@]}  failed: ${#failed[@]}"
if [[ ${#expected[@]} -gt 0 ]]; then
  for name in "${expected[@]}"; do echo "  expected failure: $name ($(expected_defect "$name"))"; done
fi
if [[ ${#unexpected_passes[@]} -gt 0 ]]; then
  for name in "${unexpected_passes[@]}"; do echo "  passed though expected to fail: $name"; done
fi
# Empty arrays are not expanded under `set -u` in bash 3.2 (macOS), so check the count first.
if [[ ${#failed[@]} -eq 0 ]]; then
  exit 0
fi
for name in "${failed[@]}"; do echo "  failed: $name"; done
exit 1
