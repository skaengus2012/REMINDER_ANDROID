#!/usr/bin/env bash
# A2 gesture: long-press A2-2 and drop it in the lower part of the completed
# plan A2-1's row, so A2-2 lands below a completed plan.
#
# The press starts on A2-2's complete button so the title field does not start
# text selection; ItemTouchHelper's long press starts the drag before the button
# takes a tap. Before releasing, it checks that A2-2 really moved below A2-1,
# because the assertion flow alone cannot tell "restored" from "never moved".
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"
ADB="${ADB:-adb}"

# Hold longer than the device's long-press delay (Accessibility > Touch and hold delay).
long_press_ms="$("$ADB" shell settings get secure long_press_timeout | tr -d '\r')"
[[ "$long_press_ms" =~ ^[0-9]+$ ]] || long_press_ms=400
hold_ms=$((long_press_ms + 400))

read -r start_x start_y < <(bash "$SCRIPTS/bounds.sh" --id button_complete --near-text A2-2)
read -r _ target_top _ target_bottom < <(bash "$SCRIPTS/bounds.sh" --id layout_content --near-text A2-1 --edges)
target_y=$((target_bottom - (target_bottom - target_top) / 5))

bash "$SCRIPTS/gesture.sh" down "$start_x" "$start_y" --hold-ms "$hold_ms"
bash "$SCRIPTS/gesture.sh" move "$start_x" "$start_y" "$start_x" "$target_y" \
  --steps 20 --step-ms 30 --end-pause-ms 400

# While the finger is still down: is any A2-2 below A2-1?
moved=unknown
if a2_1_line="$(bash "$SCRIPTS/bounds.sh" --text A2-1 2>/dev/null)" \
  && a2_2_lines="$(bash "$SCRIPTS/bounds.sh" --text A2-2 --all 2>/dev/null)"; then
  a2_1_y="${a2_1_line#* }"
  moved=no
  while read -r _ y; do
    [[ "$y" -gt "$a2_1_y" ]] && moved=yes
  done <<<"$a2_2_lines"
fi

bash "$SCRIPTS/gesture.sh" up "$start_x" "$target_y"

case "$moved" in
  yes) echo "A2: A2-2 was below A2-1 before release" ;;
  no)
    echo "A2: A2-2 did not move below A2-1, so the drag did not start or fell short" >&2
    exit 1
    ;;
  *) echo "A2: could not read the screen during the drag; check the recording" >&2 ;;
esac
