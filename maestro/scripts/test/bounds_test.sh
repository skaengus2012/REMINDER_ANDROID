#!/usr/bin/env bash
# Tests for bounds.sh against a saved uiautomator hierarchy. Needs no device.
# Usage: bash maestro/scripts/test/bounds_test.sh
set -u

TEST_DIR="$(cd "$(dirname "$0")" && pwd)"
BOUNDS="$TEST_DIR/../bounds.sh"
FIXTURE="$TEST_DIR/fixtures/all_screen.xml"
failures=0

expect() {
  local name="$1" expected="$2"
  shift 2
  local actual status
  actual="$(bash "$BOUNDS" --dump "$FIXTURE" "$@" 2>/dev/null)"
  status=$?
  if [[ "$expected" == "FAIL" ]]; then
    if [[ $status -ne 0 ]]; then echo "ok   $name"; else echo "FAIL $name: expected an error, got '$actual'"; failures=$((failures + 1)); fi
    return
  fi
  if [[ $status -eq 0 && "$actual" == "$expected" ]]; then
    echo "ok   $name"
  else
    echo "FAIL $name: expected '$expected', got '$actual' (exit $status)"
    failures=$((failures + 1))
  fi
}

expect "plain id matches package-qualified View id" "60 370" --id button_complete
expect "index picks the nth match in document order" "60 521" --id button_complete --index 1
expect "compose test tag matches the bare resource id" "1010 150" --id scheduleList:toolbarMenu
expect "near-text picks the match in the row holding the text" "60 521" --id button_complete --near-text A2-2
expect "edges prints left top right bottom" "0 450 1080 601" --id layout_content --near-text A2-2 --edges
expect "text alone finds the node with that text" "510 360" --text A2-1
expect "all prints every match" "60 370
60 521" --id button_complete --all
expect "all with no match fails" "FAIL" --id button_missing --all
expect "an id that is not on screen fails" "FAIL" --id button_missing
expect "an index past the matches fails" "FAIL" --id button_complete --index 5
expect "near-text with no row holding the text fails" "FAIL" --id button_complete --near-text A9-9
expect "missing selector fails" "FAIL"
expect "print-text prints the element's text" "A2-1" --id edittext_title --near-text A2-1 --print-text
expect "print-text with no match fails" "FAIL" --id edittext_missing --print-text
# compose_flat_rows.xml: Compose-like rows straight under the list (no per-row parent), and a
# title (M3-3) with no row node at all.
FLAT="$TEST_DIR/fixtures/compose_flat_rows.xml"
FIXTURE="$FLAT" expect "near-text picks the row itself when rows share the list as parent" "0 587 1080 725" --id layout_content --near-text M3-2 --edges
FIXTURE="$FLAT" expect "near-text picks the first row for its own title" "0 392 1080 587" --id layout_content --near-text M3-1 --edges
FIXTURE="$FLAT" expect "near-text finds the button inside the row node" "60 655" --id button_complete --near-text M3-2
FIXTURE="$FLAT" expect "near-text fails when only the whole list holds the text" "FAIL" --id button_complete --near-text M3-3
FIXTURE="$FLAT" expect "near-text with the title itself" "510 640" --id edittext_title --near-text M3-2
# A cut dump is could-not-read (3), not no-element (1), so callers do not read it as "not focused".
cut_dump="$(mktemp "${TMPDIR:-/tmp}/bounds-cut.XXXXXX")"
printf '<hierarchy><node' >"$cut_dump"
bash "$BOUNDS" --dump "$cut_dump" --id edittext_title >/dev/null 2>&1
cut_status=$?
rm -f "$cut_dump"
if [[ $cut_status -eq 3 ]]; then echo "ok   a cut dump exits 3"; else echo "FAIL a cut dump exits 3: got $cut_status"; failures=$((failures + 1)); fi
expect "focused keeps the focused match" "510 360" --id edittext_title --focused
expect "focused with near-text finds the focused row's field" "510 360" --id edittext_title --near-text A2-1 --focused
expect "focused fails when that row's field is not focused" "FAIL" --id edittext_title --near-text A2-2 --focused

# A failed dump is "could not read" (3), not "no match" (1).
ADB=false bash "$BOUNDS" --id button_complete >/dev/null 2>&1
status=$?
if [[ $status -eq 3 ]]; then echo "ok   a failed dump exits 3"; else echo "FAIL a failed dump exits 3: got exit $status"; failures=$((failures + 1)); fi

if [[ $failures -ne 0 ]]; then
  echo "$failures test(s) failed"
  exit 1
fi
echo "all bounds tests passed"
