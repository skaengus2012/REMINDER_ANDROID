# Plan: [Task] Split core:androidx:compose into thin wrapper modules and move design-system components into core:designsystem (#998)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/998
- Requirements: docs/spec/issue998/requirements.md
- Created: 2026-12-15
- Last Updated: 2026-12-17

## Context/Goals
`:core:androidx:compose` depends on `:core:designsystem`, so `:core:designsystem` cannot use the shared `@Previews` or any Compose helper in that module without a cycle. The module also mixes design-system components (`ColorPressButton`, `IconButton`, `HeadBlurLayer`) with plain Compose helpers and an app-wide CompositionLocal (`LocalTimeZone`).

Goal: make `core:androidx:*` thin androidx wrappers that depend on neither `:core:designsystem` nor any domain module, and move everything that needs the design system out of it. Target arrows: `core:component:* -> core:ui | core:designsystem | core:androidx:*`, `core:designsystem -> core:androidx:*`, `core:ui -> core:androidx:* | core:kotlinx:*`. This is a module-structure refactor: no runtime behaviour change (NFR-1), except the accessibility fixes and the wrapper cleanup added later (FR-19 to FR-23).

## Requirements
Implements FR-1 to FR-24, NFR-1 to NFR-5 and the Acceptance Criteria of `requirements.md` (the Decisions section there wins over the issue body). Not repeated here; the sections below only record how each is realised.

Out of scope (unchanged from requirements): `testTagsAsResourceId` switch, `epic/issue601` content (`bottomappbar`, `ClearableCompletedSubHeadlineViewHolder`, `rememberAccumulatedStateStream`), the `core.androix.recyclerview` typo, `PlaneatButton` redesign, `.claude/worktrees/ping-f0db35`.

## Architecture/Design

### Final module layout
| Module | Gradle accessor | Contents | Dependencies |
|--------|-----------------|----------|--------------|
| `:core:androidx:compose:ktx` | `projects.core.androidx.compose.ktx` | `ThrottleClick.kt`, `DelayedContent.kt`, `TextFieldValues.kt`, `ButtonBackground.kt` (package `...compose.ui`), `runtime/IdentityList.kt` (package `...compose.runtime`) | plugins `nlab.android.library` + `nlab.android.library.compose`; `core.kotlin`, `core.kotlinx.coroutinesAndroid`, `material3`. No `designsystem`, no `api(core.kotlinx.datetime)` |
| `:core:androidx:compose:ui-tooling-preview` | `projects.core.androidx.compose.uiToolingPreview` | `Previews.kt` (package `...compose.ui.tooling.preview`) | same two plugins, no other dependency |
| `:core:ui` | `projects.core.ui` | `LocalTimeZone.kt` (package `com.nlab.reminder.core.ui`) | plugins `nlab.android.library` + `nlab.android.library.compose`; `api(projects.core.kotlinx.datetime)` (public type `ProvidableCompositionLocal<TimeZone>`), no `designsystem` |
| `:core:component:blurlayer` | `projects.core.component.blurlayer` | `HeadBlurLayer.kt` (package `com.nlab.reminder.core.component.blurlayer`) | `designsystem`, `compose:ui-tooling-preview`, `material3`/`foundation` for the preview |
| `:core:designsystem` | unchanged | + `PlaneatButton`, `PlaneatIconButton` (package `...designsystem.component`) | + `implementation(projects.core.androidx.compose.uiToolingPreview)`; no `compose:ktx` |

Packages of files that stay under `com.nlab.reminder.core.androidx.compose.*` do not change, so their importers need no edit. Packages that change: `ColorPressButton` -> `PlaneatButton` and `IconButton` -> `PlaneatIconButton` (`...designsystem.component`), `HeadBlurLayer` (`...core.component.blurlayer`), `LocalTimeZone` (`...core.ui`).

