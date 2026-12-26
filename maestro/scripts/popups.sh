#!/usr/bin/env bash
# Prints how many popup windows of the app are visible, from `dumpsys window windows`.
#
# Usage:
#   popups.sh [--dump FILE] [--package NAME] [--expect none]
#
#   --dump FILE       read this dumpsys output instead of taking it from the device
#   --package NAME    count the popups of this app (default: com.nlab.reminder.debug)
#   --expect none     also check that there are none: exit 1 when there are some
#
# Text selection in a field opens popup windows (the two handles and the
# cut/copy toolbar) that a uiautomator dump does not show, so a count above 0
# while the app is otherwise idle means text is selected.
# A popup is counted by its window type (APPLICATION_PANEL, APPLICATION_SUB_PANEL or
# APPLICATION_ABOVE_SUB_PANEL), not by its title: a View popup is titled
# "PopupWindow:<id>", but a Compose Popup (the Compose text field's handles) is titled
# with the localized "Pop-Up Window" string, which changes with the device language
# ("팝업 창" on the ko-KR baseline device, #1049).
# Exit status: 0 ok, 1 popups found with --expect none, 2 bad usage, 3 the windows could not be read.
#
# Environment:
#   ADB=path   adb binary (default: adb). Set ANDROID_SERIAL to pick a device.
set -euo pipefail

ADB="${ADB:-adb}"
dump_file=""
package="com.nlab.reminder.debug"
expected=""

usage() {
  sed -n '/^set -euo pipefail/q;2,$p' "$0" | sed 's/^# \{0,1\}//' >&2
  exit 2
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dump) [[ $# -ge 2 ]] || usage; dump_file="$2"; shift 2 ;;
    --package) [[ $# -ge 2 ]] || usage; package="$2"; shift 2 ;;
    --expect) [[ $# -ge 2 ]] || usage; expected="$2"; shift 2 ;;
    *) usage ;;
  esac
done
case "$expected" in
  "" | none) ;;
  *) usage ;;
esac

if [[ -n "$dump_file" ]]; then
  [[ -f "$dump_file" ]] || { echo "popups: $dump_file not found" >&2; exit 2; }
  dump="$(cat "$dump_file")"
elif ! dump="$("$ADB" shell dumpsys window windows | tr -d '\r')"; then
  echo "popups: adb shell dumpsys window windows failed" >&2
  exit 3
fi

if ! grep -qE '^ +Window #[0-9]+ ' <<<"$dump"; then
  echo "popups: no windows in the dumpsys output" >&2
  exit 3
fi

# Each window block starts at "Window #N Window{...}:"; count the blocks of the
# package with a panel window type ("ty=APPLICATION_SUB_PANEL" in mAttrs) that report
# isVisible=true.
count="$(awk -v pkg="$package" '
  function close_block() { if (popup && owned && visible) n++ }
  /^ +Window #[0-9]+ / { close_block(); popup = 0; owned = 0; visible = 0; next }
  index($0, " package=" pkg " ") { owned = 1 }
  /[ {]ty=APPLICATION_(PANEL|SUB_PANEL|ABOVE_SUB_PANEL)[ },]/ { popup = 1 }
  /^ +isVisible=true/ { visible = 1 }
  END { close_block(); print n + 0 }
' <<<"$dump")"

echo "$count"
if [[ "$expected" == none && "$count" -ne 0 ]]; then
  exit 1
fi
