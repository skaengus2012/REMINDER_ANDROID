#!/usr/bin/env bash
# Prints whether the soft keyboard is shown, from `dumpsys input_method`.
#
# Usage:
#   ime.sh [--dump FILE] [--expect shown|hidden]
#
#   --dump FILE       read this dumpsys output instead of taking it from the device
#   --expect STATE    also check the state: exit 1 when it differs
#
# Prints "shown" or "hidden" (the system's mInputShown flag). On a Pixel 6 (Android 17)
# it matched the IME window itself (mImeWindowVis, and mImeShowing in `dumpsys window`)
# at rest and in the middle of the J2 and J3 drags.
# Exit status: 0 ok, 1 not the expected state, 2 bad usage, 3 the state could not be read.
#
# Environment:
#   ADB=path   adb binary (default: adb). Set ANDROID_SERIAL to pick a device.
set -euo pipefail

ADB="${ADB:-adb}"
dump_file=""
expected=""

usage() {
  sed -n '/^set -euo pipefail/q;2,$p' "$0" | sed 's/^# \{0,1\}//' >&2
  exit 2
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dump) [[ $# -ge 2 ]] || usage; dump_file="$2"; shift 2 ;;
    --expect) [[ $# -ge 2 ]] || usage; expected="$2"; shift 2 ;;
    *) usage ;;
  esac
done
case "$expected" in
  "" | shown | hidden) ;;
  *) usage ;;
esac

if [[ -n "$dump_file" ]]; then
  [[ -f "$dump_file" ]] || { echo "ime: $dump_file not found" >&2; exit 2; }
  dump="$(cat "$dump_file")"
elif ! dump="$("$ADB" shell dumpsys input_method | tr -d '\r')"; then
  echo "ime: adb shell dumpsys input_method failed" >&2
  exit 3
fi

flag="$(grep -m1 -oE 'mInputShown=(true|false)' <<<"$dump" || true)"
case "$flag" in
  mInputShown=true) state=shown ;;
  mInputShown=false) state=hidden ;;
  *) echo "ime: no mInputShown in the dumpsys output" >&2; exit 3 ;;
esac

echo "$state"
if [[ -n "$expected" && "$state" != "$expected" ]]; then
  exit 1
fi