### Convention plugin (`nlab.android.library.component`)
Currently adds `:core:androidx:compose` and `:core:designsystem`. After: replace the first with both `:core:androidx:compose:ktx` and `:core:androidx:compose:ui-tooling-preview` (both `implementation`), keep `:core:designsystem`, foundation and material3. `compose:ktx` must stay, otherwise `throttleClick`, `IdentityList`, `DelayedContent` break in `tag`, `toolbar`, `schedulelist`, `feature:all:impl`, `feature:home:impl` (`feature.impl` plugin applies `component`). See Assumption 1. The plugin does not add `:core:ui` or `:core:component:blurlayer`; only the modules that use them declare them.

### Dependency changes per consumer
| Consumer | Change |
|----------|--------|
| `app` | remove `projects.core.androidx.compose`; add `projects.core.ui` (MainActivity uses only `LocalTimeZone`). `kotlinx.datetime` (PlaneatAppState) must keep resolving; it comes via `core.dataDi`/`core:data` (`api`) and `:core:ui` (`api`); confirm at build time |
| `core:component:schedulelist` | add `projects.core.ui` and `projects.core.component.blurlayer` |
| `feature:home:impl` | add `projects.core.component.blurlayer` (HomeScreen uses `HeadBlurLayer`) |
| `core:designsystem` | add `ui-tooling-preview` |
| `core:component:{tag,toolbar,displayformat,usermessage-eventbus}`, `feature:all:impl` | no explicit change (plugin) |

### Gradle caveats
- After removing `:core:androidx:compose`, the directory `core/androidx/compose/` stays as the implicit parent of `ktx` and `ui-tooling-preview`. Its old `build.gradle.kts`, `src/`, `.gitignore`, `AndroidManifest.xml` must all be removed (a leftover `build.gradle.kts` would be applied to the intermediate project). Each new module gets its own `build.gradle.kts`, `.gitignore` (`/build`) and `src/main/AndroidManifest.xml` (copy the existing ones).
- Accessors: `projects.core.androidx.compose.ktx` and `projects.core.androidx.compose.uiToolingPreview` (kebab to camel). `projects.core.androidx.compose` itself must no longer be referenced anywhere (`app/build.gradle.kts` line 61 is the only `.kts` user besides the plugin and `settings.gradle.kts`).
- Use `git mv` for moved files to preserve history; remove `.DS_Store` leftovers only if tracked.
- `settings.gradle.kts` keeps alphabetical order in its `include(...)` list: replace `:core:androidx:compose` with `:core:androidx:compose:ktx` and `:core:androidx:compose:ui-tooling-preview`; add `:core:component:blurlayer` (before `currenttime`) and `:core:ui`.
- Every new module needs a unique `namespace` (see Question 2) and, if it contains an unused `Previews` consumer, nothing else; `nlab.android.library.compose` already adds `androidx-compose-ui-tooling-preview` and `ui-tooling`.
- `core:ui` and `compose:ktx` have no unit tests; the jacoco plugin is not applied (no tests, consistent with the current `:core:androidx:compose`).

### Preview unification (FR-12)
- 12 hand-written `@Preview` declarations in `PlaneatDialog` (2), `BasePlaneatBottomSheet` (2), `PlaneatBottomSheet` (6), `PlaneatDropdownMenu` (2) become one `@Previews` per preview function (the Light/Dark pairs are covered by `phone` / `phone-dark`). Remove unused `Preview` and `Configuration` imports. `BasePlaneatBottomSheet` previews currently use `widthDp = 800, heightDp = 300`; the shared device spec changes this (accepted in NFR-1; check the preview still renders sensibly).
- `ColorPressButtonPreview` (public, `@Preview` with `UI_MODE_NIGHT_NO`) becomes `private fun PlaneatButtonPreview()` with `@Previews`.

