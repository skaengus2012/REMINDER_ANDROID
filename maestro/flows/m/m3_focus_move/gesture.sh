#!/usr/bin/env bash
# M3 gesture: while M3-1's title is being edited, tapping the title of M3-2, which
# is visible above the keyboard, moves focus there without scrolling the list and
# without the keyboard going down (#950 C10, step 3).
# The keyboard is read 5 times over about 2 s after the tap; a short drop between
# two reads can be missed, so the recording is the final check (method M + R).
# Moving focus from title to note with the keyboard's Next key (#950 C10, step 2) is
# checked by hand: the title is a multi-line field, so a key event from adb types a
# line break instead of Next.
#
# Exit status: 0 as expected, 2 a check failed, 3 the screen or the keyboard state
# could not be read, 4 the keyboard was not up before the tap.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"

status=0
bash "$SCRIPTS/ime.sh" --expect shown >/dev/null || status=$?
case "$status" in
  0) ;;
  1) echo "M3: the keyboard was not up before the tap, so M3-1 was not being edited" >&2; exit 4 ;;
  *) echo "M3: could not read the keyboard state before the tap" >&2; exit 3 ;;
esac
# A scroll moves every row, so check the top row, M3-1. M3-2 may move without a scroll: the
# View hides the empty note line ("메모 추가") of the row that loses focus, so M3-2 moves up
# by that line's height (57 px on a Pixel 6). It has to stay right below M3-1, not move apart.
# Centres are not used: the info button follows focus and changes the titles' widths.
row_edges() { # TITLE: prints "top bottom"
  local edges left top right bottom
  edges="$(bash "$SCRIPTS/bounds.sh" --id layout_content --near-text "$1" --edges)" \
    || { echo "M3: could not read the screen" >&2; exit 3; }
  read -r left top right bottom <<<"$edges"
  echo "$top $bottom"
}
edges_1="$(row_edges M3-1)"; read -r before_1 before_1_bottom <<<"$edges_1"
edges_2="$(row_edges M3-2)"; read -r before_2 _ <<<"$edges_2"
before_gap=$((before_2 - before_1_bottom))

status=0
bash "$SCRIPTS/tap-field.sh" --end --id edittext_title --near-text M3-2 >/dev/null || status=$?
case "$status" in
  0) ;;
  1) echo "M3: no title field for M3-2" >&2; exit 2 ;;
  *) echo "M3: could not tap M3-2's title" >&2; exit 3 ;;
esac
dropped=no
for _ in 1 2 3 4 5; do
  state="$(bash "$SCRIPTS/ime.sh" 2>/dev/null)" || { echo "M3: could not read the keyboard state" >&2; exit 3; }
  [[ "$state" == shown ]] || dropped=yes
done
sleep 0.5

edges_1="$(row_edges M3-1)"; read -r after_1 after_1_bottom <<<"$edges_1"
edges_2="$(row_edges M3-2)"; read -r after_2 _ <<<"$edges_2"
after_gap=$((after_2 - after_1_bottom))
focus_status=0
bash "$SCRIPTS/bounds.sh" --id edittext_title --near-text M3-2 --focused >/dev/null 2>&1 || focus_status=$?

[[ "$dropped" == no ]] || { echo "M3: the keyboard went down after the tap on M3-2" >&2; exit 2; }
if [[ "$before_1" != "$after_1" ]]; then
  echo "M3: the list scrolled: M3-1's top $before_1 -> $after_1" >&2
  exit 2
fi
gap_change=$((after_gap - before_gap))
if [[ ${gap_change#-} -gt 2 ]]; then
  echo "M3: M3-2 moved away from M3-1: gap $before_gap -> $after_gap px (M3-2's top $before_2 -> $after_2)" >&2
  exit 2
fi
case "$focus_status" in
  0) ;;
  1) echo "M3: M3-2's title did not take focus" >&2; exit 2 ;;
  *) echo "M3: could not read the screen after the tap" >&2; exit 3 ;;
esac
echo "M3: focus moved to M3-2 without scrolling (M3-1's top stayed at $after_1; M3-2's top $before_2 -> $after_2 as M3-1's note line hid), and the keyboard stayed up"
