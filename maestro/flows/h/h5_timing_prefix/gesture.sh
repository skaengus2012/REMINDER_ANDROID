#!/usr/bin/env bash
# H5 gesture: the timing prefix at the start of H-TIME's details line cannot be
# tapped, selected or changed by the keyboard.
#   1. With the field not focused, a tap on the prefix is ignored: no focus, no
#      keyboard, no selection popups.
#   2. Tap past the end of the text (focus, cursor at the end), wait for its insertion
#      handle to fade, then tap the prefix: focus stays and no popup opens.
#   3. Select all (Ctrl+A) and delete: only the tag goes; the prefix stays as it was.
#   4. Three more backspaces at the start of the text, with focus and keyboard checked
#      before and after: the prefix still stays.
# assert.yaml then checks the plan after leaving the field.
# Copying (the prefix is not in copied text) and dragging a selection into the prefix
# are checked by hand (method M + H). Ctrl+A needs `input keycombination` (Android 13+).
#
# Exit status: 0 as expected, 1 the field is not there, 2 a check failed,
# 3 the screen, the keyboard state or the windows could not be read.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"
ADB="${ADB:-adb}"

tap() { # --start|--end
  local status=0
  bash "$SCRIPTS/tap-field.sh" "$1" --id edittext_detail --near-text H-TIME >/dev/null || status=$?
  case "$status" in
    0) ;;
    1) echo "H5: no details field in the row of H-TIME; was the seed added?" >&2; exit 1 ;;
    *) echo "H5: could not tap H-TIME's details field" >&2; exit 3 ;;
  esac
}
focus() { # prints focused or not
  local status=0
  bash "$SCRIPTS/bounds.sh" --id edittext_detail --near-text H-TIME --focused >/dev/null 2>&1 || status=$?
  case "$status" in
    0) echo focused ;;
    1) echo not ;;
    *) echo "H5: could not read the screen" >&2; exit 3 ;;
  esac
}
keyboard() {
  bash "$SCRIPTS/ime.sh" 2>/dev/null || { echo "H5: could not read the keyboard state" >&2; exit 3; }
}
popups() {
  bash "$SCRIPTS/popups.sh" 2>/dev/null || { echo "H5: could not read the windows" >&2; exit 3; }
}
field_text() {
  bash "$SCRIPTS/bounds.sh" --id edittext_detail --near-text H-TIME --print-text 2>/dev/null \
    || { echo "H5: could not read H-TIME's details text" >&2; exit 3; }
}
trim() { sed -e 's/[[:space:]]*$//' <<<"$1"; }

# 1. A tap on the prefix of a field that is not focused.
tap --start
sleep 1.5
# Assignments first: a failed read then ends the script with its own exit status (3).
f="$(focus)"; k="$(keyboard)"; p="$(popups)"
[[ "$f" == not ]] || { echo "H5: a tap on the prefix focused the field" >&2; exit 2; }
[[ "$k" == hidden ]] || { echo "H5: a tap on the prefix opened the keyboard" >&2; exit 2; }
[[ "$p" == 0 ]] || { echo "H5: a tap on the prefix opened $p selection popup(s)" >&2; exit 2; }

# 2. Focus at the end, then tap the prefix again.
tap --end
sleep 1.5
f="$(focus)"; k="$(keyboard)"
[[ "$f" == focused ]] || { echo "H5: a tap past the end did not focus the field" >&2; exit 2; }
[[ "$k" == shown ]] || { echo "H5: the keyboard did not open" >&2; exit 2; }
before="$(field_text)"
case "$before" in
  *"#gamma"*) ;;
  *) echo "H5: H-TIME's details text has no #gamma: '$before'" >&2; exit 2 ;;
esac
prefix="$(trim "${before%%#gamma*}")"
[[ -n "$prefix" ]] || { echo "H5: H-TIME's details text has no timing prefix: '$before'" >&2; exit 2; }
# The tap at the end shows the insertion handle, a popup that fades a few seconds later.
# Wait for it to go (at most 6 s), so a handle opened by the prefix tap cannot hide behind it.
waited=0
while :; do
  p="$(popups)"
  [[ "$p" != 0 ]] || break
  [[ $waited -lt 12 ]] || { echo "H5: the insertion handle from the tap at the end did not go away" >&2; exit 3; }
  sleep 0.5
  waited=$((waited + 1))
done
tap --start
sleep 1
f="$(focus)"; p="$(popups)"; t="$(field_text)"
[[ "$f" == focused ]] || { echo "H5: a tap on the prefix took focus away" >&2; exit 2; }
[[ "$p" == 0 ]] || { echo "H5: a tap on the prefix opened $p handle or selection popup(s)" >&2; exit 2; }
[[ "$t" == "$before" ]] || { echo "H5: a tap on the prefix changed the text to '$t'" >&2; exit 2; }

# 3. Select all and delete.
"$ADB" shell input keycombination 113 29 || { echo "H5: input keycombination failed (Android 13+)" >&2; exit 3; }
sleep 0.7
"$ADB" shell input keyevent 67 || { echo "H5: input keyevent failed" >&2; exit 3; }
sleep 1
t="$(field_text)"
after_select_all="$(trim "$t")"
if [[ "$after_select_all" != "$prefix" ]]; then
  echo "H5: after select all and delete the text is '$after_select_all', expected the prefix '$prefix'" >&2
  exit 2
fi

# 4. More backspaces where the tags were. The field must still have focus and the keyboard,
#    or the backspaces would go nowhere and prove nothing.
f="$(focus)"; k="$(keyboard)"
[[ "$f" == focused ]] || { echo "H5: the field lost focus after select all and delete" >&2; exit 2; }
[[ "$k" == shown ]] || { echo "H5: the keyboard went down after select all and delete" >&2; exit 2; }
for _ in 1 2 3; do
  "$ADB" shell input keyevent 67 || { echo "H5: input keyevent failed" >&2; exit 3; }
done
sleep 1
t="$(field_text)"
after_backspace="$(trim "$t")"
f="$(focus)"; k="$(keyboard)"
[[ "$f" == focused ]] || { echo "H5: the field lost focus during the backspaces" >&2; exit 2; }
[[ "$k" == shown ]] || { echo "H5: the keyboard went down during the backspaces" >&2; exit 2; }
if [[ "$after_backspace" != "$prefix" ]]; then
  echo "H5: after more backspaces the text is '$after_backspace', expected the prefix '$prefix'" >&2
  exit 2
fi
echo "H5: the prefix '$prefix' ignored taps and stayed through select all, delete and backspace"
