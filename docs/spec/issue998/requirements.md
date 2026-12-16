# Requirements Analysis: [Task] Split core:androidx:compose into thin wrapper modules and move design-system components into core:designsystem (#998)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/998
- Parent issue: None
- Labels: Refactor, Compose
- Created: 2026-12-14
- Last Updated: 2026-12-17
- Analysis Baseline: 2026-12-15T00:10:29Z

## Background and Problem
`:core:androidx:compose` depends on `:core:designsystem` (`IconButton` uses `DimenIds`; `HeadBlurLayer`, `ColorPressButton` and several previews use `PlaneatTheme`). Because of this, `:core:designsystem` cannot use anything in that module without a dependency cycle:
- It cannot use the shared `@Previews`, so designsystem components declare their own `@Preview` pairs (see #930).
- It cannot use Compose helpers unrelated to the design system (e.g. a `testTagsAsResourceId` switch that `PlaneatDropdownMenu` would need; see the review thread on #988; not on `master` yet).

The module also mixes design-system components with plain Compose helpers, and it is a single module for several unrelated androidx artifacts. The #932 migration will add more shared Compose code, so each module's role should be settled first.

## Goals
Make `core:androidx:*` a set of thin wrappers around androidx artifacts that depend on neither `:core:designsystem` nor any domain module, and move everything that needs the design system out of it. Target dependency direction (exact arrows): `core:component:* -> core:ui`, `core:component:* -> core:designsystem`, `core:component:* -> core:androidx:*`, `core:designsystem -> core:androidx:*`, `core:ui -> core:androidx:*` (and `core:ui -> core:kotlinx:*`). `core:androidx:*` depends on none of them; `core:ui` and `core:designsystem` do not depend on each other unless `core:ui` needs the design system.

## Scope
Where the issue body and the user's decisions (see Decisions) differ, the decisions win.

### In Scope
- Split `:core:androidx:compose` into `:core:androidx:compose:ktx` and `:core:androidx:compose:ui-tooling-preview`, then delete `:core:androidx:compose`.
- Move `ColorPressButton` and `IconButton` to `:core:designsystem` as `PlaneatButton` and `PlaneatIconButton`, and update all call sites.
- Move `HeadBlurLayer` into a new independent module `:core:component:blurlayer`.
- Move `LocalTimeZone` out of `:core:androidx:compose:ktx` into a new module `:core:ui` (package `com.nlab.reminder.core.ui`), and update its call sites.
- Fix the accessibility problems in the moved buttons found while reviewing PR #1000: the icon button has no accessible name, `PlaneatButton` reserves no minimum touch target size, and the tag dialog buttons are only 40dp high.
- Clean up single-child wrappers found in a performance review of the tag UI and the bottom sheet, and name the rename dialog's clear button for accessibility services.
- Make all previews use the shared `@Previews`, including the moved components and the hand-written `@Preview` pairs in `:core:designsystem` (4 files, 12 declarations).
- Update `settings.gradle.kts` (removes `:core:androidx:compose`, adds `:core:androidx:compose:ktx`, `:core:androidx:compose:ui-tooling-preview`, `:core:component:blurlayer`, `:core:ui`), `app/build.gradle.kts`, the `nlab.android.library.component` convention plugin, call-site imports, and the module tree and placement rules in `AGENTS.md`.

### Out of Scope
- Encapsulating the `testTagsAsResourceId` switch (`CompositionLocal` plus `Modifier` extension in `:core:androidx:compose:ktx`, package `...compose.ui.semantics`); only made possible here, handled in #601.
- Content not on `master` yet, handled in #601 on merge: `core:component:bottomappbar` (import update, and `NewPlanButton` rename to `PlaneatButton`), `ClearableCompletedSubHeadlineViewHolder` in schedulelist (`epic/issue601`), and `rememberAccumulatedStateStream` (goes to `:core:androidx:compose:ktx`, package `...compose.runtime`).
- Re-checking whether `core:component:{bottomappbar,toolbar}` belong in `:core:designsystem`.
- Fixing the `core.androix.recyclerview` package typo.
- Redesigning the `PlaneatButton` signature or adding default colors.
- The `.claude/worktrees/ping-f0db35` copy.
- Enforcing a minimum *visible* button size.
- (Dropped from the issue's out-of-scope list: adding the `Planeat` prefix, now in scope for the buttons only; replacing hand-written `@Preview` pairs, now in scope.)

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | Create `:core:androidx:compose:ktx` holding `throttleClick`, `DelayedContent`, `TextFieldValues`, `ButtonBackground` (package `...compose.ui`) and `IdentityList` (package `...compose.runtime`). Dependencies are the current ones of `:core:androidx:compose` minus `:core:designsystem` and minus `api(core.kotlinx.datetime)`; `core.kotlin`, `core.kotlinx.coroutinesAndroid` and `material3` are kept. | Body, Decision 1, 11, 12 |
| FR-2 | Create `:core:androidx:compose:ui-tooling-preview` holding only `@Previews` (package `...compose.ui.tooling.preview`), with no other dependency. | Body, Decision 1 |
| FR-3 | Packages of the files kept in the new modules stay under `com.nlab.reminder.core.androidx.compose.*` (imports unchanged); each new module has its own `namespace`. | Body, Decision 1 |
| FR-4 | Delete the `:core:androidx:compose` module. Gradle accessors become `projects.core.androidx.compose.ktx` and `projects.core.androidx.compose.uiToolingPreview`. | Body, Decision 1 |
| FR-5 | The `nlab.android.library.component` convention plugin adds `:core:androidx:compose:ui-tooling-preview` (as `implementation`) so component modules keep their current behaviour; `:core:designsystem` depends on it directly. | Decision 2 |
| FR-6 | `:core:designsystem` depends on `:core:androidx:compose:ui-tooling-preview` only, not on `:core:androidx:compose:ktx`. | Body (revised), Decision 3 |
| FR-7 | Rename `ColorPressButton` to `PlaneatButton` (same signature, no redesign, no default colors) and move it to `:core:designsystem`, package `com.nlab.reminder.core.designsystem.component`. Its preview (`ColorPressButtonPreview`, currently public) becomes `private`. | Decision 4, 6 |
| FR-8 | Rename `IconButton` to `PlaneatIconButton` (same signature, built on `PlaneatButton`, fixed `DimenIds.icon_button_size` square) and move it to `:core:designsystem`, next to `PlaneatButton`. Its preview becomes `private`. `MenuButton` in `ScheduleListToolbar` (`core:component:schedulelist`) calls `PlaneatIconButton`. | Decision 4 (revised by review) |
| FR-9 | Update all `ColorPressButton` call sites to `PlaneatButton` on `master`: `ScheduleListToolbar` (schedulelist), `TagDialogButtons` (tag), `CompleteButton` (toolbar), `HomeScreen` (`feature:home:impl`). The `epic/issue601` call sites (`bottomappbar` `NewPlanButton`, schedulelist `ClearableCompletedSubHeadlineViewHolder`) are handled in #601. | Decision 4 |
| FR-10 | Create the independent module `:core:component:blurlayer` holding `HeadBlurLayer` (name and signature unchanged), depending on `:core:designsystem` and `:core:androidx:compose:ui-tooling-preview`. Register it in `settings.gradle.kts` and the `AGENTS.md` module tree. | Decision 5 |
| FR-11 | Update `HeadBlurLayer` call sites: `ScheduleListToolbar` and `HomeScreen` (`feature:home:impl`), both on `master`, and their dependencies on the new module. | Decision 5 |
| FR-12 | All previews use the shared `@Previews`: the moved `PlaneatButton` and `HeadBlurLayer` previews and the hand-written `@Preview` pairs in `PlaneatDialog`, `BasePlaneatBottomSheet`, `PlaneatBottomSheet`, `PlaneatDropdownMenu` (12 declarations in 4 files). | Decision 6 |
| FR-13 | `app/build.gradle.kts` depends on `:core:ui` (for `LocalTimeZone` in `MainActivity`) and no longer on `:core:androidx:compose:ktx` (it uses nothing else from there) nor on `ui-tooling-preview`. | Decision 7 (revised), 10, 11 |
| FR-14 | Update `settings.gradle.kts` for the removed and added modules. | Body, Decision 1, 5 |
| FR-15 | Update the `AGENTS.md` module tree: add `core/ui`, `core/component/blurlayer`, and the nested `core/androidx/compose/{ktx,ui-tooling-preview}`; mention of a `core:component:environment`-like module, if any, is removed (none is present today). | Body, Decision 13 |
| FR-16 | Describe the placement rules in `AGENTS.md`: `core:androidx:*` = thin wrappers split by androidx artifact, no dependency on `core:designsystem` or domain modules; `core:designsystem` = theme, tokens and generic components that do not know the domain, may depend on `core:androidx:*`; `core:component:*` = reusable UI modules that may or may not know the domain (revised from "knows the domain or data layer"), depends on the modules above; `core:ui` = UI foundations shared by the app and `core:component:*` that are neither androidx wrappers nor design-system tokens/components (e.g. app-wide CompositionLocals such as `LocalTimeZone`), no domain knowledge, may depend on `core:androidx:*` and `core:kotlinx:*` (and `core:designsystem` only if needed). The dependency-direction sentence lists the exact arrows (see Goals). | Body, Decision 5, 13 |
| FR-17 | Create the new module `:core:ui` holding only `LocalTimeZone` (same code: `compositionLocalOf { TimeZone.currentSystemDefault() }`), package `com.nlab.reminder.core.ui`. Dependencies: only what it needs (Compose runtime, `:core:kotlinx:datetime`), no `:core:designsystem` unless required. Register it in `settings.gradle.kts`. | Decision 10 |
| FR-18 | Update `LocalTimeZone` call sites: `MainActivity` in `app` (provides it) and `ScheduleListContent` in `core:component:schedulelist` (reads it, import changes to `com.nlab.reminder.core.ui.LocalTimeZone`); add the `:core:ui` dependency to `app` and `core:component:schedulelist`. No other user exists on `master`. | Decision 10 |
| FR-19 | `PlaneatIconButton` gives `contentDescription` to its `Icon`, so accessibility services read it as the button's name. It no longer passes it as `onClickLabel`. | review (Decision 14) |
| FR-20 | `PlaneatButton` reserves at least 48x48dp of layout space (`Modifier.minimumInteractiveComponentSize()` before `clickable`), without forcing a larger visible size. `CompleteButton` moves its 10dp horizontal padding from the button to its `Text`, so the text does not shift and the padding becomes clickable. | review (Decision 14) |
| FR-21 | The button row of the tag dialogs (`TagDialogButtons`) is 48dp high instead of 40dp, so the minimum size of FR-20 fits and the labels stay centred. The row takes that height from its buttons (`height(IntrinsicSize.Min)`) instead of repeating the number. The dialogs that use it become 8dp taller. | review, user decision (Decision 15) |
| FR-22 | The clear button of the tag rename dialog has a `contentDescription` (string `content_description_clear_input` in `core:translation`, ko and en). | user decision (Decision 16) |
| FR-23 | `TagCard`, the bottom sheet button (`PlaneatBottomSheet`) and the rename dialog clear button are each a single node instead of a wrapper around one child. The `TagCard` clickable node carries the tag name, and its ripple is drawn over the text. | performance review, user decision (Decision 16) |
| FR-24 | The clear button visibility is computed directly, without `derivedStateOf`. | performance review |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | No runtime behavior change from the module restructuring. The only intended changes are FR-19 to FR-23. Preview rendering may differ because of the shared `@Previews`. | Body (revised), Decision 6, 14, 15 |
| NFR-2 | `./gradlew :app:assembleDebug test` passes. No test changes are expected, since no tests or `-test` modules reference the moved or deleted code. | Body, Decision 8 |
| NFR-3 | No module under `core:androidx:*` depends on `:core:designsystem`, `:core:ui` or a domain module (no dependency cycle). `:core:androidx:compose:ktx` no longer exposes `core.kotlinx.datetime`; no file in it uses datetime (verified). | Body, Decision 11 |
| NFR-4 | Base branch is `master`. | Body |
| NFR-5 | `@Previews` dependency is `implementation` unless a consumer needs it exposed; flag it if so. | Decision 2 |

## Acceptance Criteria
- [ ] `:core:androidx:compose` is removed; `:core:androidx:compose:ktx` and `:core:androidx:compose:ui-tooling-preview` exist with their own `namespace`s and the listed contents; package names are unchanged.
- [ ] `compose:ktx` has no dependency on `:core:designsystem` and no `api(core.kotlinx.datetime)`, and no longer contains `LocalTimeZone`; `compose:ui-tooling-preview` has no other dependency.
- [ ] `PlaneatButton` (former `ColorPressButton` signature) and `PlaneatIconButton` (former `IconButton` signature) exist in `:core:designsystem` (`...designsystem.component`); `ColorPressButton` and `IconButton` no longer exist; their previews are private.
- [ ] `MenuButton` uses `PlaneatIconButton` with the same icon, tint and content description as before.
- [x] The more button is announced by its content description (checked with TalkBack or a UI hierarchy dump on a device).
- [x] `PlaneatButton` applies `minimumInteractiveComponentSize()`; the toolbar and home buttons look the same as before on a device.
- [x] The tag dialog button row is 48dp and its labels are centred.
- [ ] `:core:component:blurlayer` exists, is registered in `settings.gradle.kts` and `AGENTS.md`, and `HeadBlurLayer` call sites use it.
- [ ] `:core:designsystem` depends on `compose:ui-tooling-preview` only (not `compose:ktx`); no hand-written `@Preview` remains in `:core:designsystem`.
- [ ] `:core:ui` exists (package `com.nlab.reminder.core.ui`, only `LocalTimeZone`), is in `settings.gradle.kts`, and is used by `app` and `core:component:schedulelist`; `app` no longer depends on `compose:ktx`; the convention plugin adds `ui-tooling-preview` for component modules.
- [ ] `AGENTS.md` module tree (incl. `core/ui`) and placement rules (incl. `core:ui` and the revised `core:component:*` definition, and the exact dependency arrows) are updated.
- [x] The rename dialog clear button is announced by its content description, and leaves the accessibility tree when hidden (UI hierarchy dump).
- [x] `TagCard`, the bottom sheet button and the clear button are single nodes; tag cards and the delete sheet look right on a device, and each tag clickable node carries its name.
- [ ] `./gradlew :app:assembleDebug test` passes; no runtime behavior change other than FR-19 to FR-23.

## Impact
Confirmed from the code on this branch (`master`-based):
- `core/androidx/compose` currently contains `ui/{ColorPressButton,HeadBlurLayer,IconButton,ThrottleClick,DelayedContent,LocalTimeZone,TextFieldValues,ButtonBackground}.kt`, `runtime/IdentityList.kt`, and `ui/tooling/preview/Previews.kt`. Only the three moved components import `core.designsystem`.
- `settings.gradle.kts` (`:core:androidx:compose`, line 58) and `app/build.gradle.kts` (line 61) reference the old module. `app` uses only `LocalTimeZone` from it (`MainActivity`); `LocalTimeZone` is also read by `ScheduleListContent` (schedulelist). Remaining files in `compose:ktx` do not use datetime. Sibling naming for non-component core modules varies (e.g. `:core:uitext` uses `com.nlab.reminder.core.text.ui`), so `com.nlab.reminder.core.ui` follows the `core.<module>` pattern of `core:component:*`/`core:android*`.
- `nlab.android.library.component.gradle.kts` adds `:core:androidx:compose` and `:core:designsystem`.
- `ColorPressButton` call sites on master: `ScheduleListToolbar`, `TagDialogButtons`, `CompleteButton`, `HomeScreen` (feature:home:impl). `IconButton` call site: `ScheduleListToolbar` (`MenuButton`). `HeadBlurLayer` call sites: `ScheduleListToolbar`, `HomeScreen`.
- `@Previews` users: `core:component:{schedulelist,tag,toolbar}`, `feature:all:impl`, `feature:home:impl`.
- Hand-written `@Preview` in `core/designsystem/.../compose/component` (now `.../designsystem/component`): `PlaneatDialog` (2), `BasePlaneatBottomSheet` (2), `PlaneatBottomSheet` (6), `PlaneatDropdownMenu` (2).
- Existing sibling modules under `core/component` use package `com.nlab.reminder.core.component.<module>`.

### Risks
- `epic/issue601` has a text button without a size (`ClearableCompletedSubHeadlineViewHolder`, the clear action). Once it becomes `PlaneatButton`, FR-20 reserves 48dp and its row is likely to grow; check it when #601 merges.
- `epic/issue601` also renames/moves these call sites (`NewPlanButton`, `ClearableCompletedSubHeadlineViewHolder`, `HomeScreen`), so merging master into the epic will produce conflicts; #601 must apply the rename and import updates.
- `app` and `core:component:schedulelist` gain a `:core:ui` dependency; `:core:ui` is a new module, so review its build setup (namespace, convention plugins).
- Preview screenshots may change after the switch to shared `@Previews`.

## Decisions
Resolved from the user's answers (these override the issue body where they differ):
1. Module layout is nested (revised by 10-12: `LocalTimeZone` and `api(datetime)` leave `compose:ktx`): `:core:androidx:compose:ktx` and `:core:androidx:compose:ui-tooling-preview` (not the issue's flat `compose-ui` names); 
2. `@Previews` is provided by the dedicated module; the component convention plugin adds it; designsystem depends on it directly; `implementation` unless a consumer needs it exposed.
3. `:core:designsystem` does not depend on `compose:ktx`.
4. `ColorPressButton` becomes `PlaneatButton` and `IconButton` becomes `PlaneatIconButton` (revised twice by review: first folded into a `PlaneatButtonType` parameter, then split again). The Planeat prefix is in scope for the buttons only.
5. `HeadBlurLayer` goes to the new independent module `:core:component:blurlayer`; `core:component:*` is redefined as "reusable UI modules (may or may not know the domain)".
6. All previews use the shared `@Previews`, including the 12 hand-written ones in designsystem (now in scope).
7. `app` depends on `:core:ui` only for these modules (revised by 10, 11).
8. No test changes expected.
9. `.claude/worktrees/ping-f0db35` is out of scope.
10. `LocalTimeZone` moves to the new module `:core:ui` (package `com.nlab.reminder.core.ui`) because `core:androidx:*` holds only thin androidx wrappers.
11. `:core:androidx:compose:ktx` drops `api(core.kotlinx.datetime)` (replaces the earlier decision to keep it); `app` depends on `:core:ui` and drops `compose:ktx`.
12. Remaining `compose:ktx` files: `throttleClick`, `DelayedContent`, `TextFieldValues`, `ButtonBackground`, `IdentityList`.
13. `AGENTS.md` adds `core/ui` to the tree and a `core:ui` placement rule, keeps the widened `core:component:*` definition, and states the exact dependency arrows.
14. The two accessibility problems found in the PR #1000 review are fixed in this issue instead of a separate one (FR-19, FR-20).
15. The tag dialog button row is raised to 48dp in this issue so the labels stay centred (FR-21). A designer's confirmation, which the review asked for, is not recorded.
16. Where the faster structure was measured to be faster, it is preferred: the three single-child wrappers are merged in this issue (FR-23), and the clear button is named (FR-22). Measured on copies of the structures (Pixel 6, R8 build, initial composition to draw): about 0.2-0.35 ms per dialog or sheet, and 0.3 / 0.7 / 1.0 ms for 10 / 30 / 100 tags; the real screens were not profiled.

## Open Questions
- None blocking. The package names `com.nlab.reminder.core.ui` and `com.nlab.reminder.core.component.blurlayer` were implemented as assumed, and `HomeScreen` was updated (FR-9).

## Conflicts and Notes
- The issue has no comments and no parent issue. Conflicts exist only between the issue body and the user's decisions, which win: module names (nested instead of flat), `HeadBlurLayer` destination, `IconButton` removal, Planeat prefix, `@Preview` replacement, and the `core:component:*` definition.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-15 | Initial draft | Body |
| 2026-12-15 | Applied user decisions 1-9; replaced Open Questions with Decisions; moved the button prefix/unification and `@Preview` replacement into scope; changed the module layout and `HeadBlurLayer` destination; added risks | User decisions |
| 2026-12-15 | Applied user decisions 10-13: new `:core:ui` module for `LocalTimeZone`, `compose:ktx` drops `api(datetime)`, `app` depends on `:core:ui` only, `AGENTS.md` tree/rules/dependency arrows; `settings.gradle.kts` adds `:core:ui` | User decisions |
| 2026-12-16 | Review changes on PR #1000: `compose:ui` renamed to `compose:ktx` (namespace `...compose.ktx`, packages unchanged); `compose` package segment removed across `:core:designsystem` (`...designsystem.component`, `.theme`, `.icon`, `.resource`); `IconButton` is provided as `PlaneatButtonType.Icon` instead of being inlined; new module manifests are one line | review |
| 2026-12-16 | Review change on PR #1000: `PlaneatButtonType` removed; the icon button is a separate `PlaneatIconButton` | review |
| 2026-12-17 | Added FR-19 (icon button accessible name) and FR-20 (minimum touch target size), revised NFR-1; the tag dialog row height stays open | review, user decision |
| 2026-12-17 | Device check on PR #1000: accessibility criteria met; the tag dialog button labels move down by 1px (accepted, not changed) | device verification |
| 2026-12-17 | Added FR-21 (tag dialog button row 48dp) and Decision 15, closed the open questions, noted the #601 sizing risk | user decision, device verification |
| 2026-12-17 | FR-21: the tag dialog button row takes its height from the buttons | review |
| 2026-12-17 | Added FR-22 to FR-24 and Decision 16 (clear button name, single-node wrappers, no `derivedStateOf`), revised NFR-1 | performance review, user decision |
| 2026-12-17 | Renamed the clear button string to `content_description_clear_input` | review |
