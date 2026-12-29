#!/usr/bin/env bash
# H4 gesture: taps inside the text of `#alpha`, the first tag of H-TAG's details
# field (45 px in from the left, past the `#`), and waits for the field to settle:
# the View expands a cursor in a tag to the whole tag after 500 ms.
# assert.yaml then types over the tag.
#
# Exit status: 0 as expected, 1 the field is not there, 2 focus or keyboard not as expected,
# 3 the screen or the keyboard state could not be read.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"

status=0
bash "$SCRIPTS/tap-field.sh" --start --inset 45 --id edittext_detail --near-text H-TAG >/dev/null || status=$?
case "$status" in
  0) ;;
  1) echo "H4: no details field in the row of H-TAG; was the seed added?" >&2; exit 1 ;;
  *) echo "H4: could not tap H-TAG's details field" >&2; exit 3 ;;
esac
# The keyboard opening and the 500 ms tag expansion.
sleep 1.5

status=0
bash "$SCRIPTS/bounds.sh" --id edittext_detail --near-text H-TAG --focused >/dev/null 2>&1 || status=$?
case "$status" in
  0) ;;
  1) echo "H4: H-TAG's details field did not take focus" >&2; exit 2 ;;
  *) echo "H4: could not read the screen after the tap" >&2; exit 3 ;;
esac
status=0
bash "$SCRIPTS/ime.sh" --expect shown >/dev/null || status=$?
case "$status" in
  0) ;;
  1) echo "H4: the keyboard did not open" >&2; exit 2 ;;
  *) echo "H4: could not read the keyboard state" >&2; exit 3 ;;
esac
echo "H4: the cursor is in #alpha and the keyboard is up"
