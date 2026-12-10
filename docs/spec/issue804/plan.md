# Plan: [Design] Change tag colors in ScheduleList (#804)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/804
- Requirements: docs/spec/issue804/requirements.md
- Created: 2026-12-11
- Last Updated: 2026-12-11

## Context/Goals
Tags on `ScheduleList` rows are drawn in a light mint (`#7FD4AE`) that stands out too much. Change it to `#60B190`, the same in both themes. Visual reference: [mockup/schedulelist-tag-color.html](mockup/schedulelist-tag-color.html).

## Requirements
FR-1 to FR-4 of [requirements.md](requirements.md).

## Architecture/Design
- Change the value of the existing `point_1_sub` / `Point1Sub` color instead of adding a tag-specific token. `TagStyleSpan` is its only reader, so no other screen changes, and no layout or span code changes.
- The color is defined twice (`colors.xml` for views, `Color.kt` for Compose, kept in sync by convention). Change both.
- No night variant: the same value serves both themes (FR-3).

## Tasks
1. Set `point_1_sub` in `core/designsystem/src/main/res/values/colors.xml` and `Point1Sub` in `core/designsystem/src/main/kotlin/com/nlab/reminder/core/designsystem/compose/theme/Color.kt` to `#60B190`.
   - **Verify**: `./gradlew :core:designsystem:assembleDebug` passes, and a search for `7FD4AE` finds nothing in `core/`.
2. Check the tag color on a physical device.
   - **Verify**: on a row with tags, the tags are drawn in `#60B190`.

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
