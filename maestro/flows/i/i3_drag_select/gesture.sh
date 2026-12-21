#!/usr/bin/env bash
# I3 gesture: press I3-1's selection button and move down to I3-3's selection
# button without lifting, then release.
set -euo pipefail
SCRIPTS="$(cd "$(dirname "$0")/../../../scripts" && pwd)"

read -r start_x start_y < <(bash "$SCRIPTS/bounds.sh" --id button_selection --near-text I3-1)
read -r end_x end_y < <(bash "$SCRIPTS/bounds.sh" --id button_selection --near-text I3-3)

bash "$SCRIPTS/gesture.sh" drag "$start_x" "$start_y" "$end_x" "$end_y" \
  --steps 20 --step-ms 30 --end-pause-ms 300
