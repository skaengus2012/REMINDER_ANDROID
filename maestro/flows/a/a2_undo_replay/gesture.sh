#!/usr/bin/env bash
# A2 gesture: long-press A2-2 and drop it just above the bottom edge of the
# completed plan A2-1, so A2-2 lands below a completed plan.
# The press starts on A2-2's complete button so the title field does not start
# text selection; the long press starts the drag before the button takes the tap.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"

read -r start_x start_y < <(bash "$SCRIPTS/bounds.sh" --id button_complete --near-text A2-2)
read -r _ _ _ target_bottom < <(bash "$SCRIPTS/bounds.sh" --id layout_content --near-text A2-1 --edges)

bash "$SCRIPTS/gesture.sh" drag "$start_x" "$start_y" "$start_x" "$((target_bottom - 8))" \
  --hold-ms 800 --steps 20 --step-ms 30 --end-pause-ms 400