### Call-site changes
- `ColorPressButton` -> `PlaneatButton` (import `com.nlab.reminder.core.designsystem.component.PlaneatButton`): `ScheduleListToolbar`, `TagDialogButtons`, `CompleteButton` (toolbar), `HomeScreen`.
- `IconButton` -> `PlaneatIconButton` (`PlaneatIconButton.kt`, same signature and composition, built on `PlaneatButton`); `MenuButton` in `ScheduleListToolbar` calls it. Its preview is `private`.
- `HeadBlurLayer`: `ScheduleListToolbar`, `HomeScreen` change import to `com.nlab.reminder.core.component.blurlayer.HeadBlurLayer`.
- `LocalTimeZone`: `MainActivity`, `ScheduleListContent` change import to `com.nlab.reminder.core.ui.LocalTimeZone`.

### Accessibility fixes (FR-19 to FR-21)
- `PlaneatIconButton`: `Icon(contentDescription = contentDescription)` and no `onClickLabel`, the usual Material pattern. `clickable` merges the icon's semantics into the button.
- `PlaneatButton`: `modifier.minimumInteractiveComponentSize().clickable(...)`. It reserves at least 48x48dp and centres the content; Compose itself already extends the touch and accessibility bounds of a smaller `clickable`. A parent that fixes a smaller size wins; an odd pixel overflow then shifts the content by 1px, which is why the tag dialog row is raised.
- `TagDialogButtons`: row height 40dp -> 48dp (FR-21), written as `height(IntrinsicSize.Min)` so it follows the buttons' minimum size. Some height is still required: without it the `fillMaxHeight` buttons and divider stretch the dialog to the screen.
- `CompleteButton`: horizontal padding moves from the button modifier to the `Text`, inside the clickable area.

### Wrapper cleanup and clear button name (FR-22 to FR-24)
- `TagCard`: one `Text` with `clip`, `background`, `combinedClickable` and `padding`, replacing `Box` + background `Spacer` + `Text`.
- `PlaneatBottomSheet` button and rename dialog clear button: the modifiers move from the `Surface` to its only child (`Text`, `Image`), and the `Surface` is removed.
- Clear button: `contentDescription` from `content_description_clear_input`; visibility is `textFieldValue.text.isNotEmpty()`.

### Assumptions (implemented as stated)
1. Convention plugin: FR-5 says it adds `ui-tooling-preview`, but `compose:ktx` (`throttleClick`, `IdentityList`, `DelayedContent`) is also used by component and feature modules. Assumption: the plugin keeps adding `compose:ktx` as well.
2. Namespaces of the new modules (not specified). Assumption: `com.nlab.reminder.core.androidx.compose.ktx` for `compose:ktx`, `com.nlab.reminder.core.androidx.compose.ui.tooling.preview` for `ui-tooling-preview`, `com.nlab.reminder.core.ui` for `:core:ui`, `com.nlab.reminder.core.component.blurlayer` for `blurlayer`.
3. Build setup of `:core:component:blurlayer`: apply `nlab.android.library` + `nlab.android.library.compose` with explicit dependencies (as FR-10 lists), instead of the `nlab.android.library.component` plugin (which would also add `compose:ktx`). Assumption: explicit dependencies.
4. `:core:ui` exposes `api(core.kotlinx.datetime)` because `LocalTimeZone` has a public `TimeZone` type argument (requirements say "only what it needs"). Assumption: `api`.

## Tasks
Ordering keeps the old `:core:androidx:compose` alive until the last split step, so each task compiles on its own. Tasks 1 to 5 are additive or move code out of the old module; task 6 removes it.

1. Create `:core:ui` and move `LocalTimeZone`. **[done]**
   - Create `core/ui` (`build.gradle.kts`, `.gitignore`, `AndroidManifest.xml`, namespace `com.nlab.reminder.core.ui`), `git mv` `LocalTimeZone.kt` to `core/ui/src/main/kotlin/com/nlab/reminder/core/ui/` and change its package. Register `:core:ui` in `settings.gradle.kts`. Add `projects.core.ui` to `app` and `core:component:schedulelist`; update the imports in `MainActivity` and `ScheduleListContent`.
   - **Verify**: `./gradlew :core:ui:assembleDebug :core:component:schedulelist:compileDebugKotlin :app:compileDebugKotlin`; `grep -rn "compose.ui.LocalTimeZone" --include=*.kt .` returns nothing outside `.claude/worktrees`.

