# Requirements Analysis: [Design] Fix selection mode bottom app bar icons (#803)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/803
- Parent issue: #601
- Labels: Design, Feature
- Created: 2026-05-31
- Last Updated: 2026-12-11
- Analysis Baseline: 2026-05-31T04:38:35Z

## Background and Problem
The icons in the selection mode bottom app bar look strange. They represent calendar settings, complete all schedules, tags, and delete. The "complete all schedules" icon (`ic_done_all_24.webp`) in particular needs to be modified.

The issue references [a comment on #761](https://github.com/skaengus2012/REMINDER_ANDROID/issues/761#issuecomment-4555104372), where the same four icons were reported as looking strange on a device ("offline"), with a screenshot.

## Goals
The icons in the selection mode bottom app bar look correct, and the "complete all" action uses the same check shape (circle + check) as the selected mark on each row.

Adopted design: [mockup/selection-bottom-bar.html](mockup/selection-bottom-bar.html).

## Scope
### In Scope
- Modify the "complete all schedules" icon (`ic_done_all_24.webp`).
- Verify the calendar settings, tag, and delete icons in the same bar, and fix the ones that look incorrect.
- Change the selected mark on schedule rows in selection mode to match the new "complete all" icon.

### Out of Scope
- Changing the unselected mark (grey ring) and the completion mark (ring + dot) on schedule rows.
- Changing the calendar settings, tag, and delete icons.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | The "complete all schedules" icon is changed from `done_all` to a circle outline with a check mark. | Body (Needs); User decision (2026-12-10) |
| FR-2 | The calendar settings icon in the selection mode bottom app bar is verified, and fixed if it looks incorrect. | Body (Needs) |
| FR-3 | The tag icon in the selection mode bottom app bar is verified, and fixed if it looks incorrect. | Body (Needs) |
| FR-4 | The delete icon in the selection mode bottom app bar is verified, and fixed if it looks incorrect. | Body (Needs) |
| FR-5 | The selected mark on a schedule row is a filled `point1` circle with the check cut out (the background shows through), replacing the blue image. It stays `point1` for every list theme. | User decision (2026-12-10) |
| FR-6 | The four buttons in the selection mode bottom app bar each have a `contentDescription`, using the texts proposed in the mockup. | User decision (2026-12-11) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | The new icon assets carry no color of their own; all color comes from tint. | User decision (2026-12-10) |
| NFR-2 | The new "complete all" icon stays in webp, provided in `drawable-xhdpi`, `drawable-xxhdpi`, and `drawable-xxxhdpi`; it is not converted to a vector drawable. | User decision (2026-12-11) |

## Acceptance Criteria
- [ ] The "complete all" button shows a circle outline with a check mark, tinted `point1` when enabled and `content2Hint` when disabled.
- [ ] A selected row shows a filled `point1` circle with a cut-out check; an unselected row keeps the grey ring.
- [ ] The calendar settings, tag, and delete icons are unchanged.
- [ ] Each of the four bottom bar buttons is announced with its description by a screen reader.
- [ ] Both light and dark themes match the mockup on a device.

## Impact
Confirmed from the code:
- Icon assets in `core/designsystem/src/main/res/`, each provided as webp in `drawable-xhdpi`, `drawable-xxhdpi`, and `drawable-xxxhdpi` (no vector version):

  | Function | Resource |
  |----------|----------|
  | Calendar settings | `ic_calendar_clock_24` |
  | Complete all schedules | `ic_done_all_24` |
  | Tag | `ic_hash_tag_24` |
  | Delete | `ic_trash_24` |

- The only code usage of these four resources is `core/component/schedulelist/src/main/kotlin/com/nlab/reminder/core/component/schedulelist/ui/bottomappbar/ScheduleListBottomAppbar.kt`, which draws each at 24dp with a tint (`point1` when enabled, `content2Hint` when disabled). Replacing the assets does not require changes to other screens.
- The icons were added by #761 (commit `7bee2668`).
- The selected mark is `ic_schedule_select_on.webp` (blue; `drawable-xhdpi`, `xxhdpi`, `xxxhdpi`) in `core/component/schedulelist`, referenced by `checkbox_schedule_select_selector.xml`. The unselected state of that selector is `checkbox_schedule_off`.
- On a Pixel 6 (dark theme) the calendar settings, tag, and delete icons matched each other in size and stroke weight; `done_all` looked noticeably smaller and flatter.

## Open Questions
None.

## Conflicts and Notes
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
