#!/usr/bin/env bash
# H3 gesture: taps past the end of H-TAG's details line, so the cursor goes to the end
# of the text without touching a tag, and checks that the field took focus and the
# keyboard is up. assert.yaml presses backspace.
#
# Exit status: 0 as expected, 1 the field is not there, 2 focus or keyboard not as expected,
# 3 the screen or the keyboard state could not be read.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"

status=0
bash "$SCRIPTS/tap-field.sh" --end --id edittext_detail --near-text H-TAG >/dev/null || status=$?
case "$status" in
  0) ;;
  1) echo "H3: no details field in the row of H-TAG; was the seed added?" >&2; exit 1 ;;
  *) echo "H3: could not tap H-TAG's details field" >&2; exit 3 ;;
esac
# Let the keyboard open.
sleep 1.5

status=0
bash "$SCRIPTS/bounds.sh" --id edittext_detail --near-text H-TAG --focused >/dev/null 2>&1 || status=$?
case "$status" in
  0) ;;
  1) echo "H3: H-TAG's details field did not take focus" >&2; exit 2 ;;
  *) echo "H3: could not read the screen after the tap" >&2; exit 3 ;;
esac
status=0
bash "$SCRIPTS/ime.sh" --expect shown >/dev/null || status=$?
case "$status" in
  0) ;;
  1) echo "H3: the keyboard did not open" >&2; exit 2 ;;
  *) echo "H3: could not read the keyboard state" >&2; exit 3 ;;
esac
echo "H3: H-TAG's details field has focus with the cursor at the end, and the keyboard is up"
