# Plan: [Design] Fix selection mode bottom app bar icons (#803)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/803
- Requirements: docs/spec/issue803/requirements.md
- Created: 2026-12-11
- Last Updated: 2026-12-11

## Context/Goals
In selection mode, the "complete all" icon (`done_all`) looks smaller and flatter than its neighbours. Replace it with a circle outline and check mark, and make the selected mark on schedule rows a filled circle with the same check shape, so the two read as one action.

Reference: [mockup/selection-bottom-bar.html](mockup/selection-bottom-bar.html).

## Requirements
| ID | What must be achieved | Task |
|----|-----------------------|------|
| FR-1 | "Complete all" shows a circle outline with a check mark | 1 |
| FR-2..4 | Calendar settings, tag, and delete icons verified and left unchanged | 6 |
| FR-5 | Selected row mark is a filled `point1` circle with a cut-out check, for every list theme | 2, 3 |
| FR-6 | The four bottom bar buttons have a `contentDescription` | 4 |
| NFR-1 | New assets carry no color of their own; color comes from tint | 1, 2, 3 |
| NFR-2 | "Complete all" stays webp in `xhdpi`, `xxhdpi`, `xxxhdpi` | 1 |

### Decisions
| ID | Decision (2026-12-11) |
|----|------------------------|
| D-1 | The row selected mark `ic_schedule_select_on` also stays webp (3 densities), although the mockup proposes a vector. |
| D-2 | The new "complete all" image is named `ic_check_circle_24`, as in the mockup. The `ic_done_all_24` files are removed. |
| D-3 | The bottom bar buttons also get `role = Role.Button`. |

## Architecture/Design

### Assets
Both images are single-color (black) lossless webp with alpha, drawn from the mockup's `pathData`. `ic_done_all_24` is replaced by `ic_check_circle_24` (D-2): delete its three files and point `ScheduleListBottomAppbar.kt`, its only usage, at the new name. The selected mark keeps its name.

| Resource | Module | viewBox | Canvas px (xhdpi / xxhdpi / xxxhdpi) |
|----------|--------|---------|--------------------------------------|
| `ic_check_circle_24` | `core:designsystem` | `0 0 24 24` | 48 / 72 / 96 (same as today) |
| `ic_schedule_select_on` | `core:component:schedulelist` | `2 2 20 20` | 40 / 60 / 80 (today 48 / 72 / 96) |

The selected mark canvas shrinks to 20dp because both item layouts draw it in a 20dp area (50dp button, 15dp padding, `scaleType="fitXY"`), so the new image maps 1:1 to pixels and keeps today's on-screen size.

### Generating the webp files
`rsvg-convert` and ImageMagick are not installed. `sips` (built into macOS) rasterizes the SVG and `/opt/homebrew/bin/cwebp` (1.6.0) encodes it. Nothing needs to be installed. Run from the repository (worktree) root:

```bash
set -euo pipefail
ROOT="$(git rev-parse --show-toplevel)"
TMP="$(mktemp -d)"

DONE_PATH='M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8zM16.59,7.58L10,14.17l-2.59,-2.58L6,13l4,4 8,-8z'
SELECT_PATH='M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM10,17l-5,-5 1.41,-1.41L10,14.17l7.59,-7.59L19,8l-9,9z'

# render <pathData> <viewBox> <px> <output.webp>
render() {
  printf '<svg xmlns="http://www.w3.org/2000/svg" width="%s" height="%s" viewBox="%s"><path fill="#000000" d="%s"/></svg>' \
    "$3" "$3" "$2" "$1" > "$TMP/icon.svg"
  sips -s format png "$TMP/icon.svg" --out "$TMP/icon.png" > /dev/null
  cwebp -quiet -lossless -z 9 "$TMP/icon.png" -o "$4"
}

for spec in xhdpi:48:40 xxhdpi:72:60 xxxhdpi:96:80; do
  IFS=: read -r dpi done_px select_px <<< "$spec"
  render "$DONE_PATH" '0 0 24 24' "$done_px" \
    "$ROOT/core/designsystem/src/main/res/drawable-$dpi/ic_check_circle_24.webp"
  render "$SELECT_PATH" '2 2 20 20' "$select_px" \
    "$ROOT/core/component/schedulelist/src/main/res/drawable-$dpi/ic_schedule_select_on.webp"
done
```

Check the output with Pillow (already installed for the system `python3`):

```bash
python3 - <<'EOF'
from PIL import Image
files = {
    "core/designsystem/src/main/res/drawable-{}/ic_check_circle_24.webp": (48, 72, 96),
    "core/component/schedulelist/src/main/res/drawable-{}/ic_schedule_select_on.webp": (40, 60, 80),
}
for path, sizes in files.items():
    for dpi, size in zip(("xhdpi", "xxhdpi", "xxxhdpi"), sizes):
        image = Image.open(path.format(dpi)).convert("RGBA")
        colors = {p[:3] for p in image.getdata() if p[3] > 0}
        print(path.format(dpi), image.size, image.getchannel("A").getbbox(), colors)
        assert image.size == (size, size) and colors == {(0, 0, 0)}
EOF
```

Expected alpha bounding box: "complete all" has a margin of 1/12 of the canvas on each side (for example `(8, 8, 88, 88)` at 96px); the selected mark fills the canvas.

### Tinting the selected mark
A webp cannot declare a tint, so `checkbox_schedule_select_selector.xml` wraps it in a `bitmap` element:

