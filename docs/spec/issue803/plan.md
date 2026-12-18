# Plan: [Design] Fix selection mode bottom app bar icons (#803)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/803
- Requirements: docs/spec/issue803/requirements.md
- Created: 2026-12-11
- Last Updated: 2026-12-13

## Context/Goals
In selection mode, the "complete all" icon (`done_all`) looked smaller and flatter than its neighbours. The first design (2026-12-10) replaced it with a circle outline and check, the same shape as the row selected mark. That was merged (PRs #982, #984), and the issue author then commented (2026-12-12) that the shared check shape makes "complete all" read as "select all".

This revision replaces the bottom bar icon: two items, each a ring with an inner dot (the row completion mark) and text bars (one beside the first, two beside the second), with no check mark. It also redraws the calendar settings icon, which is off-center, and gives the four bottom bar icons one size and stroke rule (24dp canvas, 20x20 keyline, 1.5dp stroke). The row marks do not change.

Reference: [mockup/selection-bottom-bar.html](mockup/selection-bottom-bar.html).

## Requirements
| ID | What must be achieved | Task |
|----|-----------------------|------|
| FR-1 | Dropped (superseded by FR-7) | none |
| FR-2 | Calendar settings icon verified; found off-center, so redrawn (FR-8) | 2 |
| FR-3, FR-4 | Tag and delete icons verified and left unchanged | none (checked) |
| FR-5 | Selected row mark is a filled `point1` circle with a cut-out check, for every list theme | done in #982, unchanged |
| FR-6 | The four bottom bar buttons have a `contentDescription` | done in #982, unchanged |
| FR-7 | "Complete all" is two ring + dot items, one text bar beside the first and two beside the second, no check | 1 |
| FR-8 | Calendar icon redrawn: centered in the keyline, stroke 1.5dp | 2 |
| NFR-1 | New assets carry no color of their own; color comes from tint | 1, 2 |
| NFR-2 | The new assets stay webp in `xhdpi`, `xxhdpi`, `xxxhdpi` | 1, 2 |
| NFR-3 | Visible area 2 to 22dp (20x20 keyline), stroke 1.5dp | 1, 2, 3 |

### Decisions
| ID | Decision |
|----|----------|
| D-1 | (2026-12-11) The row selected mark `ic_schedule_select_on` stays webp (3 densities). Done in #982. |
| D-2 | (2026-12-11) The first design named the image `ic_check_circle_24`. Superseded by D-4. |
| D-3 | (2026-12-11) The bottom bar buttons also get `role = Role.Button`. Done in #982. |
| D-4 | (2026-12-13, proposed; confirm at plan review) The new "complete all" image is named `ic_complete_all_24`. `ic_check_circle_24` is removed (three files). |
| D-5 | (2026-12-13) The redrawn calendar replaces `ic_calendar_clock_24` in place (same name, three files). |
| D-6 | (2026-12-13) The row completion, incomplete, and selected marks are not touched. |

## Architecture/Design

### Assets
Both images are single-color (black) lossless webp with alpha, rasterized from the SVG sources below, which are the shapes in the mockup. Neither needs a vector drawable (NFR-2).

| Resource | Module | viewBox | Canvas px (xhdpi / xxhdpi / xxxhdpi) |
|----------|--------|---------|--------------------------------------|
| `ic_complete_all_24` (new) | `core:designsystem` | `0 0 24 24` | 48 / 72 / 96 |
| `ic_calendar_clock_24` (replaced) | `core:designsystem` | `0 0 24 24` | 48 / 72 / 96 |

Visible area of both: 2 to 22 in viewBox units (alpha bounding box `(8, 8, 88, 88)` at 96px, `(6, 6, 66, 66)` at 72px, `(4, 4, 44, 44)` at 48px, within 1px).

Design values (viewBox units):
- Complete all: ring centers `(6.6, 6.6)` and `(6.6, 17.4)`, ring radius 3.85 (stroke center) with 1.5 stroke, so each ring spans 4.6 units around its center and the pair fills 2 to 22 with a 1.6 gap between rings. Inner dot radius 2.1 (ring-to-dot padding 1.0). Bars have height 1.5 and start at x 12.9. The first ring has one bar, 9.1 long (ends at x 22), centered on the ring. The second ring has two bars: the upper 9.1 long and the lower 5.8 long, centered 1.3 above and below the ring center.
- Calendar: body outline x 2 to 20, y 3.5 to 21.5, 1.5 stroke, corner radius 1.6; header line at y 8.5; two tabs at x 5.2 and 15.1, y 2 to 5.2. The clock badge is a filled circle at `(17.4, 17.4)` with radius 4.6, hands cut out; the body is cut away around the badge with a circle of radius 5.9.

The tag and delete icons already measure 18x16 and 16x18 inside the keyline with 1.5dp strokes (measured on xxxhdpi), so they stay.

### SVG sources
Complete all:

```xml
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">
  <g fill="none" stroke="#000" stroke-width="1.5">
    <circle cx="6.6" cy="6.6" r="3.85"/>
    <circle cx="6.6" cy="17.4" r="3.85"/>
  </g>
  <g fill="#000">
    <circle cx="6.6" cy="6.6" r="2.1"/>
    <circle cx="6.6" cy="17.4" r="2.1"/>
    <rect x="12.9" y="5.85" width="9.1" height="1.5" rx=".75"/>
    <rect x="12.9" y="15.35" width="9.1" height="1.5" rx=".75"/>
    <rect x="12.9" y="17.95" width="5.8" height="1.5" rx=".75"/>
  </g>
</svg>
```

Calendar:

```xml
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">
  <defs>
    <mask id="cut"><rect width="24" height="24" fill="#fff"/><circle cx="17.4" cy="17.4" r="5.9" fill="#000"/></mask>
    <mask id="hands"><rect width="24" height="24" fill="#fff"/>
      <path d="M17.4 14.8V17.7L19.3 19.4" fill="none" stroke="#000" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/></mask>
  </defs>
  <g mask="url(#cut)">
    <rect x="2.75" y="4.25" width="16.5" height="16.5" rx="1.6" fill="none" stroke="#000" stroke-width="1.5"/>
    <rect x="2.75" y="8.5" width="16.5" height="1.5"/>
    <rect x="5.2" y="2" width="1.5" height="3.2" rx=".4"/>
    <rect x="15.1" y="2" width="1.5" height="3.2" rx=".4"/>
  </g>
  <circle cx="17.4" cy="17.4" r="4.6" mask="url(#hands)"/>
</svg>
```

### Generating the webp files
`sips` (built into macOS) rasterizes SVG masks correctly (checked on the calendar SVG: one color, bounding box 8 to 88 at 96px) and `/opt/homebrew/bin/cwebp` encodes it. Save the two SVGs above as `$TMP/ic_complete_all_24.svg` and `$TMP/ic_calendar_clock_24.svg`, then run from the repository (worktree) root:

```bash
set -euo pipefail
ROOT="$(git rev-parse --show-toplevel)"
TMP="${TMP:?directory holding the two SVG sources}"
OUT="$(mktemp -d)"

# render <name> <px> <dpi>
render() {
  sed "s/<svg /<svg width=\"$2\" height=\"$2\" /" "$TMP/$1.svg" > "$OUT/$1_$3.svg"
  sips -s format png "$OUT/$1_$3.svg" --out "$OUT/$1_$3.png" > /dev/null
  cwebp -quiet -lossless -z 9 "$OUT/$1_$3.png" -o "$ROOT/core/designsystem/src/main/res/drawable-$3/$1.webp"
}

for spec in xhdpi:48 xxhdpi:72 xxxhdpi:96; do
  IFS=: read -r dpi px <<< "$spec"
  render ic_complete_all_24 "$px" "$dpi"
  render ic_calendar_clock_24 "$px" "$dpi"
done
```

Check with Pillow (installed for the system `python3`):

```bash
python3 - <<'PYCHECK'
from PIL import Image
for name in ("ic_complete_all_24", "ic_calendar_clock_24"):
    for dpi, size in (("xhdpi", 48), ("xxhdpi", 72), ("xxxhdpi", 96)):
        image = Image.open(f"core/designsystem/src/main/res/drawable-{dpi}/{name}.webp").convert("RGBA")
        colors = {p[:3] for p in image.getdata() if p[3] > 0}
        box = image.getchannel("A").getbbox()
        pad = size / 12
        print(name, dpi, image.size, box, colors)
        assert image.size == (size, size) and colors == {(0, 0, 0)}
        assert all(abs(v - e) <= 1 for v, e in zip(box, (pad, pad, size - pad, size - pad)))
PYCHECK
```

### Code references
`ScheduleListBottomAppbar.kt` (`core/component/schedulelist/.../ui/bottomappbar/`) is the only user of the four bottom bar icons. Change `DrawableIds.ic_check_circle_24` to `DrawableIds.ic_complete_all_24` (D-4). The calendar keeps its name, so its reference does not change. Search the whole repository (code, previews, tests) for `ic_check_circle_24` before deleting the files.

### Already implemented (kept as is)
The row selected mark (`bitmap` tint in `checkbox_schedule_select_selector.xml`) and the four `contentDescription` strings with `role = Role.Button` were done in #982 and are not part of this revision.

## Tasks
1. In `core:designsystem`, create the three `ic_complete_all_24.webp` files with the script above, delete the three `ic_check_circle_24.webp` files, and change the reference in `ScheduleListBottomAppbar.kt` (D-4).
   - **Verify**: the Pillow check passes for `ic_complete_all_24`; `grep -r ic_check_circle_24 --include="*.kt" --include="*.xml" .` finds nothing; `./gradlew :core:component:schedulelist:assembleDebug`.
2. Replace the three `ic_calendar_clock_24.webp` files in `core:designsystem` with the redrawn calendar (D-5).
   - **Verify**: the Pillow check passes for `ic_calendar_clock_24`.
3. Compare the four icons against the mockup at xxxhdpi: the visible areas and stroke weights match (NFR-3), and the tag and delete files are untouched (`git status` shows no change to them).
   - **Verify**: `git diff --stat` lists only the three new files, the three replaced files, the three deleted files, and the one Kotlin reference.
4. Run the build and unit tests for the changed modules.
   - **Verify**: `./gradlew :core:designsystem:testDebugUnitTest :core:component:schedulelist:testDebugUnitTest :app:assembleDebug`
5. Run the UI QA below on a physical device.
   - **Verify**: every row of the UI QA table passes.

Tasks 1 and 2 are independent and touch different files.

## Verification

testStrategy: unit+ui

The change is images and one resource reference, so there is no logic to unit test; the existing tests of the changed modules must still pass (Task 4). UI QA is needed because the result is visual.

### UI QA (Maestro MCP, `mcp__maestro__*`)
**Preconditions**
- There is no emulator on this Mac. A physical device must be connected (`mcp__maestro__list_devices`). Without one, report the UI QA as not run; do not mark it passed.
- Install with `./gradlew :app:installDebug` (`com.nlab.reminder.debug`).
- The device may hold real data. Do not use `clearState`, do not uninstall, and do not tap the four action buttons while rows are selected.
- At least two schedules must exist in the "All" list. If there are none, ask the user before creating any.
- Record the device's night mode (`adb shell cmd uimode night`) before switching it, and restore it afterwards.

**Flow**: launch the app, open "전체 / All", tap the more button, tap "플랜 선택 / Select plans", then capture with zero rows selected and again with one row selected. Run it once in dark and once in light (`adb shell cmd uimode night yes` / `no`).

| Check | How | Requirement |
|-------|-----|-------------|
| "Complete all" shows two ring + dot items (one bar beside the first, two beside the second), no check, and is not mistaken for a selection mark | `take_screenshot` | FR-7 |
| The four icons look equally sized and equally heavy, and the calendar is not shifted to the lower right | `take_screenshot` against the mockup | FR-8, NFR-3 |
| Bar tint is `content2Hint` with nothing selected, `point1` with a selection | `take_screenshot` | FR-7 |
| Selected row mark and unselected ring are as before | `take_screenshot` | FR-5, D-6 |
| Each of the four buttons still exposes its description | `inspect_screen` | FR-6 |

**Left to the user**: listening to the four descriptions with TalkBack, and judging whether the icon still reads as "complete all" at real size.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-11 | Initial draft | requirements.md, mockup/selection-bottom-bar.html, code and tool check |
| 2026-12-11 | Assumptions resolved as D-1..D-3; the new icon is named `ic_check_circle_24` and the old files are removed | User decision at plan review |
| 2026-12-13 | Revised after the issue author's comment (2026-12-12): the bottom bar icon becomes two ring + dot items with text bars (FR-7), the calendar icon is redrawn (FR-8), the row marks stay (D-6); tasks 1 to 4 of the first plan are done in #982, new tasks 1 to 5; D-4 (name `ic_complete_all_24`) is proposed | Comment on #803; user decisions in the mockup review (2026-12-13) |
| 2026-12-13 | FR-7 bars changed: one bar beside the first item, two beside the second; the SVG source and design values are updated. Assets generated from the earlier two-bars-each version must be regenerated | User decision (2026-12-13) |
| 2026-12-13 | Tasks 1 to 4 implemented with the one-bar/two-bar SVG (assets regenerated, Pillow check, build and tests passed); Task 5 UI QA passed on a physical device in light and dark. The code uses `ic_complete_all_24`, so D-4 still needs confirmation | Implementation commit; device QA |
| 2026-12-14 | Review comment: the gap between the two items of the "complete all" icon is reduced from 2.6 to 1.6, and the rings grow (radius 3.6 -> 3.85) so the icon still fills the 2 to 22 keyline; the dot stays, so the ring-to-dot padding grows from 0.75 to 1.0. SVG source and design values updated; the three `ic_complete_all_24.webp` files regenerated (Pillow bbox 4/6/8 to 44/66/88, black only). The resource name and the code are unchanged. | User decision (2026-12-14) after mockup review |
