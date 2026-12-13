#!/usr/bin/env bash
# Prints where an element is on the device screen, from a uiautomator dump.
#
# Usage:
#   bounds.sh [--dump FILE] (--id NAME | --text TEXT) [--near-text TEXT] [--index N] [--edges]
#
#   --id NAME         View resource id name (button_complete) or Compose test tag
#   --text TEXT       exact text of the element
#   --near-text TEXT  keep only elements whose parent holds this text (picks a list row)
#   --index N         0-based index among the matches, in hierarchy order (default 0)
#   --edges           print "left top right bottom" instead of the center "x y"
#   --dump FILE       read this dump instead of taking a new one from the device
#
# Without --dump it runs `uiautomator dump` on the device selected by adb
# (set ANDROID_SERIAL when more than one is connected). Needs python3.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ADB="${ADB:-adb}"

has_dump=false
for arg in "$@"; do
  [[ "$arg" == "--dump" ]] && has_dump=true
done

if $has_dump; then
  exec python3 "$SCRIPT_DIR/bounds.py" "$@"
fi

dump_file="$(mktemp "${TMPDIR:-/tmp}/maestro-bounds.XXXXXX")"
trap 'rm -f "$dump_file"' EXIT
"$ADB" shell uiautomator dump /sdcard/maestro_window_dump.xml >/dev/null
"$ADB" exec-out cat /sdcard/maestro_window_dump.xml >"$dump_file"
"$ADB" shell rm -f /sdcard/maestro_window_dump.xml >/dev/null
python3 "$SCRIPT_DIR/bounds.py" --dump "$dump_file" "$@"