2. Create `:core:androidx:compose:ui-tooling-preview` and move `@Previews`. **[done]**
   - Create the module (plugins, own namespace, manifest, `.gitignore`), register it in `settings.gradle.kts`, `git mv` `Previews.kt` keeping its package and relative path. Temporarily add `implementation(projects.core.androidx.compose.uiToolingPreview)` to the old `:core:androidx:compose` (its `HeadBlurLayer`/`IconButton` previews use it) and add the same dependency to `nlab.android.library.component` and `core:designsystem`. Remove the temporary old-module dependency in task 6.
   - **Verify**: `./gradlew :core:androidx:compose:ui-tooling-preview:assembleDebug :core:component:tag:compileDebugKotlin :core:component:toolbar:compileDebugKotlin :feature:all:impl:compileDebugKotlin`

3. Replace the 12 hand-written `@Preview` in `:core:designsystem` with `@Previews`. **[done]**
   - Files: `PlaneatDialog`, `BasePlaneatBottomSheet`, `PlaneatBottomSheet`, `PlaneatDropdownMenu`. Merge each Light/Dark pair into one `@Previews`; fix imports.
   - **Verify**: `./gradlew :core:designsystem:compileDebugKotlin`; `grep -rn "@Preview(" core/designsystem/src` returns nothing; `grep -rn "androidx.compose.ui.tooling.preview.Preview$" core/designsystem/src` returns nothing.

4. Move `ColorPressButton` and `IconButton` to `:core:designsystem` as `PlaneatButton` and `PlaneatIconButton`, update call sites. **[done]**
   - `git mv` `ColorPressButton.kt` to `core/designsystem/.../component/PlaneatButton.kt`, rename function (and `InternalColorPressButton` -> `InternalPlaneatButton`), change package, make the preview `private` with `@Previews`, drop `UI_MODE_NIGHT_NO`. Move `IconButton.kt` to `PlaneatIconButton.kt` the same way. Update `ScheduleListToolbar` (incl. `MenuButton`), `TagDialogButtons`, `CompleteButton`, `HomeScreen`.
   - **Verify**: `./gradlew :core:designsystem:compileDebugKotlin :core:component:schedulelist:compileDebugKotlin :core:component:tag:compileDebugKotlin :core:component:toolbar:compileDebugKotlin :feature:home:impl:compileDebugKotlin`; `grep -rnwE "ColorPressButton|IconButton" --include=*.kt . ` returns nothing outside `.claude/worktrees`.

5. Create `:core:component:blurlayer` and move `HeadBlurLayer`. **[done]**
   - Create module (own namespace `com.nlab.reminder.core.component.blurlayer`, manifest, `.gitignore`, dependencies per the table), register it in `settings.gradle.kts`, `git mv` `HeadBlurLayer.kt` and change the package; replace the local `Previews` import usage as needed (package unchanged). Add `projects.core.component.blurlayer` to `core:component:schedulelist` and `feature:home:impl`; update the imports in `ScheduleListToolbar` and `HomeScreen`.
   - **Verify**: `./gradlew :core:component:blurlayer:assembleDebug :core:component:schedulelist:compileDebugKotlin :feature:home:impl:compileDebugKotlin`

6. Create `:core:androidx:compose:ktx` and delete `:core:androidx:compose`. **[done]**
   - Create `core/androidx/compose/ktx` module (`build.gradle.kts` with `core.kotlin`, `core.kotlinx.coroutinesAndroid`, `material3`; own namespace; manifest; `.gitignore`), `git mv` `ThrottleClick.kt`, `DelayedContent.kt`, `TextFieldValues.kt`, `ButtonBackground.kt` and `runtime/IdentityList.kt` preserving paths/packages. Delete the old module's `build.gradle.kts`, remaining `src`, `.gitignore`. In `settings.gradle.kts` replace `:core:androidx:compose` with the two new entries. In `nlab.android.library.component` replace `project(":core:androidx:compose")` with `:core:androidx:compose:ktx`. In `app/build.gradle.kts` remove `projects.core.androidx.compose`.
   - **Verify**: `./gradlew :core:androidx:compose:ktx:assembleDebug :app:compileDebugKotlin`; `grep -rn "androidx:compose\"\|androidx\.compose)" --include=*.kts .` finds no reference to the removed module; `ls core/androidx/compose` shows only `ktx` and `ui-tooling-preview`.

