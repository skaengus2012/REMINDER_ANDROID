#!/usr/bin/env bash
# J2 gesture: long-press the text of J2-1's title, which is being edited, and
# drop it in the lower part of J2-2's row, so J2-1 lands below J2-2.
#
# The press starts on the title text, not on the complete button: J2 checks that
# a long press on the text of the field being edited starts a drag (J4). While
# the finger is still down it checks that the list reordered (J2-2 moved up,
# with J2-1 below it), that the keyboard went down and that the press did not
# also select text (J4: no selection handles or toolbar). After the drop it
# checks the keyboard and the selection again. assert.yaml checks that no field
# kept focus.
#
# Exit status: 0 as expected, 1 not reordered, 2 keyboard not as expected,
# 3 the screen, the keyboard state or the windows could not be read,
# 4 the keyboard was not up before the press, 5 the press also selected text.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"
ADB="${ADB:-adb}"

# Hold longer than the device's long-press delay (Accessibility > Touch and hold delay).
long_press_ms="$("$ADB" shell settings get secure long_press_timeout | tr -d '\r')" || long_press_ms=""
[[ "$long_press_ms" =~ ^[0-9]+$ ]] || long_press_ms=400
hold_ms=$((long_press_ms + 400))

# Reads the screen before the press; a failed read is exit 3, not "not reordered".
read_screen() {
  bash "$SCRIPTS/bounds.sh" "$@" || { echo "J2: could not read the screen before the press" >&2; exit 3; }
}

ime_status=0
bash "$SCRIPTS/ime.sh" --expect shown >/dev/null || ime_status=$?
case "$ime_status" in
  0) ;;
  1)
    echo "J2: the keyboard was not up before the press, so J2-1 was not being edited" >&2
    exit 4
    ;;
  *)
    echo "J2: could not read the keyboard state before the press" >&2
    exit 3
    ;;
esac

# On the text itself: the title field is as wide as the row, but its text starts at the left.
title_edges="$(read_screen --id edittext_title --near-text J2-1 --edges)" || exit 3
read -r title_left _ _ _ <<<"$title_edges"
title_center="$(read_screen --id edittext_title --near-text J2-1)" || exit 3
read -r _ start_y <<<"$title_center"
start_x=$((title_left + 20))
target_edges="$(read_screen --id layout_content --near-text J2-2 --edges)" || exit 3
read -r _ target_top _ target_bottom <<<"$target_edges"
before_center="$(read_screen --text J2-2)" || exit 3
read -r _ before_j2_2_y <<<"$before_center"
target_y=$((target_bottom - (target_bottom - target_top) / 5))

bash "$SCRIPTS/gesture.sh" down "$start_x" "$start_y" --hold-ms "$hold_ms"
# Never leave the finger down if a step below fails.
trap 'bash "$SCRIPTS/gesture.sh" lift-cancel "$start_x" "$target_y" >/dev/null 2>&1 || true' EXIT
bash "$SCRIPTS/gesture.sh" move "$start_x" "$start_y" "$start_x" "$target_y" \
  --steps 20 --step-ms 30 --end-pause-ms 400

# While the finger is still down: did J2-2 move up, with the dragged J2-1 below it?
moved=unknown
if j2_2_line="$(bash "$SCRIPTS/bounds.sh" --text J2-2 2>/dev/null)" \
  && j2_1_lines="$(bash "$SCRIPTS/bounds.sh" --text J2-1 --all 2>/dev/null)"; then
  j2_2_y="${j2_2_line#* }"
  moved=no
  if [[ "$j2_2_y" -lt "$before_j2_2_y" ]]; then
    while read -r _ y; do
      if [[ "$y" -gt "$j2_2_y" ]]; then moved=yes; fi
    done <<<"$j2_1_lines"
  fi
fi
keyboard_during="$(bash "$SCRIPTS/ime.sh" 2>/dev/null || echo unknown)"
popups_during="$(bash "$SCRIPTS/popups.sh" 2>/dev/null || echo unknown)"

bash "$SCRIPTS/gesture.sh" up "$start_x" "$target_y"
trap - EXIT
# Let the drop and any keyboard animation settle.
sleep 1.5
keyboard_after="$(bash "$SCRIPTS/ime.sh" 2>/dev/null || echo unknown)"
popups_after="$(bash "$SCRIPTS/popups.sh" 2>/dev/null || echo unknown)"

case "$moved" in
  yes) ;;
  no)
    echo "J2: the list did not reorder J2-1 below J2-2, so the drag did not start or fell short" >&2
    exit 1
    ;;
  *)
    echo "J2: could not read the screen during the drag, so the drop is unconfirmed" >&2
    exit 3
    ;;
esac
if [[ "$keyboard_during" != hidden || "$keyboard_after" != hidden ]]; then
  echo "J2: the keyboard was $keyboard_during during the drag and $keyboard_after after the drop; expected hidden for both" >&2
  exit 2
fi
if [[ "$popups_during" == unknown || "$popups_after" == unknown ]]; then
  echo "J2: could not read the windows, so text selection is unconfirmed" >&2
  exit 3
fi
if [[ "$popups_during" -ne 0 || "$popups_after" -ne 0 ]]; then
  echo "J2: the press also selected text: $popups_during popup window(s) during the drag and $popups_after after the drop" >&2
  exit 5
fi
echo "J2: J2-1 was dragged below J2-2 without selecting text; the keyboard went down during the drag and stayed down"
