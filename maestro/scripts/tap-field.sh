#!/usr/bin/env bash
# Taps a text field at the start of its first line or past the end of its last line.
#
# Usage:
#   tap-field.sh (--start | --end) --id NAME --near-text TEXT [--inset PX] [--dump FILE] [--timeout-ms N]
#
#   --start           INSET px in from the left, on the first line: on the timing prefix of a
#                     details field, or on the first characters of any other field
#   --end             INSET px in from the right, on the last line: past the end of the text,
#                     so the cursor goes to the end without touching a tag
#   --inset PX        how far in from the side (default 12)
#   --id NAME         the field's View id name or Compose test tag (edittext_detail, ...)
#   --near-text TEXT  the row that holds this text (the plan title)
#   --timeout-ms N    keep looking for the field this long, for rows that are still being
#                     added (default 5000)
#   --dump FILE       read this uiautomator dump instead of the device (for tests)
#
# Prints "x y" of the tap. A line is taken as at most 60 px high (half of that from the edge).
# Exit status: 0 tapped, 1 the field was not found, 2 bad usage, 3 the screen could not be read
# or the tap failed.
#
# Environment:
#   ADB=path   adb binary (default: adb). Set ANDROID_SERIAL to pick a device.
#   DRY_RUN=1  print the tap without sending it.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ADB="${ADB:-adb}"
DRY_RUN="${DRY_RUN:-0}"
where=""
element_id=""
near_text=""
dump_args=()
timeout_ms=5000
inset=12

usage() {
  sed -n '/^set -euo pipefail/q;2,$p' "$0" | sed 's/^# \{0,1\}//' >&2
  exit 2
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --start) where=start; shift ;;
    --end) where=end; shift ;;
    --id) [[ $# -ge 2 ]] || usage; element_id="$2"; shift 2 ;;
    --near-text) [[ $# -ge 2 ]] || usage; near_text="$2"; shift 2 ;;
    --dump) [[ $# -ge 2 ]] || usage; dump_args=(--dump "$2"); shift 2 ;;
    --timeout-ms) [[ $# -ge 2 && "$2" =~ ^[0-9]+$ ]] || usage; timeout_ms="$2"; shift 2 ;;
    --inset) [[ $# -ge 2 && "$2" =~ ^[0-9]+$ ]] || usage; inset="$2"; shift 2 ;;
    *) usage ;;
  esac
done
[[ -n "$where" && -n "$element_id" && -n "$near_text" ]] || usage

waited_ms=0
while :; do
  status=0
  # ${arr[@]+...}: an empty array is unset under `set -u` in bash 3.2 (macOS).
  edges="$(bash "$SCRIPT_DIR/bounds.sh" ${dump_args[@]+"${dump_args[@]}"} \
    --id "$element_id" --near-text "$near_text" --edges 2>/dev/null)" || status=$?
  [[ $status -eq 0 ]] && break
  if [[ $status -ne 1 || $waited_ms -ge $timeout_ms || ${#dump_args[@]} -gt 0 ]]; then
    echo "tap-field: no $element_id in the row of $near_text" >&2
    [[ $status -eq 1 ]] && exit 1
    exit 3
  fi
  sleep 0.5
  waited_ms=$((waited_ms + 500))
done

read -r left top right bottom <<<"$edges"
half_line=$(((bottom - top) / 2))
[[ $half_line -le 30 ]] || half_line=30
if [[ "$where" == start ]]; then
  x=$((left + inset))
  y=$((top + half_line))
else
  x=$((right - inset))
  y=$((bottom - half_line))
fi

echo "$x $y"
if [[ "$DRY_RUN" != "1" ]]; then
  "$ADB" shell input tap "$x" "$y" || { echo "tap-field: adb shell input tap failed" >&2; exit 3; }
fi
