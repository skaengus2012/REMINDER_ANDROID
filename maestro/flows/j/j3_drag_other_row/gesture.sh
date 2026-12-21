#!/usr/bin/env bash
# J3 gesture: while J3-1's title is being edited, long-press the text of J3-2's
# title and drop it in the upper part of J3-1's row, so J3-2 lands above J3-1.
#
# While the finger is still down it checks that the list reordered (J3-1 moved
# down, with J3-2 above it), that J3-1's title kept focus and that the keyboard
# stayed up. After the drop it checks that the keyboard is still up.
# assert.yaml checks that J3-1 kept focus after the drop.
#
# Exit status: 0 as expected, 1 not reordered, 2 keyboard or focus not as expected,
# 3 the screen or the keyboard state could not be read, 4 the keyboard was not up before the press.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"
ADB="${ADB:-adb}"

# Hold longer than the device's long-press delay (Accessibility > Touch and hold delay).
long_press_ms="$("$ADB" shell settings get secure long_press_timeout | tr -d '\r')" || long_press_ms=""
[[ "$long_press_ms" =~ ^[0-9]+$ ]] || long_press_ms=400
hold_ms=$((long_press_ms + 400))

# Reads the screen before the press; a failed read is exit 3, not "not reordered".
read_screen() {
  bash "$SCRIPTS/bounds.sh" "$@" || { echo "J3: could not read the screen before the press" >&2; exit 3; }
}

ime_status=0
bash "$SCRIPTS/ime.sh" --expect shown >/dev/null || ime_status=$?
case "$ime_status" in
  0) ;;
  1)
    echo "J3: the keyboard was not up before the press, so J3-1 was not being edited" >&2
    exit 4
    ;;
  *)
    echo "J3: could not read the keyboard state before the press" >&2
    exit 3
    ;;
esac

# On the text itself: the title field is as wide as the row, but its text starts at the left.
title_edges="$(read_screen --id edittext_title --near-text J3-2 --edges)" || exit 3
read -r title_left _ _ _ <<<"$title_edges"
title_center="$(read_screen --id edittext_title --near-text J3-2)" || exit 3
read -r _ start_y <<<"$title_center"
start_x=$((title_left + 20))
target_edges="$(read_screen --id layout_content --near-text J3-1 --edges)" || exit 3
read -r _ target_top _ target_bottom <<<"$target_edges"
before_center="$(read_screen --text J3-1)" || exit 3
read -r _ before_j3_1_y <<<"$before_center"
target_y=$((target_top + (target_bottom - target_top) / 5))

bash "$SCRIPTS/gesture.sh" down "$start_x" "$start_y" --hold-ms "$hold_ms"
# Never leave the finger down if a step below fails.
trap 'bash "$SCRIPTS/gesture.sh" lift-cancel "$start_x" "$target_y" >/dev/null 2>&1 || true' EXIT
bash "$SCRIPTS/gesture.sh" move "$start_x" "$start_y" "$start_x" "$target_y" \
  --steps 20 --step-ms 30 --end-pause-ms 400

# While the finger is still down: did J3-1 move down, with the dragged J3-2 above it?
moved=unknown
if j3_1_line="$(bash "$SCRIPTS/bounds.sh" --text J3-1 2>/dev/null)" \
  && j3_2_lines="$(bash "$SCRIPTS/bounds.sh" --text J3-2 --all 2>/dev/null)"; then
  j3_1_y="${j3_1_line#* }"
  moved=no
  if [[ "$j3_1_y" -gt "$before_j3_1_y" ]]; then
    while read -r _ y; do
      if [[ "$y" -lt "$j3_1_y" ]]; then moved=yes; fi
    done <<<"$j3_2_lines"
  fi
fi
# The keyboard stays up even if focus moves to the dragged J3-2, so check focus itself.
focus_status=0
bash "$SCRIPTS/bounds.sh" --id edittext_title --near-text J3-1 --focused >/dev/null 2>&1 || focus_status=$?
case "$focus_status" in
  0) focus_during=kept ;;
  1) focus_during=lost ;;
  *) focus_during=unknown ;;
esac
keyboard_during="$(bash "$SCRIPTS/ime.sh" 2>/dev/null || echo unknown)"

bash "$SCRIPTS/gesture.sh" up "$start_x" "$target_y"
trap - EXIT
# Let the drop and any keyboard animation settle.
sleep 1.5
keyboard_after="$(bash "$SCRIPTS/ime.sh" 2>/dev/null || echo unknown)"

case "$moved" in
  yes) ;;
  no)
    echo "J3: the list did not reorder J3-2 above J3-1, so the drag did not start or fell short" >&2
    exit 1
    ;;
  *)
    echo "J3: could not read the screen during the drag, so the drop is unconfirmed" >&2
    exit 3
    ;;
esac
case "$focus_during" in
  kept) ;;
  lost)
    echo "J3: J3-1's title lost focus during the drag" >&2
    exit 2
    ;;
  *)
    echo "J3: could not read the screen during the drag, so focus is unconfirmed" >&2
    exit 3
    ;;
esac
if [[ "$keyboard_during" != shown || "$keyboard_after" != shown ]]; then
  echo "J3: the keyboard was $keyboard_during during the drag and $keyboard_after after the drop; expected shown for both" >&2
  exit 2
fi
echo "J3: J3-2 was dragged above J3-1; J3-1 kept focus during the drag and the keyboard stayed up during the drag and after the drop"
