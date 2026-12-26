#!/usr/bin/env bash
# Prints where an element is on the device screen, from a uiautomator dump.
#
# Usage:
#   bounds.sh [--dump FILE] (--id NAME | --text TEXT) [--near-text TEXT] [--focused] [--index N]
#             [--edges | --all | --print-text]
#
#   --id NAME         View resource id name (button_complete) or Compose test tag
#   --text TEXT       exact text of the element
#   --near-text TEXT  keep only elements in the row that holds this text: the closest
#                     ancestor-or-self holding it, if it holds no other element with the
#                     same id (picks a list row, in the View and the flat Compose list)
#   --focused         keep only the element that has input focus
#   --index N         0-based index among the matches, in hierarchy order (default 0)
#   --edges           print "left top right bottom" instead of the center "x y"
#   --all             print the center of every match, one per line
#   --dump FILE       read this dump instead of taking a new one from the device
#
# Without --dump it runs `uiautomator dump` on the device selected by adb
# (set ANDROID_SERIAL when more than one is connected), retrying a few times
# while the screen is still animating. Needs python3.
#
# Exit status: 0 found, 1 no element matches, 2 bad usage, 3 the dump could not be taken or read.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ADB="${ADB:-adb}"
DEVICE_FILE=/sdcard/maestro_window_dump.xml

for arg in "$@"; do
  if [[ "$arg" == "--dump" ]]; then
    exec python3 "$SCRIPT_DIR/bounds.py" "$@"
  fi
done

dump_file="$(mktemp "${TMPDIR:-/tmp}/maestro-bounds.XXXXXX")"
trap 'rm -f "$dump_file"' EXIT

dumped=false
for attempt in 1 2 3; do
  "$ADB" shell rm -f "$DEVICE_FILE" >/dev/null 2>&1 || true
  message="$("$ADB" shell uiautomator dump "$DEVICE_FILE" 2>&1 || true)"
  if [[ "$message" == *"dumped to"* ]]; then
    "$ADB" exec-out cat "$DEVICE_FILE" >"$dump_file" || true
    if [[ -s "$dump_file" ]]; then
      dumped=true
      break
    fi
  fi
  sleep 0.5
done
"$ADB" shell rm -f "$DEVICE_FILE" >/dev/null 2>&1 || true

if ! $dumped; then
  echo "bounds: uiautomator dump failed after 3 tries: ${message:-no output}" >&2
  exit 3
fi
python3 "$SCRIPT_DIR/bounds.py" --dump "$dump_file" "$@"