7. Update `AGENTS.md`. **[done]**
   - Module tree: add `core/ui`, `core/component/blurlayer`, nested `core/androidx/compose/{ktx,ui-tooling-preview}`; describe `core/androidx` as thin androidx wrappers. Add placement rules (FR-16) with the exact dependency arrows, the widened `core:component:*` definition and the `core:ui` rule. If a `core:component:environment`-like entry exists, remove it (none today).
   - **Verify**: manual diff review against FR-15/FR-16; every module named in the tree exists in `settings.gradle.kts`.

8. Full verification and cleanup. **[done]**
   - Check the dependency direction (NFR-3) and leftovers; run the required Gradle build.
   - **Verify**: `./gradlew :app:assembleDebug test` passes. Plus the checks in the Verification section.

9. Name the icon button for accessibility services (FR-19). **[done]**
   - **Verify**: `./gradlew :core:designsystem:compileDebugKotlin`.

10. Reserve the minimum touch target size in `PlaneatButton` and move the `CompleteButton` padding (FR-20). **[done]**
    - **Verify**: `./gradlew :app:assembleDebug test`.

11. Check the buttons on a physical device (toolbar back / more / complete, home new plan, tag dialog cancel / OK): same look, and the more button is announced by name. **[done]**
    - Result (Pixel 6, 420dpi, font scale 1.0, ko-KR; screenshots and hierarchy dumps before and after tasks 9 and 10): toolbar and home buttons are pixel-identical; the more button now exposes its name in the hierarchy dump; the complete button's clickable width grows from 126px to 130px with the text unmoved.
    - The tag dialog cancel / OK labels move down by 1px: the 40dp row (105px) is 21px short of the 48dp minimum (126px), and centring an odd difference rounds unevenly. Fixed by task 12, which raises the row to 48dp.
    - Not checked: TalkBack speech, a smaller font scale, the English locale.

12. Raise the tag dialog button row to 48dp (FR-21). **[done]**
    - **Verify**: `./gradlew :app:assembleDebug test`.
    - Result on the device: the rename dialog row is 126px, the labels have 33px above and 32px below (the odd remainder cannot split evenly), and the dialog is 8dp taller.

13. Compare the final build with `master` on the device. **[done]**
    - Toolbar, home, tag menu and tag delete sheet match apart from data that varies per launch (schedule counts, link preview images); the rename dialog differs by FR-21 only.
    - Not checked: the tag merge dialog.

14. Name the clear button and merge the single-child wrappers (FR-22 to FR-24). **[done]**
    - **Verify**: `./gradlew :app:assembleDebug test`.
    - Result on the device (Pixel 6): tag cards including a truncated long name, long press, the delete sheet and its cancel button, and the clear button behave as expected; the clear button leaves the hierarchy when hidden.
    - Not checked: the dark theme, TalkBack speech, a short tap on a tag.

## Verification
testStrategy: unit

Reasoning: the module split (tasks 1 to 8) is a module-structure refactor with no behaviour change. Moved Compose code is moved verbatim, apart from the rename `ColorPressButton` -> `PlaneatButton`, `IconButton` -> `PlaneatIconButton` (identical composition), and preview annotations. Changes that affect appearance are limited to `@Preview` functions, which are not part of the runtime app or the test suite, so automated UI QA (Maestro) would not find a regression that compilation and unit tests miss. The repository has no Maestro flows, and the verification device is a single physical device (see project memory), which makes `unit+ui` disproportionate. If the reviewer wants a visual sanity check, `MenuButton` and `HomeScreen` can be looked at manually; this is optional and not part of the plan. Tasks 9, 10, 12 and 14 do change runtime behaviour and the project has no Compose UI tests, so they are checked by hand on the device (tasks 11, 13 and 14).

