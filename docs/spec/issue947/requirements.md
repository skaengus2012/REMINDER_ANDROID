# Requirements Analysis: [Task] Remove legacy View-based code in app module (#947)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/947
- Parent issue: #932 (task list item; not linked as a GitHub sub-issue)
- Labels: Refactor, Compose
- Created: 2026-12-13
- Last Updated: 2026-12-13
- Analysis Baseline: 2026-12-08T22:48:27Z (issue `updatedAt`; no comments)

## Background and Problem
The `app` module still contains the old View-based All-schedule screen. Most of its bodies are commented out, and nothing references the rest, but it keeps `RecyclerView`, `Fragment` and ConstraintLayout dependencies alive in `app`; the CardView dependency is already unused.

## Goals
Remove the dead View-based All-schedule code and the resources and dependencies that only it used, so `app` no longer depends on the View list stack.

## Scope
### In Scope
- Dead source files, resources and `app` dependencies listed in the issue.
### Out of Scope
- The View-based schedule list in `core:component:schedulelist` (removed later by #969).
- View theme cleanup (`style*.xml`, `google.material`), a follow-up outside #932 (D16 in #932).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | Delete the dead files under `app/src/main/java/com/nlab/reminder/domain/feature/schedule/all/**`, `core/schedule/ui/**`, `core/schedule/state/SelectedAction.kt`, `domain/common/android/view/**` (16 files). | Body |
| FR-2 | Delete `res/layout/fragment_all_schedule.xml` and `res/layout/view_item_empty.xml`. | Body |
| FR-3 | Delete the unused `checkbox_schedule*` drawables. | Body |
| FR-4 | Delete the `values/ids.xml`, `values/dimens.xml` and `values-land/dimens.xml` entries that only these files used. | Body |
| FR-5 | Remove `libs.androidx.cardview`, `libs.androidx.constaintlayout`, `projects.core.androidx.fragment`, `projects.core.androidx.recyclerview` from `app/build.gradle.kts`. | Body |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | `./gradlew :app:assembleDebug` passes. | Body |

## Acceptance Criteria
- [ ] The 16 files in FR-1 no longer exist.
- [ ] The two layouts and the `checkbox_schedule*` drawables in `app` no longer exist.
- [ ] `ids.xml` / `dimens.xml` entries used only by the deleted files are gone.
- [ ] The four dependencies are gone from `app/build.gradle.kts`.
- [ ] `./gradlew :app:assembleDebug` passes.

## Impact
Confirmed in the code on `epic/issue932` @ `67196cd`:
- FR-1: exactly 16 `.kt` files match the four paths. No class declared in them is referenced from any other file in the repository.
- FR-2: `fragment_all_schedule.xml` is referenced by nothing; `view_item_empty.xml` only by `AllScheduleFragment.kt` (deleted).
- FR-3: the five `drawable/checkbox_schedule*.xml` files reference only each other; nothing else references them.
- FR-4, `values/ids.xml`: all four `tag_schedule_item_touch_callback_*` ids are unreferenced.
- FR-4, `values/dimens.xml` and `values-land/dimens.xml`: every entry is unreferenced or referenced only by deleted files, **except** three that the `core:component:schedulelist` module also defines, so the `app` value overrides the library value at resource merge time:
  - `schedule_checkbox_touchable_size`: `app` 52dp, `schedulelist` 50dp (used by the schedule list content, form, footer form and mirror layouts and `ContentSelectionAnimDelegate`). **Different value.**
  - `schedule_check_size`: 22dp in both.
  - `schedule_check_external_dither`: 1.5dp in both.
- FR-5: no other source or resource in `app/src/main` uses `RecyclerView`, `Fragment`, ConstraintLayout or CardView.
- Not listed in the issue: `app/src/main/res/drawable-xxxhdpi/` holds five PNGs.
  - `ic_selection_check_on.png`: used only by `checkbox_schedule_selection.xml` (deleted by FR-3).
  - `ic_schedule_browser.png`, `ic_trash.png`: unreferenced.
  - `ic_drag_handle.png`, `ic_schedule_link_error.png`: the same names exist in `core:designsystem` and `core:component:schedulelist` (webp), so the `app` copies override the library images on xxxhdpi devices.

### Behavior-equivalence check
Removal under the recommended answers (keep the three overriding dimens and the two overriding PNGs) leaves runtime behavior and visuals unchanged:
- Entry points: `app/src/main/AndroidManifest.xml` declares only `.apps.ui.MainActivity`, `.PlaneatApplication` and startup initializers; `app/src/debug/AndroidManifest.xml` only debug initializers. `app` has no navigation resources. No file outside the deleted paths names any deleted class or layout, as code or as a string (only prose in `docs/spec/issue679/*.md`). No ProGuard rule names them.
- Hilt: only `AllScheduleFragment` (`@AndroidEntryPoint`) generates Hilt code today; `AllScheduleViewModel`, `AllScheduleEpic`, `AllScheduleReducer` and `AllScheduleInterceptor` are inside block comments. Nothing references the fragment, so removing its generated code leaves the remaining graph unchanged.
- Resource names: the deleted layout, drawable, id and dimen names exist only in `app`. The `schedulelist` ids (`tag_schedule_item_touch_callback_{user_swiping_dx,swiping_pivot_x,clamp_animator,scale_on_dragging}`) and drawables (`checkbox_schedule_{check_*,off,add,select_selector}`) have different names, so no library resource is currently overridden by a deleted one. The only overrides are the three dimens and two PNGs above.
- Themes: `values*/themes.xml` use no CardView or ConstraintLayout attributes.
- Dependencies: after removal, no `app` source (main, debug, androidTest) imports `androidx.fragment`, `androidx.recyclerview`, ConstraintLayout, CardView or the `core:androidx:fragment` / `core:androidx:recyclerview` modules. `MainActivity` uses only `ScheduleListHolderActivity` (a `FrameLayout` API) from `schedulelist`. `core:component:schedulelist` still declares all four as `implementation`, so they remain in the APK at runtime.
- Config: `compose_compiler_stability.conf` and `codecov.yml` name none of the deleted classes.
- Limits: no local Gradle build is possible in this environment, so CI's debug and release build checks confirm compilation; resources inside third-party AARs were not inspected.

## Open Questions
Resolved at Gate 1 (2026-12-13, user approved the recommended answers):
- **OQ-1** Keep `schedule_checkbox_touchable_size` (52dp) in `app/values/dimens.xml`, so the touch area stays the same.
- **OQ-2** Keep `schedule_check_size` and `schedule_check_external_dither` in `app/values/dimens.xml` with the OQ-1 entry. These three are the only entries left.
- **OQ-3** Delete `ic_selection_check_on.png`, `ic_schedule_browser.png` and `ic_trash.png`.
- **OQ-4** Keep `ic_drag_handle.png` and `ic_schedule_link_error.png`, so xxxhdpi images stay the same.

## Conflicts and Notes
No conflicts, since the issue has no comments. The body says the dimens entries to delete are those "that only these files used"; under that wording the three overriding entries in OQ-1 and OQ-2 are still used by the schedule list and would stay.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-13 | Initial draft | Body |
| 2026-12-13 | Added behavior-equivalence check | Code review |
| 2026-12-13 | Resolved OQ-1 to OQ-4 with the recommended answers | User (Gate 1) |
| 2026-12-13 | Corrected the Hilt and background notes (only the fragment is live) | Review round 1 |
| 2026-12-13 | Corrected CardView note and usage list of `schedule_checkbox_touchable_size` | Review round 2 |
