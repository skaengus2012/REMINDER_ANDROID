#!/usr/bin/env bash
# Touch gestures that Maestro flows cannot express, sent with `adb shell input motionevent`.
# Needs Android 10 or later on the device.
#
# Usage:
#   gesture.sh drag X1 Y1 X2 Y2 [options]   press at (X1,Y1), hold, move to (X2,Y2), release
#   gesture.sh hold X Y [options]           press, hold, release without moving
#   gesture.sh cancel X1 Y1 X2 Y2 [options] like drag, but ends with CANCEL instead of UP
#
# Options (milliseconds unless noted):
#   --hold-ms N       time between DOWN and the first MOVE (default 0; use 600 or more for a long press)
#   --steps N         number of MOVE events between start and end (default 12)
#   --step-ms N       pause after each MOVE (default 16)
#   --end-pause-ms N  pause at the end point before UP or CANCEL (default 150)
#
# Environment:
#   ADB=path      adb binary (default: adb). Set ANDROID_SERIAL to pick a device.
#   DRY_RUN=1     print the adb commands and pauses instead of running them.
set -euo pipefail

ADB="${ADB:-adb}"
DRY_RUN="${DRY_RUN:-0}"

usage() {
  sed -n '2,19p' "$0" | sed 's/^# \{0,1\}//' >&2
  exit 2
}

send() { # ACTION X Y
  if [[ "$DRY_RUN" == "1" ]]; then
    echo "adb shell input motionevent $1 $2 $3"
  else
    "$ADB" shell input motionevent "$1" "$2" "$3"
  fi
}

pause_ms() { # N
  local ms="$1"
  [[ "$ms" -le 0 ]] && return 0
  if [[ "$DRY_RUN" == "1" ]]; then
    echo "pause ${ms}ms"
  else
    sleep "$(awk -v ms="$ms" 'BEGIN { printf "%.3f", ms / 1000 }')"
  fi
}

is_int() { [[ "$1" =~ ^-?[0-9]+$ ]]; }

[[ $# -ge 1 ]] || usage
command="$1"
shift

case "$command" in
  drag|cancel) point_count=4 ;;
  hold) point_count=2 ;;
  *) usage ;;
esac
[[ $# -ge $point_count ]] || usage
points=("${@:1:$point_count}")
shift "$point_count"
for value in "${points[@]}"; do
  is_int "$value" || { echo "gesture: '$value' is not a whole number" >&2; exit 2; }
done

hold_ms=0
steps=12
step_ms=16
end_pause_ms=150
while [[ $# -gt 0 ]]; do
  [[ $# -ge 2 ]] || usage
  is_int "$2" || { echo "gesture: '$2' is not a whole number" >&2; exit 2; }
  case "$1" in
    --hold-ms) hold_ms="$2" ;;
    --steps) steps="$2" ;;
    --step-ms) step_ms="$2" ;;
    --end-pause-ms) end_pause_ms="$2" ;;
    *) usage ;;
  esac
  shift 2
done
[[ "$steps" -ge 1 ]] || { echo "gesture: --steps must be 1 or more" >&2; exit 2; }

x1="${points[0]}"
y1="${points[1]}"
if [[ "$command" == "hold" ]]; then
  send DOWN "$x1" "$y1"
  pause_ms "$hold_ms"
  send UP "$x1" "$y1"
  exit 0
fi

x2="${points[2]}"
y2="${points[3]}"
send DOWN "$x1" "$y1"
pause_ms "$hold_ms"
for ((i = 1; i <= steps; i++)); do
  send MOVE $((x1 + (x2 - x1) * i / steps)) $((y1 + (y2 - y1) * i / steps))
  pause_ms "$step_ms"
done
pause_ms "$end_pause_ms"
if [[ "$command" == "cancel" ]]; then
  send CANCEL "$x2" "$y2"
else
  send UP "$x2" "$y2"
fi
