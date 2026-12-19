#!/usr/bin/env bash
# Touch gestures that Maestro flows cannot express, sent with `adb shell input motionevent`.
# Needs Android 12 or later on the device: `input motionevent` takes CANCEL from Android 12.
#
# Whole gestures:
#   gesture.sh drag X1 Y1 X2 Y2 [options]   press at (X1,Y1), hold, move to (X2,Y2), release
#   gesture.sh cancel X1 Y1 X2 Y2 [options] like drag, but ends with CANCEL instead of UP
#   gesture.sh hold X Y [options]           press, hold, release without moving
# Parts, for checking the screen while the finger is still down:
#   gesture.sh down X Y [--hold-ms N]        press and hold, without releasing
#   gesture.sh move X1 Y1 X2 Y2 [--steps N] [--step-ms N] [--end-pause-ms N]
#   gesture.sh up X Y | gesture.sh lift-cancel X Y
#
# Options (milliseconds unless noted):
#   --hold-ms N       pause after DOWN (default 0; a long press needs more than the
#                     device's long_press_timeout, see env-record.sh)
#   --steps N         number of MOVE events between start and end (default 12)
#   --step-ms N       extra pause after each MOVE (default 16)
#   --end-pause-ms N  pause at the end point before UP or CANCEL (default 150)
#
# Each event is a separate `adb shell` call, which itself takes a few hundred
# milliseconds on most devices, so real timings are longer than the pauses given.
#
# Environment:
#   ADB=path   adb binary (default: adb). Set ANDROID_SERIAL to pick a device.
#   DRY_RUN=1  print the adb commands and pauses instead of running them.
set -euo pipefail

ADB="${ADB:-adb}"
DRY_RUN="${DRY_RUN:-0}"

usage() {
  sed -n '/^set -euo pipefail/q;2,$p' "$0" | sed 's/^# \{0,1\}//' >&2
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
  drag|cancel|move) point_count=4 ;;
  hold|down|up|lift-cancel) point_count=2 ;;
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

move_between() { # X1 Y1 X2 Y2
  local i
  for ((i = 1; i <= steps; i++)); do
    send MOVE $(($1 + ($3 - $1) * i / steps)) $(($2 + ($4 - $2) * i / steps))
    pause_ms "$step_ms"
  done
  pause_ms "$end_pause_ms"
}

x1="${points[0]}"
y1="${points[1]}"
case "$command" in
  down)
    send DOWN "$x1" "$y1"
    pause_ms "$hold_ms"
    ;;
  up) send UP "$x1" "$y1" ;;
  lift-cancel) send CANCEL "$x1" "$y1" ;;
  hold)
    send DOWN "$x1" "$y1"
    pause_ms "$hold_ms"
    send UP "$x1" "$y1"
    ;;
  move) move_between "$x1" "$y1" "${points[2]}" "${points[3]}" ;;
  drag|cancel)
    send DOWN "$x1" "$y1"
    pause_ms "$hold_ms"
    move_between "$x1" "$y1" "${points[2]}" "${points[3]}"
    if [[ "$command" == "cancel" ]]; then
      send CANCEL "${points[2]}" "${points[3]}"
    else
      send UP "${points[2]}" "${points[3]}"
    fi
    ;;
esac