Commands (scope matches the requirement NFR-2):
- Per task: the module-scoped `compileDebugKotlin`/`assembleDebug` commands above.
- Final: `./gradlew :app:assembleDebug test`. No test changes are expected (no tests or `-test` modules reference moved or deleted code; checked with grep), so a failing test indicates a real regression.

Static checks (task 8):
- `grep -rn "designsystem" core/androidx --include=*.kts` returns nothing; `grep -rnE "projects\.core\.(designsystem|ui)|:core:(designsystem|ui)" core/androidx --include=*.kts` returns nothing (NFR-3).
- `grep -rnwE "ColorPressButton|IconButton|core\.androidx\.compose\.ui\.(HeadBlurLayer|LocalTimeZone)" --include=*.kt --include=*.kts --include=*.md . | grep -v ".claude/worktrees" | grep -v "docs/spec"` returns nothing.
- `grep -rn "@Preview(" core/designsystem/src` returns nothing (acceptance criterion).
- `grep -rn "datetime" core/androidx --include=*.kts --include=*.kt` returns nothing (`api(core.kotlinx.datetime)` removed, no datetime use).
- `core/androidx/compose` contains no `build.gradle.kts`, `src` or `.gitignore` at its root.

Risks and how the plan handles them:
- Implicit loss of `api(datetime)`: `compose:ktx` no longer exposes `kotlinx.datetime`. Users of datetime (`displayformat`, `schedulelist`, `feature:all:impl`, `app`) reach it through `core:data` (`api`) and `:core:ui` (`api`); proven by the full build in task 8.
- Components relying on `compose:ktx` transitively: handled by the convention plugin (kept in task 6; see Question 1).
- Stale Gradle caches / leftover directory: run `./gradlew --stop` and, if accessors are not regenerated, re-sync; ensure the old `build.gradle.kts` is deleted (see Gradle caveats).
- `epic/issue601` conflicts (`NewPlanButton`, `ClearableCompletedSubHeadlineViewHolder`, `HomeScreen`) are expected when master is merged into the epic; handled in #601, not here.
- `foundation` availability in `core:designsystem` for `PlaneatButton` (`clickable`, `Row`): `material3` normally exposes it transitively; if compile fails in task 4, add `implementation(libs.androidx.compose.foundation)` to `core:designsystem` (report in the PR).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-15 | Initial draft | requirements.md |
| 2026-12-16 | Mark tasks 1 to 4 as done (committed on the branch) so a resumed run continues with task 5 | workflow resume |
| 2026-12-16 | Mark tasks 5 to 8 as done (committed on the branch) | workflow resume |
| 2026-12-16 | Review changes on PR #1000: `compose:ui` renamed to `compose:ktx` (namespace `...compose.ktx`); `compose` package segment removed in `:core:designsystem`; `IconButton` provided as `PlaneatButtonType.Icon`; one-line manifests | review |
| 2026-12-16 | Review change on PR #1000: `PlaneatButtonType` removed; `PlaneatIconButton` split out | review |
| 2026-12-17 | Added tasks 9 to 11 and the accessibility fix design (FR-19, FR-20) | review, user decision |
| 2026-12-17 | Task 11 done; recorded the device check result | device verification |
| 2026-12-17 | Added tasks 12 and 13 (48dp tag dialog row, comparison with `master`); aligned module names and assumptions with the implementation | user decision, device verification |
| 2026-12-17 | Tag dialog button row uses `IntrinsicSize.Min` instead of a fixed 48dp | review |
| 2026-12-17 | Added task 14 and the wrapper cleanup design (FR-22 to FR-24) | performance review, user decision |
| 2026-12-17 | Renamed the clear button string to `content_description_clear_input` | review |
