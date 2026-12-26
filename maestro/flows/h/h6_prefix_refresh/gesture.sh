#!/usr/bin/env bash
# H6 gesture: a time zone change while H-TIME's details field is being edited
# refreshes only the timing prefix and keeps the typed text.
#   1. Tap past the end of the text and type `memo` (pending text, not yet a tag).
#   2. Switch the device time zone (Asia/Seoul, or America/New_York when the device is
#      already on Asia/Seoul), wait, and check: the prefix changed, the text after it
#      still ends with `#gamma memo`, the field has focus and the keyboard is up.
#   3. Switch the time zone back (also on any failure), with automatic time zone as it was.
# assert.yaml then completes the plan and checks the text again.
# The cursor position after the refresh (the View moves it to the end, an intended
# difference), Korean composition during a refresh and the entry time refresh are checked
# by hand (method M + H).
# A run killed with SIGKILL leaves the device on the other time zone; set it back in
# Settings > System > Date & time.
#
# Exit status: 0 as expected, 1 the field is not there, 2 a check failed,
# 3 the screen, the keyboard state or the time zone could not be read or set.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"
ADB="${ADB:-adb}"

adb_value() { "$ADB" shell "$@" | tr -d '\r'; }
field_text() {
  bash "$SCRIPTS/bounds.sh" --id edittext_detail --near-text H-TIME --print-text 2>/dev/null \
    || { echo "H6: could not read H-TIME's details text" >&2; exit 3; }
}
trim() { sed -e 's/[[:space:]]*$//' <<<"$1"; }

status=0
bash "$SCRIPTS/tap-field.sh" --end --id edittext_detail --near-text H-TIME >/dev/null || status=$?
case "$status" in
  0) ;;
  1) echo "H6: no details field in the row of H-TIME; was the seed added?" >&2; exit 1 ;;
  *) echo "H6: could not tap H-TIME's details field" >&2; exit 3 ;;
esac
sleep 1.5
"$ADB" shell input text memo || { echo "H6: input text failed" >&2; exit 3; }
sleep 1
before="$(field_text)"
case "$(trim "$before")" in
  *"#gamma memo") ;;
  *) echo "H6: after typing, the text is '$before', expected it to end with '#gamma memo'" >&2; exit 2 ;;
esac
prefix_before="$(trim "${before%%#gamma*}")"
# The prefix shows a time (9:00); an empty or broken prefix must not count as "changed".
TIME_PATTERN='[0-9]{1,2}:[0-9]{2}'
[[ "$prefix_before" =~ $TIME_PATTERN ]] \
  || { echo "H6: H-TIME's prefix '$prefix_before' has no time before the change" >&2; exit 2; }

original_zone="$(adb_value getprop persist.sys.timezone)" || { echo "H6: could not read the time zone" >&2; exit 3; }
original_auto="$(adb_value settings get global auto_time_zone)" || { echo "H6: could not read auto time zone" >&2; exit 3; }
[[ -n "$original_zone" ]] || { echo "H6: the device reports no time zone" >&2; exit 3; }
other_zone=Asia/Seoul
[[ "$original_zone" != Asia/Seoul ]] || other_zone=America/New_York

set_zone() { # ZONE: cmd alarm, or the time zone detector where alarm refuses it (Android 12+)
  "$ADB" shell cmd alarm set-timezone "$1" >/dev/null 2>&1 \
    || "$ADB" shell cmd time_zone_detector suggest_manual_time_zone --zone_id "$1" >/dev/null 2>&1
}
restore() {
  set_zone "$original_zone" || true
  if [[ "$original_auto" =~ ^[01]$ ]]; then
    "$ADB" shell settings put global auto_time_zone "$original_auto" >/dev/null 2>&1 || true
  fi
}
trap restore EXIT

"$ADB" shell settings put global auto_time_zone 0 || { echo "H6: could not turn off auto time zone" >&2; exit 3; }
set_zone "$other_zone" || { echo "H6: could not set the time zone (cmd alarm and cmd time_zone_detector)" >&2; exit 3; }
zone_now="$(adb_value getprop persist.sys.timezone)" || zone_now=""
[[ "$zone_now" == "$other_zone" ]] || { echo "H6: the time zone is '$zone_now', expected $other_zone" >&2; exit 3; }
sleep 2

after="$(field_text)"
prefix_after="$(trim "${after%%#gamma*}")"
focus_status=0
bash "$SCRIPTS/bounds.sh" --id edittext_detail --near-text H-TIME --focused >/dev/null 2>&1 || focus_status=$?
keyboard="$(bash "$SCRIPTS/ime.sh" 2>/dev/null)" || { echo "H6: could not read the keyboard state" >&2; exit 3; }

case "$(trim "$after")" in
  *"#gamma memo") ;;
  *) echo "H6: after the time zone change the text is '$after', expected it to end with '#gamma memo'" >&2; exit 2 ;;
esac
if [[ ! "$prefix_after" =~ $TIME_PATTERN ]]; then
  echo "H6: after the time zone change the prefix '$prefix_after' has no time" >&2
  exit 2
fi
if [[ "$prefix_after" == "$prefix_before" ]]; then
  echo "H6: the prefix stayed '$prefix_before' after switching from $original_zone to $other_zone" >&2
  exit 2
fi
case "$focus_status" in
  0) ;;
  1) echo "H6: the field lost focus on the time zone change" >&2; exit 2 ;;
  *) echo "H6: could not read the screen after the time zone change" >&2; exit 3 ;;
esac
[[ "$keyboard" == shown ]] || { echo "H6: the keyboard was $keyboard after the time zone change" >&2; exit 2; }

trap - EXIT
restore
sleep 2
echo "H6: the prefix changed from '$prefix_before' to '$prefix_after' ($other_zone) and the typed text stayed; time zone set back to $original_zone"
