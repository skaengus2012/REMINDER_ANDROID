# Plan: [Design] Change tag colors in ScheduleList (#804)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/804
- Requirements: docs/spec/issue804/requirements.md
- Created: 2026-12-11
- Last Updated: 2026-12-11

## Context/Goals
Tags on `ScheduleList` rows are drawn in `#60B190` in both themes, which looks too dark on the light theme. Use `#4FC498` on the light theme and keep `#60B190` on the dark theme. Visual reference: [mockup/schedulelist-tag-color.html](mockup/schedulelist-tag-color.html).

## Requirements
FR-1 to FR-4 of [requirements.md](requirements.md).

## Architecture/Design
- Keep using the existing `point_1_sub` attribute and `point1Sub` property. `TagStyleSpan` is the only reader, so no other screen changes, and no layout or span code changes.
- Make the color theme dependent, following the other themed colors:
  - XML: `point_1_sub_light` and `point_1_sub_dark` in `colors.xml`, assigned to `point_1_sub` by `Theme.Reminder.App` in `values/themes.xml` and `values-night/themes.xml`.
  - Compose: `Point1SubLight` and `Point1SubDark` in `Color.kt`, assigned by `LightPlaneatColorScheme` and `DarkPlaneatColorScheme`.

## Tasks
1. Split the color into light `#4FC498` and dark `#60B190` in XML and Compose.
   - **Verify**: `./gradlew :core:designsystem:assembleDebug` passes.
2. Check the tag color on a physical device in both themes.
   - **Verify**: on a row with tags, the tags are drawn in `#4FC498` on light and `#60B190` on dark.

## Verification
testStrategy: unit

- A color value has no behavior to unit test, so no test is added. `./gradlew :core:designsystem:test` is run for the changed module.
- The device check is manual (one physical device; no emulator).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-11 | Initial draft, written after Task 1 was already done | requirements.md |
| 2026-12-11 | Color changed from `#4F987A` to `#60B190` in the goals and tasks | requirements.md FR-4 |
| 2026-12-11 | Per-theme colors: light changed to `#4FC498`, dark `#60B190` kept | requirements.md FR-3, FR-4 |
