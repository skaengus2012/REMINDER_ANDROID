# Requirements Analysis: [Task] Spike: Compose BasicTextField for timing prefix and tag editing (#949)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/949
- Parent issue: #932 (task list item; not linked as a GitHub sub-issue)
- Labels: Compose
- Created: 2026-12-13
- Last Updated: 2026-12-13
- Analysis Baseline: 2026-12-04T06:07:16Z (issue `updatedAt`; no comments). Parent #932 read up to its comment of 2026-12-13T10:01:39Z. Related #556, #554 (closed) and #962 (open, no comments) read in full.

## Background and Problem
The detail line of a schedule row (timing + tags) is `ScheduleDetailsEditText`, a 417-line `AppCompatEditText` that relies on a `TextWatcher` and spans for a non-editable timing prefix, tag-level deletion and selection, and space-to-confirm tags (body). #932 decided (D4) to spike this field first and use pure Compose for the items that pass and View only for the items that fail. The open risk is Korean IME composition with `InputTransformation`, which is unverified (body).

#962 (port the timing and tag editing field) is blocked by this spike and implements "as decided in #949 (pure Compose by default, View only for failed items)", with "all protections verified in #949". #932's work plan places #949 in stage 0, run on the device alongside #948 and #950.

## Goals
Find out on the physical device which behaviors of the timing + tag field can be built with Compose `BasicTextField`, with Korean composition in particular, and post the per-item result and the implementation decision for #962 (body).