```xml
<item android:state_selected="true">
    <bitmap
        android:src="@drawable/ic_schedule_select_on"
        android:tint="?point_1" />
</item>
<item android:drawable="@drawable/checkbox_schedule_off" />
```

The tint is on the selected item only, so the unselected grey ring is unaffected (tinting the `ImageButton` would color the ring too). `?point_1` does not depend on `ScheduleListTheme`. Both item layouts (normal and mirror) use this selector, so neither layout changes. `minSdk` is 24, so theme attributes in drawables resolve.

### Button descriptions
In `ScheduleListBottomAppbar.kt`, pass `stringResource(...)` instead of `null` to the four `SelectionActionItem` calls, and set `role = Role.Button` on its `clickable` (D-3). Strings go in the `schedule` section of `core/translation/src/main/res/values/strings.xml` (ko) and `values-en/strings.xml` (en). `schedulelist` already depends on `core:translation`.

| String name | ko | en |
|-------------|----|----|
| `schedule_selection_timing_contentDescription` | 선택한 스케줄의 날짜와 시간 설정 | Set date and time for selected schedules |
| `schedule_selection_complete_contentDescription` | 선택한 스케줄 완료 처리 | Mark selected schedules as completed |
| `schedule_selection_tag_contentDescription` | 선택한 스케줄의 태그 설정 | Edit tags of selected schedules |
| `schedule_selection_delete_contentDescription` | 선택한 스케줄 삭제 | Delete selected schedules |

## Tasks
1. In `core:designsystem`, create the three `ic_check_circle_24.webp` files with the script above (its `render "$DONE_PATH"` calls), delete the three `ic_done_all_24.webp` files, and change the reference in `ScheduleListBottomAppbar.kt` (D-2).
   - **Verify**: the Pillow check passes for `ic_check_circle_24`; `grep -r ic_done_all_24 --include="*.kt" --include="*.xml" .` finds nothing; `./gradlew :core:component:schedulelist:assembleDebug`.
2. Replace the three `ic_schedule_select_on.webp` files in `core:component:schedulelist` using the same script (D-1).
   - **Verify**: the Pillow check passes for all six files.
3. Add the `bitmap` tint to `checkbox_schedule_select_selector.xml`.
   - **Verify**: `./gradlew :core:component:schedulelist:assembleDebug`
4. Add the four strings (ko, en) and wire them, with `role = Role.Button`, into `ScheduleListBottomAppbar.kt`.
   - **Verify**: `./gradlew :core:component:schedulelist:assembleDebug`; the file has no `contentDescription = null`.
5. Run the build and unit tests for the changed modules.
   - **Verify**: `./gradlew :core:designsystem:testDebugUnitTest :core:translation:testDebugUnitTest :core:component:schedulelist:testDebugUnitTest :app:assembleDebug`
6. Run the UI QA below on a physical device.
   - **Verify**: every row of the UI QA table passes.

Tasks 1 and 4 both edit `ScheduleListBottomAppbar.kt`; otherwise tasks 1-4 are independent. Task 3 only looks right once Task 2 is done.

## Verification

testStrategy: unit+ui

The changes touch Compose (`ScheduleListBottomAppbar`) and a drawable used by the item layouts, so UI QA is needed on top of unit tests.

### Unit
No new unit tests: the change is images, one drawable XML, strings, one resource reference, and two Compose semantics arguments, with no logic to test. The existing tests of the changed modules must still pass (Task 5).

### UI QA (Maestro MCP, `mcp__maestro__*`)
**Preconditions**
- There is no emulator on this Mac. A physical device must be connected (`mcp__maestro__list_devices`). No device was connected when this plan was written. Without one, report the UI QA as not run; do not mark it passed.
- Install with `./gradlew :app:installDebug` (`com.nlab.reminder.debug`).
- The device may hold real data. Do not use `clearState`, do not uninstall, and do not tap the four action buttons while rows are selected.
- At least two schedules must exist in the "All" list. If there are none, ask the user before creating any.
- Record the device's night mode (`adb shell cmd uimode night`) before switching it, and restore it afterwards.

**Flow**: launch the app, open "전체 / All", tap the more button, tap "플랜 선택 / Select plans", then capture with zero rows selected and again with one row selected. Run it once in dark and once in light (`adb shell cmd uimode night yes` / `no`). The "All" screen uses the `Point3` list theme, so it also covers "stays `point1` for every list theme".

| Check | How | Requirement |
|-------|-----|-------------|
| "Complete all" is a circle outline with a check, sized in line with the other three | `take_screenshot` | FR-1 |
| Bar tint is `content2Hint` with nothing selected, `point1` with a selection | `take_screenshot` | FR-1 |
| Selected row: filled `point1` circle, background visible through the check. Unselected row: grey ring | `take_screenshot` | FR-5 |
| Calendar settings, tag, delete look as before | `take_screenshot` against the mockup | FR-2..4 |
| Each of the four buttons exposes its description in the device's language | `inspect_screen` | FR-6 |

**Left to the user**: listening to the four descriptions with TalkBack. `inspect_screen` shows the exposed text, not the spoken announcement.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-11 | Initial draft | requirements.md, mockup/selection-bottom-bar.html, code and tool check |
| 2026-12-11 | Assumptions resolved as D-1..D-3; the new icon is named `ic_check_circle_24` and the old files are removed | User decision at plan review |
