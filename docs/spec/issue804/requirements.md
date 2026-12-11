# Requirements Analysis: [Design] Change tag colors in ScheduleList (#804)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/804
- Parent issue: #601
- Labels: Design, Feature
- Created: 2026-05-31
- Last Updated: 2026-12-11
- Analysis Baseline: 2026-12-11T07:01:21Z

## Background and Problem
The current tag colors in `ScheduleList` are too bright and overly conspicuous. The first issue comment is a screenshot of one schedule row with light green tags after the date. A [later comment](https://github.com/skaengus2012/REMINDER_ANDROID/issues/804#issuecomment-7612808792) reports that the first change (`#60B190` in both themes) looks too dark on the light theme.

## Goals
The tag colors in `ScheduleList` are less bright and visually balanced with the rest of the row.

Adopted design: [mockup/schedulelist-tag-color.html](mockup/schedulelist-tag-color.html), shown on a full screen in [mockup/all-screen.html](mockup/all-screen.html).

## Scope
### In Scope
- The text color of tags on `ScheduleList` rows.

### Out of Scope
- Tag text size and weight.
- Tag colors outside `ScheduleList` (`TagCard` uses its own tokens).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | Tags on `ScheduleList` rows are less bright and more visually balanced than before. | Body |
| FR-2 | The tag color is in the green family, a variation of the point color. | User (chat, 2026-12-11) |
| FR-3 | The tag color is set per theme: only the light theme is adjusted, and the dark theme is kept. | Comment, user chat (2026-12-11) |
| FR-4 | The tag color is `#4FC498` on the light theme and `#60B190` on the dark theme. | User (chat, 2026-12-11) |

## Non-Functional Requirements
N/A

## Acceptance Criteria
- [ ] Tags on `ScheduleList` rows are drawn in `#4FC498` on the light theme and `#60B190` on the dark theme.
- [ ] The XML colors (`point_1_sub_light`, `point_1_sub_dark`) and the Compose colors (`Point1SubLight`, `Point1SubDark`) hold the same values.

## Impact
- `core/designsystem`: `res/values/colors.xml`, `res/values/themes.xml`, `res/values-night/themes.xml`, `compose/theme/Color.kt` and `compose/theme/ColorScheme.kt` (`point1Sub` becomes theme dependent).
- `core/component/schedulelist`: `TagStyleSpan` in `TagsStyles.kt` reads the `point_1_sub` theme attribute and needs no change. It is the only reader of this color found in the code; the Compose property `point1Sub` has no reader.

## Open Questions
- None.

## Conflicts and Notes
- The reference screenshot, shared by the user in chat, shows a dark screen of another reminder app. Its accent is blue (`#098BFF`) and its tag is a lower-chroma blue (`#6E86BC`) of about the same lightness. The same relationship applied to this app's point color (mint) gives the family of the adopted green. `#4F987A`, at the lightness of the reference tag, was tried first and judged too dark on the light theme, so a lighter step was adopted. Both values were sampled from the image and are approximate.
- Contrast against the list background: `#4FC498` is 2.2:1 on white and `#60B190` is 8.2:1 on black (before this issue, `#7FD4AE`: 1.8:1 and 11.9:1). On white it stays below the 4.5:1 WCAG AA level for small text; this was accepted with the choice of FR-4.
- `#4FC498` has about the lightness of the other light candidates but more chroma, to remove the dull look of `#60B190` on white.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-11 | Initial draft, written after the color value was already changed | Body, comment, user chat |
| 2026-12-11 | FR-4 changed from `#4F987A` to `#60B190`: too dark on the light theme | User chat |
| 2026-12-11 | FR-3 and FR-4 changed to per-theme colors: light `#4FC498`, dark `#60B190` kept | Comment, user chat |