## Scope
### In Scope
- Every item in the body's Needs: Korean composition while typing and deleting tags, partial tag deletion, typing over a tag (#556), space-to-confirm and adjacent tags, the timing prefix (not editable, not selectable, styled), blocking taps on the prefix and haptic suppression, the selection position on prefix refresh, refreshing only the prefix on completion / timeZone / entryAt changes, and the result comment with the #962 decision.
- The prefix selection protection from #554 (related issue): a selection dragged without the handle into the timing area must not include it.
- Spike code needed to run these checks on the device, and a test procedure with pass criteria written before testing.
### Out of Scope
- Production implementation of the field (#962), including what #962 lists on its own: not focusable without tags, IME Done, joining the row focus group, the 0 px height and baseline match between read-only and editing, the detail-focus gesture contract and the #951 golden vectors. Whether the 500 ms tag-bounds selection expansion is checked here is OQ-7.
- Precomputing timing and tag text as `AnnotatedString` (#964, D5).
- Gestures and focus inside `LazyColumn` (#950), inline title and note editing (#961), the list toggle (#953) and the Maestro baseline (#948, #951).

## Constraints
These are facts about the working environment and decisions carried over, not requirements from the issue.
- **Environment.** The analysis and the spike code are written in a cloud container. There is no Android device or emulator there, and a local Gradle Android build is not possible (Google's Maven repository is blocked). GitHub Actions CI (`.github/workflows/ci.yml`) runs on pull requests to `master` and `epic/**` (and pushes to `master`): `assembleDebug` for debug, and `jacocoTestReportJvm` / `jacocoTestReportRelease` (unit tests) for release. A branch push alone does not trigger CI, and CI publishes no APK, so installing the spike needs a build on the user's machine.
- **Who runs the checks.** The user runs the manual checks on the one physical device (D11) within the 1–2 day time box. The coding side delivers spike code that passes CI plus a test procedure with pass criteria written before testing.
- **Carried over from #950's Gate decisions** (2026-12-13), which apply equally here:
  - The spike code goes in a draft PR from `feature/issue949` to `epic/issue932` so CI compiles it; it is never merged and is closed after the results are posted (#950 OQ-1). This also matches #949's own "Spike code is not merged."
  - The spike screen is a debug-only Activity started with `adb shell am start`, showing in-memory data with no database (#950 OQ-2). Which source set holds it is OQ-2, because the View formatters it could reuse are `internal` to `core:component:schedulelist`.
  - Results go in one comment on the spike's own issue (#950 OQ-7). #949's body also asks for "the result per item and the implementation decision for #962 as a comment."
  - Checks run with Gboard and the device's default keyboard, with the OS version recorded (#950 OQ-8; also #949's body). What to use when the default keyboard is Gboard is OQ-8.
  - Pass criteria are written before testing (#949's body; #950 plan).
  - `docs/spec/issue949/` reaches `epic/issue932` through a separate docs-only PR (`feature/issue949-docs`); the spike code PR stays draft and is closed unmerged (#950 Q-5).
- **Differs from #950.** #950 chose the value-based `BasicTextField` through `PlaneatTextField` (#950 Q-1). #949 names `InputTransformation` and `OutputTransformation`, which that overload does not accept, so the API is a separate decision (OQ-1).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | Check that Korean (Hangul) composition works while typing a tag and while deleting tags, with Gboard and the device default keyboard. | Body |
| FR-2 | Check that deleting part of a confirmed tag reverts the deletion and selects the whole tag. | Body |
| FR-3 | Check that typing while a tag is attached to the cursor removes the tag and replaces it with the typed text, without the tag style. | Body; #556 (comment) |
| FR-4 | Check that a space confirms typed text as a tag, and that adjacent tags (`#a#b`) stay separate (meaning: OQ-6). | Body |
| FR-5 | Check that the timing prefix, shown through `OutputTransformation` (API: OQ-1), cannot be edited or selected, including a selection dragged into the timing area without the cursor handle. | Body; #554 |
| FR-6 | Check that the prefix is drawn with the View's styles: red, bold and baseline shift, taking into account that Compose `BaselineShift` differs from Android in sign and unit. | Body |
| FR-7 | Check that tapping the prefix area is blocked and that haptic feedback is suppressed (which haptics: OQ-9). | Body |
| FR-8 | Check and record the selection position when the prefix is refreshed: moved to the end or kept (expected result: OQ-5). | Body |
| FR-9 | Check that changing completion, timeZone or entryAt refreshes only the prefix and keeps the typed text. | Body |
| FR-10 | Post the result per item, and the implementation decision for #962 (pure Compose for passing items, View only for failing items), as a comment. | Body; Parent (D4); #962 |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | Time box: 1–2 days. | Body |
| NFR-2 | Manual check on the one available physical device with Gboard and the device default keyboard; record the OS version. No emulator. | Body; Parent (D11) |
| NFR-3 | Pass criteria are written before testing. | Body |
| NFR-4 | Spike code is not merged. | Body |
| NFR-5 | No Compose UI tests; checks are manual (or Maestro / `adb shell input` scripts). | Parent (D13) |
| NFR-6 | When the spike code is opened as a pull request, the CI debug build and release unit tests pass. | Repo CI |

## Acceptance Criteria
- [ ] A test procedure lists every check for FR-1 to FR-9 with its steps and pass criteria, written before the device run.
- [ ] Spike code exists that lets the user run every check in the procedure on the phone (API per OQ-1, location per OQ-2), and CI passes on its draft PR.
- [ ] The user has run the procedure on the device with Gboard and the device default keyboard, with the device model, OS version and keyboard versions recorded. (Needs the phone.)
- [ ] Each of FR-1 to FR-9 has a pass/fail result per keyboard, posted as a comment on #949.
- [ ] The comment states the implementation decision for #962 per item (pure Compose or View), following the rule in OQ-3.
- [ ] Any new intended difference found by the spike is reported for #932's list ("More items may be added from the results of #949 and #950").
- [ ] The draft spike PR is closed without merging.

## Impact
Confirmed in the code on `epic/issue932` @ `67196cd` (the View behavior the spike is compared with). No unit tests cover the tag helpers below, so the behavior is from reading the code, not from tests or a device run.

Field: `core/component/schedulelist/src/main/kotlin/com/nlab/reminder/core/component/schedulelist/ui/content/ScheduleDetailsEditText.kt` (417 lines)
- Prefix protection on edit: `beforeTextChanged` restores the text and moves the cursor to the end when a deletion starts inside the prefix (lines 111-116).
- Partial tag deletion (FR-2): `PartialTagDeletionCapture.check` in `beforeTextChanged` (lines 118-124); `afterTextChanged` restores the text and selects the whole tag (lines 141-147).
- Space-to-confirm (FR-4): `onTextChanged` records a single typed space (lines 130-135); `afterTextChanged` parses the text after the prefix into placeholder tags (`TagId(0)`), reformats it and puts the cursor at the next space after the typed position (lines 149-174).
- #556 (FR-3): `TagStyleRemover` in `afterTextChanged`; an insertion inside a tag deletes the whole tag and inserts the typed text in its place, the cursor after one character or the inserted range selected for more (lines 176-200).
- Every programmatic `setText` is wrapped in `runWithDetailsTextUpdate` so the watcher ignores it (lines 275-279).
- Tap on the prefix (FR-7): `onTouchEvent` returns false on `ACTION_DOWN` when the touch offset is inside the prefix (lines 216-231).
- Selection (FR-5, #554): `onSelectionChanged` swaps reversed start and end (#554, lines 233-239), schedules the 500 ms tag-bounds selection adjustment (lines 246-247, runnable at lines 73-91, `TAG_SELECTION_ADJUST_DEBOUNCE_MS` line 416), and moves a selection start inside the prefix to the prefix end (lines 263-268). Select All selects only the text after the prefix (`onTextContextMenuItem`, lines 287-300).
- Haptic suppression (FR-7): `isHapticFeedbackEnabled` is true only when the selection start is after the prefix end, so it is off whenever the selection starts at the prefix boundary, including a cursor or long press at the start of the first tag (lines 256-261).
- Prefix refresh (FR-8, FR-9): `bindTimeZone`, `bindEntryAt`, `bindCompleted` (lines 333-349) and `bindScheduleTimingDisplayFormatter` (lines 302-315) reformat the prefix and keep the current text after it (`findExtraText`, lines 281-285), including typed unconfirmed text; `setDetailsTextAndSelection` then always moves the cursor to the end (lines 404-408). `bindScheduleData` (lines 351-391) replaces the text after the prefix with the formatted tags when the tag list instance changes, and turns focusability off when there are no tags (`setInputAvailable`, lines 383, 410-413).
- Save: `getCurrentTagTexts` parses the text after the prefix (lines 207-214).

Tag helpers: `.../ui/content/TagsStyles.kt`
- `TagStyleSpan`: bold + `point_1_sub` color, applied only when drawing (lines 45-53).
- Adjacent tags (FR-4): `TagStyleParser.findAppliedTagStyleRange` does not treat two styled tags with no whitespace between them as one range when the cursor sits on their boundary (lines 83-93). `TagsDisplayFormatter` appends a space after every tag (lines 103-111), so adjacent styled tags appear only after the separating space is deleted. `TagsDisplayParser.parse` (lines 121-152) turns each styled range and each unstyled gap into one tag name, trimming only leading `#` (`core/component/displayformat/src/main/kotlin/com/nlab/reminder/core/component/displayformat/ui/TagDisplayText.kt:24-25`), so typed unconfirmed text `#a#b` followed by a space becomes one tag `a#b`.
- `PartialTagDeletionCapture` (lines 163-201), `TagStyleRemover` (lines 203-233), `TagSelectionAdjustHelper` (lines 235-260).

Prefix: `.../ui/content/ScheduleTimingDisplayFormatter.kt`
- Text: date/time, then for a repeat `" ↩ <repeat>  "` (lines 121-176, 201-213).
- Red (FR-6): the whole prefix gets `ForegroundColorSpan(red1)` only when not completed and the trigger time is before `entryAt` (lines 178-199), so completion and `entryAt` change the style as well as the text.
- Bold and baseline shift (FR-6): only the `↩` symbol, with `StyleSpan(BOLD)` and `RepeatSymbolBaselineShiftSpan`, which adds `schedule_repeat_symbol_baseline_adjust` (`-0.5sp`, `core/component/schedulelist/src/main/res/values/dimens.xml:25`) to `TextPaint.baselineShift` (lines 201-213, 238-247).
- The class and `TagsStyles.kt` helpers are `internal` to `core:component:schedulelist` (relevant to OQ-2).

Row wiring: `.../ui/content/ContentViewHolder.kt`
- `initialize` (line 108); raw input type `TYPE_CLASS_TEXT` on the detail field (line 112), with `imeOptions="actionDone"` and `BodySmall` (12sp) in `core/component/schedulelist/src/main/res/layout/layout_schedule_adapter_item_content.xml:160-172`.
- Tags saved on focus loss through `getCurrentTagTexts` (lines 187-207).
- Completion refresh (FR-9) from `completionCheckedScheduleIds` (lines 209-220); timeZone (lines 279-284), entryAt (lines 285-290) and formatter (lines 291-296) refresh from their states.
- Item bind calls `bindScheduleData` and `clearFocusIfNeeded` (lines 333-339).
- Fields disabled in selection mode, dragging or swiping (lines 247-257); drag and swipe blocked while the detail field has focus (`isInteractable`, lines 514-520). These belong to #962's contract item.

Compose side
- `core/designsystem/src/main/kotlin/com/nlab/reminder/core/designsystem/compose/component/PlaneatTextField.kt` (lines 35-72) wraps the value-based `BasicTextField(value: TextFieldValue, ...)` and exposes only `VisualTransformation`. `InputTransformation` and `OutputTransformation` are parameters of the `TextFieldState`-based `BasicTextField` overload only. No `TextFieldState`, `InputTransformation`, `OutputTransformation` or `BaselineShift` usage exists in the repo.
- Compose BOM `2026.12.00` (`gradle/libs.versions.toml:16`); `minSdk` 24 (`gradle/libs.versions.toml:9`). The exact `OutputTransformation` / `TextFieldBuffer` styling API available in that BOM is to be confirmed when CI compiles the spike (no local build).
- Debug code today: `app/src/debug` holds only DI and startup initializers. The #950 spike (`feature/issue950`) adds `debugImplementation(libs.androidx.compose.foundation)` to `app/build.gradle.kts` on its own unmerged branch, so #949 needs the same if it lives in `app`.
- Branches: `feature/issue949` exists locally from `epic/issue932` @ `67196cd`; the remote has `feature/issue950` and `feature/issue950-docs`, and nothing for #949.

## Open Questions
Resolved at Gate 1 (2026-12-13, user approved the recommended answers):
- **OQ-1** (a) The spike uses the `TextFieldState`-based `BasicTextField` with `InputTransformation` (tag edits) and `OutputTransformation` (prefix and tag styles). The result comment records that #962's field would then use a different overload from #961's `PlaneatTextField`; #962 decides whether the design system gets a `TextFieldState` variant.
- **OQ-2** (a) The spike code lives in `app/src/debug`, like #950, with hardcoded `AnnotatedString` prefixes and tag lists covering plain date/time, overdue red, repeat with the bold, baseline-shifted `↩`, and prefixes of different lengths. No `src/main` file changes.
- **OQ-3** (a) If any editing item fails (FR-1 to FR-5, FR-7 to FR-9), the whole field stays View (`ScheduleDetailsEditText` in `AndroidView`). A failing item is split out only when it can live outside the text field (for example a styling shortfall in FR-6), and the comment says for each failure whether it can be split.
- **OQ-4** (c) Pass criteria are absolute expected outcomes written before the run. The View field is also run on the same device and recorded; a Compose result that only matches a View defect is reported as that defect, not as a pass.
- **OQ-5** (a) On a prefix refresh the cursor or selection stays on the same characters of the typed text, listed as an intended difference (the View field moves it to the end). The spike also checks that a refresh during Korean composition does not commit or break the composing syllable.
- **OQ-6** (a) Two confirmed tags with no space between them stay two tags in selection and on save; typed `#a#b` plus space gives one tag `a#b`, as in the View field.
- **OQ-7** (b) The spike also checks the 500 ms expansion of the selection to tag bounds, including during Korean composition. IME Done and "not focusable without tags" stay in #962.
- **OQ-8** (a) Gboard and the device default keyboard, both with the Korean layout; if the device default is Gboard, only Gboard is tested and that is recorded.
- **OQ-9** (b) Haptics are suppressed only for touches in the prefix area and for selection snaps caused by the prefix; a long press on the first tag gives the normal haptic, listed as an intended difference. If Compose cannot tell these cases apart, the spike reports it and falls back to matching the View field.

## Conflicts and Notes
- No conflicts within #949, since it has no comments.
- #949 names `OutputTransformation` / `InputTransformation`, while #950 chose the value-based `PlaneatTextField`, which accepts neither (OQ-1).
- The body lists "red / bold / baseline shift" together; in the View field red covers the whole prefix only when overdue and not completed, while bold and baseline shift apply only to the repeat symbol `↩` (`ScheduleTimingDisplayFormatter.kt:178-213`).
- `bindScheduleData` replaces typed text when the item's tag list changes during editing (`ScheduleDetailsEditText.kt:381-390`). #932 already lists "Typed text is no longer overwritten when the same item changes externally while editing" as an intended difference; FR-9 covers only completion, timeZone and entryAt.
- Tag bold affecting measurement (View applies bold only when drawing) is already an intended difference in #932.
- #949 is a checklist item of #932 and not linked as a GitHub sub-issue (`parent_issue_url` is null), like #950.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-13 | Initial draft | Body, parent issue #932, #556, #554, #962; #950 Gate decisions (`feature/issue950`) |
| 2026-12-13 | Resolved OQ-1 to OQ-9 with the recommended answers | User (Gate 1) |
