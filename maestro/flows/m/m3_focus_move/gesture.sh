#!/usr/bin/env bash
# M3 gesture: while M-05's title is being edited, tapping the title of M-06, which
# is visible above the keyboard, moves focus there without scrolling the list and
# without the keyboard going down (#950 C10, step 3).
#   1. Scroll the list up a little, so it can scroll both ways (a list at the top or the
#      end could not show a wrong scroll in one direction).
#   2. Tap past the end of M-05's title (focus, keyboard up), and read both rows.
#   3. Tap past the end of M-06's title, read the keyboard 5 times over about 2 s, then
#      read both rows again.
# Pass: M-05's top or M-06's top did not move (a scroll moves every row, so one row
# staying put rules it out); M-06 stayed right below M-05; M-05 only lost its note line,
# so its height is now that of the unfocused M-06 before the tap; M-06's title has focus;
# the keyboard stayed up.
# Which row stays put depends on the list: on the View list scrolled to the middle, the
# RecyclerView keeps the newly focused M-06 in place and the rows above it move down by the
# hidden note line (57 px on a Pixel 6, #1049 rerun); at the top of the list the rows
# above cannot move down, so M-06 moves up instead. The script prints which row stayed.
# The rows are read before and after only: a scroll that moved and came back, or a short
# keyboard drop between two reads, is left to the recording (method M + R).
# Moving focus from title to note with the keyboard's Next key (#950 C10, step 2) is
# checked by hand: the title is a multi-line field, so a key event from adb types a
# line break instead of Next.
#
# Exit status: 0 as expected, 1 a row is not there, 2 a check failed, 3 the screen or the
# keyboard state could not be read or the list did not scroll, 4 the keyboard was not up
# after focusing M-05.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"
ADB="${ADB:-adb}"
TOLERANCE=2

row_edges() { # TITLE: prints "top bottom"
  local edges left top right bottom status=0
  edges="$(bash "$SCRIPTS/bounds.sh" --id layout_content --near-text "$1" --edges 2>/dev/null)" || status=$?
  case "$status" in
    0) ;;
    1) echo "M3: no row for $1" >&2; exit 1 ;;
    *) echo "M3: could not read the screen" >&2; exit 3 ;;
  esac
  read -r left top right bottom <<<"$edges"
  echo "$top $bottom"
}
tap_title_end() { # TITLE
  local status=0
  bash "$SCRIPTS/tap-field.sh" --end --id edittext_title --near-text "$1" >/dev/null || status=$?
  case "$status" in
    0) ;;
    1) echo "M3: no title field for $1; was the seed added?" >&2; exit 1 ;;
    *) echo "M3: could not tap $1's title" >&2; exit 3 ;;
  esac
}
within() { # A B: |A - B| <= TOLERANCE
  local diff=$(($1 - $2))
  [[ ${diff#-} -le $TOLERANCE ]]
}

# 1. Scroll up a little (between 40% and 30% of the list's height, about one row), so
#    M-05 and M-06 stay well above where the keyboard will open.
list_edges="$(bash "$SCRIPTS/bounds.sh" --id recyclerview_schedule --edges)" \
  || { echo "M3: could not find the list" >&2; exit 3; }
read -r list_left list_top list_right list_bottom <<<"$list_edges"
x=$(((list_left + list_right) / 2))
edges="$(row_edges M-06)"; read -r first_top _ <<<"$edges"
"$ADB" shell input swipe "$x" $((list_top + (list_bottom - list_top) * 40 / 100)) \
  "$x" $((list_top + (list_bottom - list_top) * 30 / 100)) 600 \
  || { echo "M3: input swipe failed" >&2; exit 3; }
sleep 1
edges="$(row_edges M-06)"; read -r scrolled_top _ <<<"$edges"
if within "$scrolled_top" "$first_top"; then
  echo "M3: the list did not scroll (M-06's top stayed at $first_top)" >&2
  exit 3
fi

# 2. Edit M-05.
tap_title_end M-05
sleep 1.5
status=0
bash "$SCRIPTS/ime.sh" --expect shown >/dev/null || status=$?
case "$status" in
  0) ;;
  1) echo "M3: the keyboard did not open on M-05" >&2; exit 4 ;;
  *) echo "M3: could not read the keyboard state" >&2; exit 3 ;;
esac
edges="$(row_edges M-05)"; read -r before_5_top before_5_bottom <<<"$edges"
edges="$(row_edges M-06)"; read -r before_6_top before_6_bottom <<<"$edges"

# 3. Tap M-06.
tap_title_end M-06
dropped=no
for _ in 1 2 3 4 5; do
  state="$(bash "$SCRIPTS/ime.sh" 2>/dev/null)" || { echo "M3: could not read the keyboard state" >&2; exit 3; }
  [[ "$state" == shown ]] || dropped=yes
done
sleep 0.5
edges="$(row_edges M-05)"; read -r after_5_top after_5_bottom <<<"$edges"
edges="$(row_edges M-06)"; read -r after_6_top _ <<<"$edges"
focus_status=0
bash "$SCRIPTS/bounds.sh" --id edittext_title --near-text M-06 --focused >/dev/null 2>&1 || focus_status=$?

[[ "$dropped" == no ]] || { echo "M3: the keyboard went down after the tap on M-06" >&2; exit 2; }
if within "$after_6_top" "$before_6_top"; then
  anchor="M-06 stayed at $after_6_top; M-05's top $before_5_top -> $after_5_top"
elif within "$after_5_top" "$before_5_top"; then
  anchor="M-05 stayed at $after_5_top; M-06's top $before_6_top -> $after_6_top"
else
  echo "M3: the list scrolled: M-05's top $before_5_top -> $after_5_top, M-06's top $before_6_top -> $after_6_top" >&2
  exit 2
fi
if ! within $((after_6_top - after_5_bottom)) $((before_6_top - before_5_bottom)); then
  echo "M3: M-06 moved away from M-05: gap $((before_6_top - before_5_bottom)) -> $((after_6_top - after_5_bottom)) px" >&2
  exit 2
fi
after_5_height=$((after_5_bottom - after_5_top))
before_6_height=$((before_6_bottom - before_6_top))
before_5_height=$((before_5_bottom - before_5_top))
if ! within "$after_5_height" "$before_6_height" || [[ $after_5_height -gt $((before_5_height + TOLERANCE)) ]]; then
  echo "M3: M-05's height went $before_5_height -> $after_5_height px; expected the unfocused height $before_6_height px (only its note line hidden)" >&2
  exit 2
fi
case "$focus_status" in
  0) ;;
  1) echo "M3: M-06's title did not take focus" >&2; exit 2 ;;
  *) echo "M3: could not read the screen after the tap" >&2; exit 3 ;;
esac
echo "M3: focus moved to M-06 without scrolling ($anchor; M-05's height $before_5_height -> $after_5_height px as the note line hid), and the keyboard stayed up"
