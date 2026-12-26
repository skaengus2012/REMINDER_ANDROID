#!/usr/bin/env bash
# Adds the plans of a fixture to the debug app through its debug-only seed receiver
# (app/src/debug/.../maestro/MaestroSeedReceiver.kt). No screen of the app adds tags or a
# timing yet, so the H flows need this.
#
# Usage:
#   seed.sh FIXTURE [--result TEXT]
#
#   FIXTURE        tags  H-TAG (tags alpha, beta) and H-TIME (tag gamma, overdue timing)
#                  many  M-01 to M-20
#   --result TEXT  check this `am broadcast` output instead of sending (for tests)
#
# Run it after the app has started (the scenario's setup.yaml clears the data first); the list
# shows the new plans without a restart.
# Exit status: 0 seeded, 1 the app reported a failure, 2 bad usage, 3 no result from the app.
#
# Environment:
#   ADB=path   adb binary (default: adb). Set ANDROID_SERIAL to pick a device.
set -euo pipefail

ADB="${ADB:-adb}"
PACKAGE="com.nlab.reminder.debug"
RECEIVER="com.nlab.reminder.apps.maestro.MaestroSeedReceiver"
ACTION="com.nlab.reminder.debug.action.MAESTRO_SEED"

usage() {
  sed -n '/^set -euo pipefail/q;2,$p' "$0" | sed 's/^# \{0,1\}//' >&2
  exit 2
}

[[ $# -ge 1 ]] || usage
fixture="$1"
shift
result_text=""
has_result=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --result) [[ $# -ge 2 ]] || usage; result_text="$2"; has_result=1; shift 2 ;;
    *) usage ;;
  esac
done
case "$fixture" in
  tags | many) ;;
  *) usage ;;
esac

if [[ "$has_result" -eq 0 ]]; then
  if ! result_text="$("$ADB" shell am broadcast -a "$ACTION" -n "$PACKAGE/$RECEIVER" \
    --es fixture "$fixture" | tr -d '\r')"; then
    echo "seed: adb shell am broadcast failed" >&2
    exit 3
  fi
fi

# am broadcast prints: Broadcast completed: result=-1, data="seeded tags 2"
line="$(grep -m1 -E '^Broadcast completed: result=' <<<"$result_text" || true)"
if [[ -z "$line" ]]; then
  echo "seed: no result from the app; is the debug build installed?" >&2
  exit 3
fi
if [[ "$line" =~ result=-1,\ data=\"(seeded\ $fixture\ [0-9]+)\" ]]; then
  echo "${BASH_REMATCH[1]}"
  exit 0
fi
if [[ "$line" =~ result=0$ ]]; then
  # Nobody set a result: the receiver is not in this build.
  echo "seed: the app did not answer; install a debug build that has MaestroSeedReceiver" >&2
  exit 3
fi
echo "seed: ${line#Broadcast completed: }" >&2
exit 1
