# Plan: [Task] Remove legacy View-based code in app module (#947)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/947
- Requirements: docs/spec/issue947/requirements.md
- Created: 2026-12-13
- Last Updated: 2026-12-13

## Context/Goals
The `app` module still holds the old View-based All-schedule screen. Nothing reaches it, but it keeps the View list stack (`RecyclerView`, `Fragment`, ConstraintLayout) as `app` dependencies, and the CardView dependency is already unused. Remove it and everything only it used, with no change to runtime behavior or visuals.

## Requirements
FR-1 to FR-5 and NFR-1 of [requirements.md](requirements.md), with the Gate 1 answers to OQ-1 to OQ-4.

## Architecture/Design
- Pure deletion. No new code, and no file outside `app` changes.
- Keep the five resources that override `core:designsystem` / `core:component:schedulelist` (OQ-1, OQ-2, OQ-4):
  - `values/dimens.xml` keeps only `schedule_checkbox_touchable_size` (52dp), `schedule_check_size` (22dp) and `schedule_check_external_dither` (1.5dp).
  - `drawable-xxxhdpi/` keeps only `ic_brand_splash.webp`, `ic_drag_handle.png` and `ic_schedule_link_error.png`.
- Delete whole files when nothing is left in them: `values/ids.xml` (all four ids unused) and `values-land/dimens.xml` (its only entry is `schedule_dragged_hotspot_height`).
- The four dependencies stay in the APK through `core:component:schedulelist`, which declares them as `implementation`. Removing them from `app` only shrinks `app`'s compile classpath.
- One commit per task group, using the repo convention `Refactor #947 - <subject>`, after a `Docs #947 - Add requirements and plan` commit.

## Tasks
1. Delete the 16 dead Kotlin files (FR-1):
   - `app/src/main/java/com/nlab/reminder/core/schedule/ui/` (5 files)
   - `core/schedule/state/SelectedAction.kt`
   - `domain/feature/schedule/all/` (7 files) and `domain/feature/schedule/all/ui/AllScheduleFragment.kt`
   - `domain/common/android/view/LoadingFlow.kt` and `domain/common/android/view/recyclerview/SimpleLayoutAdapter.kt`
   - **Verify**: the files are gone, empty parent directories are gone, and `grep -rn` for each deleted class name outside `docs/` finds nothing.
2. Delete the dead layouts and drawables (FR-2, FR-3, OQ-3): `layout/fragment_all_schedule.xml`, `layout/view_item_empty.xml`, the five `drawable/checkbox_schedule*.xml`, and `drawable-xxxhdpi/{ic_selection_check_on,ic_schedule_browser,ic_trash}.png`.
   - **Verify**: `grep -rn` for each deleted resource name (`R.<type>.<name>` and `@<type>/<name>`) across all modules finds nothing that resolves to a deleted `app` resource.
3. Trim value resources (FR-4, OQ-1, OQ-2): delete `values/ids.xml` and `values-land/dimens.xml`; reduce `values/dimens.xml` to the three kept entries, keeping its license header.
   - **Verify**: `values/dimens.xml` holds exactly the three entries with unchanged values; `grep -rn` for each removed dimen and id name finds no reference.
4. Remove `libs.androidx.cardview`, `libs.androidx.constaintlayout`, `projects.core.androidx.fragment` and `projects.core.androidx.recyclerview` from `app/build.gradle.kts` (FR-5).
   - **Verify**: no file in `app/src` imports `androidx.cardview`, `androidx.constraintlayout`, `androidx.fragment`, `androidx.recyclerview`, `com.nlab.reminder.core.androidx.fragment` or `com.nlab.reminder.core.androix.recyclerview`.
5. Build and test through CI on the draft PR (NFR-1).
   - **Verify**: the required checks "Build check (debug)" (`./gradlew assembleDebug`) and "Build check (release)" (`jacocoTestReportJvm`, `jacocoTestReportRelease`) pass.

## Verification
testStrategy: unit

- The change only deletes code and resources, so no test is added. `app` has no unit test source set; the existing unit tests of all modules run in the CI release check.
- This environment cannot download the Android SDK, so the build and tests are verified by the PR's CI checks rather than locally.
- No device check is needed: the deleted code is unreachable and every resource override is kept (see the behavior-equivalence check in requirements.md).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-13 | Initial draft | requirements.md (Gate 1 approved) |
