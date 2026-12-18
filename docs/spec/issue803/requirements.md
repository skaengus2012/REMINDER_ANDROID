# Requirements Analysis: [Design] Fix selection mode bottom app bar icons (#803)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/803
- Parent issue: #601
- Labels: Design, Feature
- Created: 2026-05-31
- Last Updated: 2026-12-13
- Analysis Baseline: 2026-05-31T04:38:35Z

## Background and Problem
The icons in the selection mode bottom app bar look strange. They represent calendar settings, complete all schedules, tags, and delete. The "complete all schedules" icon (`ic_done_all_24.webp`) in particular needs to be modified.

After the first design (circle + check) was merged, the issue author commented ([#803 comment, 2026-12-12](https://github.com/skaengus2012/REMINDER_ANDROID/issues/803#issuecomment-7661090363)) that the new "complete all" icon is easily mistaken for "select all": the check on each row means selection mode, so a bottom bar icon with the same circle + check shape reads as "select all", while its role is "complete all". The author asked to review the shape again. See FR-7, FR-8, and the 2026-12-13 rows in Change History.

The issue references [a comment on #761](https://github.com/skaengus2012/REMINDER_ANDROID/issues/761#issuecomment-4555104372), where the same four icons were reported as looking strange on a device ("offline"), with a screenshot.

## Goals
The icons in the selection mode bottom app bar look correct, and the "complete all" icon can no longer be mistaken for "select all". The icon is drawn from the same ring + dot as the row completion mark, as a list of two items, so it reads as "complete the items". The four bottom bar icons share one size rule (Material keyline) and one stroke weight.

Adopted design (2026-12-13): [mockup/selection-bottom-bar.html](mockup/selection-bottom-bar.html). The earlier circle + check design (2026-12-10) is superseded for the bottom bar (FR-1); the row selected mark is unchanged (FR-5).

## Scope
### In Scope
- Modify the "complete all schedules" icon (originally `ic_done_all_24.webp`; the first design replaced it with `ic_check_circle_24`, which this revision replaces again).
- Redraw the calendar settings icon so it is centered in the Material keyline and uses the shared stroke weight (FR-8).
- Verify the tag and delete icons in the same bar (kept unchanged).
- Change the selected mark on schedule rows in selection mode (FR-5, already implemented, kept as is).

### Out of Scope
- Changing the unselected mark (grey ring), the completion mark (ring + dot), and the selected mark on schedule rows (user decision, 2026-12-13).
- Changing the tag and delete icons.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | ~~The "complete all schedules" icon is changed from `done_all` to a circle outline with a check mark.~~ Dropped (2026-12-13): the check made it read as "select all". Replaced by FR-7. | Body (Needs); User decision (2026-12-10); superseded by the comment of 2026-12-12 |
| FR-2 | The calendar settings icon in the selection mode bottom app bar is verified, and fixed if it looks incorrect. Result: it is off-center and runs past the keyline, so it is redrawn (FR-8). | Body (Needs); measurement (2026-12-13) |
| FR-3 | The tag icon in the selection mode bottom app bar is verified, and fixed if it looks incorrect. | Body (Needs) |
| FR-4 | The delete icon in the selection mode bottom app bar is verified, and fixed if it looks incorrect. | Body (Needs) |
| FR-5 | The selected mark on a schedule row is a filled `point1` circle with the check cut out (the background shows through), replacing the blue image. It stays `point1` for every list theme. | User decision (2026-12-10) |
| FR-6 | The four buttons in the selection mode bottom app bar each have a `contentDescription`, using the texts proposed in the mockup. | User decision (2026-12-11) |
| FR-7 | The "complete all" icon is two items, each a ring with an inner dot (the row completion mark) followed by text bars: one bar for the first item, two bars (title and subtitle) for the second. It has no check mark and no filled circle. | User decision (2026-12-13) after comparing mockups |
| FR-8 | The calendar settings icon is redrawn: same calendar with a clock badge, centered in the keyline (visible area 2 to 22dp), stroke 1.5dp. | User decision (2026-12-13) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | The new icon assets carry no color of their own; all color comes from tint. | User decision (2026-12-10) |
| NFR-2 | The "complete all" icon (and the redrawn calendar icon) stay in webp, provided in `drawable-xhdpi`, `drawable-xxhdpi`, and `drawable-xxxhdpi`; they are not converted to vector drawables. | User decision (2026-12-11); extended to the calendar icon as an assumption (see Open Questions) |
| NFR-3 | The four bottom bar icons share one rule: a 24dp canvas, visible area inside the 2dp padding (the 20x20 Material keyline), stroke weight 1.5dp. The tag and delete icons already meet it. | User decision (2026-12-13); measurement of the existing icons |

## Acceptance Criteria
- [ ] The "complete all" button shows two ring + dot items, with one text bar beside the first and two beside the second (no check mark), tinted `point1` when enabled and `content2Hint` when disabled.
- [ ] The calendar settings icon is centered in the keyline and its stroke is as heavy as the other bottom bar icons.
- [ ] A selected row shows a filled `point1` circle with a cut-out check; an unselected row keeps the grey ring.
- [ ] The tag and delete icons are unchanged.
- [ ] Each of the four bottom bar buttons is announced with its description by a screen reader.
- [ ] Both light and dark themes match the mockup on a device.

## Impact
Confirmed from the code:
- Icon assets in `core/designsystem/src/main/res/`, each provided as webp in `drawable-xhdpi`, `drawable-xxhdpi`, and `drawable-xxxhdpi` (no vector version):

  | Function | Resource |
  |----------|----------|
  | Calendar settings | `ic_calendar_clock_24` |
  | Complete all schedules | `ic_done_all_24` (replaced by `ic_check_circle_24` in the first design; replaced again by this revision) |
  | Tag | `ic_hash_tag_24` |
  | Delete | `ic_trash_24` |

- The only code usage of these four resources is `core/component/schedulelist/src/main/kotlin/com/nlab/reminder/core/component/schedulelist/ui/bottomappbar/ScheduleListBottomAppbar.kt`, which draws each at 24dp with a tint (`point1` when enabled, `content2Hint` when disabled). Replacing the assets does not require changes to other screens.
- The icons were added by #761 (commit `7bee2668`).
- The selected mark is `ic_schedule_select_on.webp` (blue; `drawable-xhdpi`, `xxhdpi`, `xxxhdpi`) in `core/component/schedulelist`, referenced by `checkbox_schedule_select_selector.xml`. The unselected state of that selector is `checkbox_schedule_off`.
- On a Pixel 6 (dark theme) the calendar settings, tag, and delete icons matched each other in size and stroke weight; `done_all` looked noticeably smaller and flatter.
- Measured on the xxxhdpi files (2026-12-13), visible area and stroke: calendar settings x 3 to 23, y 2 to 23 (center 13, 12.5, past the 2 to 22 keyline on the right and bottom), tag x 3 to 21, y 4 to 20, delete x 4 to 20, y 3 to 21, and all three use a 1.5dp stroke.

## Open Questions
- Resource name of the new "complete all" image. Proposal: `ic_complete_all_24` (the name `ic_check_circle_24` no longer describes it). Not decided.
- NFR-2 (keep webp) was decided for the "complete all" icon only. Keeping the redrawn calendar icon in webp is an assumption.

## Conflicts and Notes
- The first design (circle + check for both the bottom bar and the selected mark) was merged before the 2026-12-12 comment. The code on `epic/issue601` therefore still contains `ic_check_circle_24` in the bottom bar; this revision replaces it. FR-5 stays as implemented.
- The row completion mark (ring + dot) was judged to look like a record button when used alone as the bottom bar icon, and three or more small rings stacked together were judged unpleasant (trypophobia). Hence two items, with bars, at keyline size.
- On #761, the comment referenced by the body was followed by one showing the app's complete/incomplete radio buttons and one linking to `ic_done_all_24.webp`. #803 does not reference the radio button comment, so matching its style is not recorded as a requirement.
- The screenshots attached to the #761 comments were not viewed during this analysis.
- The issue has no comments of its own. The body names only the `drawable-xhdpi/` path, while the same icon also exists in `drawable-xxhdpi/` and `drawable-xxxhdpi/`. Devices at those densities use those files, so they need the same change.
- The issue asks only for bottom bar icons. The row selected mark (FR-5) was added by the user's decision after comparing mockups.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-10 | Initial draft | Body, comment on #761 referenced by the body |
| 2026-12-10 | Adopted the "circle + check" design: FR-1 made concrete, FR-5 added. Resolved: what looked wrong (`done_all` is smaller and flatter than its neighbours), who provides artwork (drawn for the mockup), and the other three icons (checked on a device, kept) | User decision after mockup review |
| 2026-12-10 | Resolved: the selected mark stays `point1` and does not follow the `point2`/`point3` list themes | User decision |
| 2026-12-10 | Added NFR-1 (tint only). FR-5: the check is now cut out instead of white, so it is white-looking in light theme and black-looking in dark theme | User decision (tint) and its consequence in the mockup |
| 2026-12-11 | Added FR-6 (button descriptions) and NFR-2 (keep webp). Both open questions resolved | User decision |
| 2026-12-13 | After the issue author's comment (2026-12-12) that the check on the bottom bar reads as "select all": FR-1 dropped and replaced by FR-7 (two ring + dot items with text bars); FR-8 added (redraw the calendar icon, off-center by measurement); NFR-3 added (keyline and stroke rule); scope narrowed so the row marks are explicitly unchanged; two open questions recorded | Comment on #803 (2026-12-12); user decisions in the mockup review (2026-12-13) |
| 2026-12-13 | FR-7 text bars changed from two bars on each item to one bar on the first item and two on the second (the symmetric version looked too busy) | User decision (2026-12-13) |
| 2026-12-14 | FR-7 shape detail: after a review comment on the gap between the two items, the gap shrinks from 2.6 to 1.6 and the rings grow so the icon still fills the 20x20 keyline (NFR-3); the ring-to-dot padding widens from 0.75 to 1.0 | User decision (2026-12-14) after mockup review |
