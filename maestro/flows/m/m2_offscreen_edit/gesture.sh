#!/usr/bin/env bash
# M2 gesture: a plan being edited that is scrolled off screen keeps editing (#950 C6).
#   1. Tap past the end of M-02's title and type `a`.
#   2. Scroll the list up until M-02 is off the top of the screen, and type `b`.
#   3. Scroll back down until M-02 is on screen again.
# The keyboard has to stay up throughout. assert.yaml checks that the title reads
# `M-02ab` and still has focus. Whether typing `b` scrolled M-02 back into view is
# printed, not checked (#950 recorded it as information).
#
# Exit status: 0 as expected, 1 the title is not there, 2 a check failed,
# 3 the screen or the keyboard state could not be read, or the list did not scroll.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"
ADB="${ADB:-adb}"

keyboard_up() { # STEP
  local status=0
  bash "$SCRIPTS/ime.sh" --expect shown >/dev/null || status=$?
  case "$status" in
    0) ;;
    1) echo "M2: the keyboard went down $1" >&2; exit 2 ;;
    *) echo "M2: could not read the keyboard state $1" >&2; exit 3 ;;
  esac
}
on_screen() { # TEXT: prints yes or no
  local status=0
  bash "$SCRIPTS/bounds.sh" --text "$1" >/dev/null 2>&1 || status=$?
  case "$status" in
    0) echo yes ;;
    1) echo no ;;
    *) echo "M2: could not read the screen" >&2; exit 3 ;;
  esac
}

status=0
bash "$SCRIPTS/tap-field.sh" --end --id edittext_title --near-text M-02 >/dev/null || status=$?
case "$status" in
  0) ;;
  1) echo "M2: no title field for M-02; was the seed added?" >&2; exit 1 ;;
  *) echo "M2: could not tap M-02's title" >&2; exit 3 ;;
esac
sleep 1.5
"$ADB" shell input text a || { echo "M2: input text failed" >&2; exit 3; }
sleep 0.5
keyboard_up "after focusing M-02"
typed="$(on_screen M-02a)"
[[ "$typed" == yes ]] || { echo "M2: typing a did not reach M-02's title" >&2; exit 2; }

# The list's upper part stays above the keyboard: swipe between 40% and 10% of its height.
list_edges="$(bash "$SCRIPTS/bounds.sh" --id recyclerview_schedule --edges)" \
  || { echo "M2: could not find the list" >&2; exit 3; }
read -r list_left list_top list_right list_bottom <<<"$list_edges"
x=$(((list_left + list_right) / 2))
upper_y=$((list_top + (list_bottom - list_top) / 10))
lower_y=$((list_top + (list_bottom - list_top) * 4 / 10))

# Assignments in the loop body: a failed read then ends the script with exit 3.
swipes=0
while :; do
  visible="$(on_screen M-02a)"
  [[ "$visible" == yes ]] || break
  [[ $swipes -lt 8 ]] || { echo "M2: M-02 still on screen after 8 swipes" >&2; exit 3; }
  "$ADB" shell input swipe "$x" "$lower_y" "$x" "$upper_y" 400 || { echo "M2: input swipe failed" >&2; exit 3; }
  swipes=$((swipes + 1))
  sleep 0.8
done
keyboard_up "after scrolling M-02 off screen"
"$ADB" shell input text b || { echo "M2: input text failed" >&2; exit 3; }
sleep 1
keyboard_up "after typing while M-02 was off screen"
back_in_view="$(on_screen M-02ab)"
echo "M2: typing while off screen scrolled M-02 back into view: $back_in_view"

swipes=0
while :; do
  visible="$(on_screen M-02ab)"
  [[ "$visible" == no ]] || break
  [[ $swipes -lt 8 ]] || { echo "M2: M-02ab not back on screen after 8 swipes" >&2; exit 2; }
  "$ADB" shell input swipe "$x" "$upper_y" "$x" "$lower_y" 400 || { echo "M2: input swipe failed" >&2; exit 3; }
  swipes=$((swipes + 1))
  sleep 0.8
done
keyboard_up "after scrolling back"
echo "M2: M-02 kept editing off screen, and the keyboard stayed up"
