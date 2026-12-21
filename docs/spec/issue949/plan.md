# Plan: [Task] Spike: Compose BasicTextField for timing prefix and tag editing (#949)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/949
- Requirements: docs/spec/issue949/requirements.md
- Created: 2026-12-13
- Last Updated: 2026-12-14

## Context/Goals
Find out on the physical device which behaviors of the timing + tag detail field (`ScheduleDetailsEditText`) can be built with the `TextFieldState`-based `BasicTextField`, `InputTransformation` and `OutputTransformation`, with Korean composition in particular, and post the per-item result and the per-item implementation decision for #962 (pure Compose or View, OQ-3). #962 is blocked on this, so the spike stays inside its 1–2 day time box (NFR-1).

The code is throwaway: it lives on `feature/issue949` in a draft PR to `epic/issue932` that CI compiles and that is closed without merging once the results are posted (NFR-4). Nothing can be built or run in this environment (no device, no local Android build), so the coding side delivers code that passes CI plus a test procedure with pass criteria written before the device run; the user runs it on the phone.

## Requirements
FR-1 to FR-10 and NFR-1 to NFR-6 of [requirements.md](requirements.md), with the Gate 1 answers to OQ-1 to OQ-9. In short: `TextFieldState` overload with `InputTransformation` (tag edits) and `OutputTransformation` (prefix and styles) (OQ-1); code in `app/src/debug` with in-memory data, no `src/main` change (OQ-2); any failing editing item keeps the whole field in View unless it can live outside the field (OQ-3); absolute pass criteria, plus a View run on the same device (OQ-4); cursor kept on the same characters on a prefix refresh, and a refresh during Korean composition must not break the syllable (OQ-5); adjacent confirmed tags stay two tags, typed `#a#b` + space is one tag `a#b` (OQ-6); the 500 ms tag-bounds expansion is checked, including during composition (OQ-7); Gboard and the device default keyboard, Korean layout (OQ-8); haptics suppressed only for prefix touches and prefix snaps (OQ-9).

## Architecture/Design

### Decisions resolved at Gate 2 (2026-12-13, user approved the recommended answers)
- **Q-1 How the prefix maps onto `TextFieldState`.** Decided: both behind a header switch (`Prefix: Insert | Sentinel`). Insert: the state holds only the tag text and `OutputTransformation` inserts the prefix at 0 (risk: the offset-0 wedge can draw the cursor before the prefix, and highlight and Copy can include it). Sentinel: the state always starts with one space that `OutputTransformation` replaces with the prefix; `InputTransformation` keeps it undeletable and a selection clamp keeps the selection at offset ≥ 1 (`ScheduleDetailsEditText.kt:263-268`). The tag logic is shared, with a base offset of 0 or 1.
- **Q-2 Where tag ranges live.** Decided: a side model in the spike, a list of tag ranges per field remapped through `TextFieldBuffer.changes` in the `InputTransformation` and updated together with every programmatic `edit`. Tracked styles in `TextFieldState` need `ComposeFoundationFlags.isBasicTextFieldStyledTextEnabled` and are noted in the results as a candidate for #962.
- **Q-3 How the View field is run on the same device (OQ-4).** Decided: a `Seed View items` button inserts the same items (timing + tags) into the debug app's database through a Hilt `@EntryPoint` for `TagRepository` and `ScheduleRepository` (`core/data/.../repository/ScheduleRepository.kt:26-41`, `TagRepository.kt:28-39`); the user then uses the real `ScheduleDetailsEditText` on the All screen. Debug-only, no `src/main` change; cleared with `adb shell pm clear com.nlab.reminder.debug`. (By hand is not possible: the All screen's Timing and Tag actions are `TODO` toasts, `AllScreen.kt:179, 185`, and the field takes input only when the item already has tags, `ScheduleDetailsEditText.kt:383, 410-413`.)
- **Q-4 How a prefix refresh reaches the field (FR-8, FR-9, OQ-5).** Decided: both behind a header switch (`Refresh: Read | Recreate`). Read: the `OutputTransformation` reads the prefix from snapshot state (risk: the IME is fed `visualText` but only notified on `TextFieldState` edits). Recreate: a new `OutputTransformation` instance per prefix, which resets the selection state and may restart the input session.
- **Q-5 How haptics are suppressed (FR-7, OQ-9).** Decided: a header switch `Haptic: OQ9 | View | Off`. OQ9 (default): a wrapping `HapticFeedback` passes `LongPress` and drops a `TextHandleMove` whose committed selection end lands on the prefix boundary (decided after one main-thread post, since `TextHandleMove` fires before the selection is committed). View: drop every haptic while the selection start is at or before the boundary (`ScheduleDetailsEditText.kt:256-261`). Off: no filter, the control.

Settled without a question: the code location, entry point, PR and docs-PR handling are carried over from #950 (requirements, Constraints). Taps on the prefix are blocked by an overlay (below), which Compose hit testing guarantees; no alternative is built.

### Where the code lives
Everything is debug-only. No file under `src/main` of any module changes, and nothing reaches release.
```
app/
├── build.gradle.kts                    # + debugImplementation(libs.androidx.compose.foundation)
└── src/debug/
    ├── AndroidManifest.xml             # + Spike949Activity
    └── kotlin/com/nlab/reminder/apps/spike/issue949/
        ├── Spike949Activity.kt         # entry point, edge-to-edge, PlaneatTheme
        ├── Spike949Screen.kt           # header switches, readout, the five fields, Save
        ├── Spike949State.kt            # switch state, per-field state, auto refresh, reset
        ├── Spike949Prefix.kt           # prefix builder (AnnotatedString), baseline shift math
        ├── Spike949Tags.kt             # tag range model, remap, parse, format (pure Kotlin)
        ├── Spike949InputTransformation.kt  # FR-2, FR-3, FR-4, sentinel protection
        ├── Spike949OutputTransformation.kt # prefix insert/replace, prefix and tag styles
        ├── Spike949Field.kt            # BasicTextField, tap overlay, selection clamp, 500 ms expansion
        ├── Spike949Haptics.kt          # LocalHapticFeedback wrapper (Q-5)
        ├── Spike949Log.kt              # logcat tag Spike949, readout lines
        └── Spike949ViewSeeder.kt       # Hilt EntryPoint seeding for the View run (Q-3)
```
- **Dependencies**: the app gets Compose runtime and ui from the convention plugin, but `BasicTextField(TextFieldState)` needs `foundation`, so it is added as `debugImplementation(libs.androidx.compose.foundation)`. `PlaneatTheme` comes from `core:designsystem` (already an app dependency); repositories and Hilt are already in the app. No `recyclerview` (unlike #950). No Material3.
- **Entry point**: `Spike949Activity` is a plain `ComponentActivity` (no Hilt; the seeder uses `EntryPointAccessors.fromApplication`), registered only in `app/src/debug/AndroidManifest.xml` with `exported="true"`, `windowSoftInputMode="adjustResize"` and `@style/Theme.Reminder.App`, and calls `enableEdgeToEdge()`, as #950 does. Started with:
  ```
  adb shell am start -n com.nlab.reminder.debug/com.nlab.reminder.apps.spike.issue949.Spike949Activity
  ```
- **Overlap with #950** (`feature/issue950`, not merged into the epic): both branches add the same `debugImplementation(libs.androidx.compose.foundation)` line at the same place in `app/build.gradle.kts` and an `<activity>` block at the start of `<application>` in the debug manifest. Neither spike branch is merged, so the epic never sees the conflict, and the docs PRs touch only `docs/spec/issue949/` and `docs/spec/issue950/`. If the two branches are ever combined (for example to install both spikes at once), keep one copy of the identical `foundation` line, keep #950's `recyclerview` line, and keep both `<activity>` blocks and #950's `<meta-data>`.

### Spike screen
- **Fields** (in a `Column` with `verticalScroll` and `imePadding`, no `LazyColumn`; each its own `TextFieldState` and tag model). Text style `PlaneatTheme.typography.bodySmall` (12sp, as `layout_schedule_adapter_item_content.xml:160-172`), color `content2`, tags bold `point1Sub` (`TagsStyles.kt:45-53`), `lineLimits = MultiLine`, `KeyboardOptions(capitalization = None, autoCorrectEnabled = false, keyboardType = Text, imeAction = Done)` (the View's raw `TYPE_CLASS_TEXT` + `actionDone`, `ContentViewHolder.kt:112`; Compose still adds `TYPE_TEXT_FLAG_MULTI_LINE` for a multi-line field, which the View's raw type drops):

  | Field | Prefix (case) | Initial tags |
  |-------|---------------|--------------|
  | F1 | Date and time, tomorrow 09:00 | `#work #회의 ` |
  | F2 | Date and time, yesterday 09:00 (overdue, red unless done) | `#a#b #c ` (`#a` and `#b` two adjacent confirmed tags) |
  | F3 | Tomorrow 09:00 with repeat `↩ Daily` | `#여행 #plan ` |
  | F4 | Long prefix that wraps to a second line at 12sp on a phone (date, time, `↩` and the View's text for every 2 weeks on every day of the week: `2주마다 일요일, 월요일, 화요일, 수요일, 목요일, 금요일 및 토요일`, or the English text under an English locale) | `#long ` |
  | F5 | No prefix (control; insertion mode only) | `#x ` |
- **Prefix builder** (`Spike949Prefix.kt`): fixed trigger instants per field, formatted with `java.time` in the selected zone; red whole prefix when not done and trigger < entryAt (`ScheduleTimingDisplayFormatter.kt:178-199`); for a repeat, `" ↩ <repeat>  "` with bold and a baseline shift on `↩` only (`:201-213`). Baseline shift: the View adds `getDimensionPixelSize(-0.5sp)` to `TextPaint.baselineShift` (negative = up, `:238-247`, `dimens.xml:25`); Compose `BaselineShift(m)` is a fraction of the ascent with positive = up. The builder computes the View's pixel value the way `getDimensionPixelSize` rounds it and the ascent of a 12sp `Paint`, and sets `m = (|shiftPx| + 0.5) / |ascent|` so that integer truncation lands on the same pixel count. A header switch `Shift: Compose | Raw` uses `m = shiftPx / |ascent|` (the Android sign copied as is) to show the sign difference (FR-6). The readout shows `shiftPx`, `ascent` and `m`.
- **Header switches** (one build covers every combination; current values are in every log line):
  - `Prefix: Insert | Sentinel` (Q-1), resets the fields.
  - `Refresh: Read | Recreate` (Q-4).
  - `Haptic: OQ9 | View | Off` (Q-5).
  - `Expand: On | Guard | Off`: the 500 ms expansion (OQ-7) always, skipped while `state.composition != null`, or off.
  - `Shift: Compose | Raw` (FR-6).
  - Prefix inputs (FR-9): `Done` (completion on/off), `TZ: Seoul | UTC | LA` (changes the time text and its length), `Entry: now | +2d` (makes F1 overdue too), `Auto: Off | 3s` (cycles TZ every 3 s, for refreshes during typing and composition).
  - Buttons: `Save` (parses every field into tag names and shows them), `Clear focus`, `Reset`, `Seed View items` (Q-3).
- **Readout** (for the focused field): state text with tag ranges bracketed (for example `·[#a][#b] [#c] 회|`), selection, `composition`, prefix length in the transformed text, last transformation action, last haptic (type, passed or dropped), last blocked tap, last Save result.
- **Log**: tag `Spike949`, one line per `transformInput` (original text and selection, each change's original and new range, action taken), per state change (text, selection, composition, from `snapshotFlow`), per prefix refresh, per haptic and per blocked tap, each with `cfg=<Prefix,Refresh,Haptic,Expand,Shift>`.

### Field behavior (`Spike949Field.kt`, transformations)
`base` = 0 (Insert) or 1 (Sentinel). "Tag" = a range in the field's tag model, `#name` without the trailing space.
- **OutputTransformation**: Insert mode `insert(0, prefix.text)`; Sentinel mode `replace(0, 1, prefix.text)`. Then `addStyle(SpanStyle, start, end)` for each span of the prefix `AnnotatedString` and each tag range shifted by the prefix offset. Styles are added after the text is final, because in an `OutputTransformation` they are not tracked across later edits (`TextFieldBuffer.addStyle` docs).
- **InputTransformation** (mirrors the View `TextWatcher`, `ScheduleDetailsEditText.kt:102-201`), in this order:
  0. Sentinel mode, no change (a selection-only call): a selection start below 1 → `selection = TextRange(1, max(1, selection.max))` in the same edit, action `clamp` (`:263-268`).
  1. Sentinel mode: a change that touches `[0, 1)` → `revertAllChanges()` and cursor at 1 (`:111-116`).
  2. Partial tag deletion (FR-2): a change that removes characters of a tag without removing the whole tag → `revertAllChanges()` and select the whole tag (`:118-124, 141-147`; `PartialTagDeletionCapture`, `TagsStyles.kt:163-201`).
  3. Typing over a tag (FR-3, #556), skipped when the insertion types a space after a non-space character (rule 4 handles it, as the View checks the space at `:149-174` before the tag style at `:176-200`): an insertion strictly inside a tag → delete the whole tag, insert the typed text in its place without tag style, cursor after one character or the inserted range selected for more (`:176-200`; `TagStyleRemover`, `TagsStyles.kt:203-233`).
  4. Space to confirm (FR-4): an insertion that adds a space after a non-space character → parse the text after `base` into tag names the way `TagsDisplayParser.parse` does (each tag range and each unstyled gap is one name, leading `#` trimmed, `TagsStyles.kt:121-152`, `TagDisplayText.kt:24-25`), rewrite it as `#name ` per tag (`TagsStyles.kt:103-111`), rebuild the ranges, cursor at the next space after the typed position (`:149-174`). A Korean commit plus space can arrive as one change replacing the composing range, so the rule looks for a new space anywhere in the inserted text, not only a one-character insertion.
  5. Otherwise remap the tag ranges through `changes`: ranges before a change stay, ranges after shift, an insertion at a tag edge stays outside the tag (the View's exclusive spans).
- **Programmatic edits** (`state.edit`, which skips the `InputTransformation`): the 500 ms expansion and the Sentinel selection clamp update the selection only. Prefix refreshes and Save do not touch the state; Reset recreates it and the tag model together.
- **Selection** (`snapshotFlow { state.selection }`): Sentinel mode clamps a selection start below 1 to 1 (`:263-268`) as a fallback for selection changes that do not reach rule 0, which also covers Select All (`:287-300`); reversed ranges are read with `min`/`max` (#554, `:233-239`). The 500 ms expansion follows `TagSelectionAdjustHelper` (`TagsStyles.kt:235-260`): after 500 ms of no selection change, a selection end strictly inside a tag grows to the tag bounds; a cursor on the boundary of two adjacent tags is not expanded (`TagsStyles.kt:83-93`).
- **Tap block** (FR-7): a transparent sibling `Box` drawn over the field covers the prefix's line rectangles, computed from the `onTextLayout` result (`getLineForOffset`, `getLineTop`/`getLineBottom`, `getHorizontalPosition` at the prefix end). Compose delivers a down only to the topmost sibling under the pointer (unless `sharePointerInputWithSiblings`), so taps, long presses and double taps that start on the prefix never reach the field (`:216-231`). The overlay consumes them and logs `blocked`.
- **Save**: like `getCurrentTagTexts` (`:207-214`), parse the text after `base` with the model and show the tag names.

### Commits and PR
- `Docs #949 - ...` for `docs/spec/issue949/`; `Implement #949 - ...` with a body for each spike code commit, per `docs/guidelines/commit-rules.md`.
- Draft PR from `feature/issue949` to `epic/issue932`; never merged, closed after the results are posted.
- `docs/spec/issue949/` reaches `epic/issue932` through a separate docs-only PR from `feature/issue949-docs` (only `docs/spec/issue949/`), as #950 did.

### API availability (Compose BOM `2026.12.00` → `foundation` 1.13.1, per the BOM mapping page)
Confirmed from the foundation release notes and androidx-main sources; CI is the only compiler, so each item below names its fallback.
- `BasicTextField(state, …, inputTransformation, …, onTextLayout, …, outputTransformation, …)`, `TextFieldState.text`/`selection`/`composition`, `edit {}`: stable since 1.7.
- `TextFieldBuffer.changes` / `forEachChange`, `originalText`, `originalSelection`, `revertAllChanges`, `replace`, `insert`, `delete`, `selection` setter: present; the change-tracking APIs lost `@ExperimentalFoundationApi` in 1.13. If CI still reports them as experimental, add `@OptIn(ExperimentalFoundationApi::class)`.
- `TextFieldBuffer.addStyle(SpanStyle, Int, Int)`: since 1.9 (`AnnotatedOutputTransformation` folded into `TextFieldBuffer`), callable only from an `OutputTransformation`, not tracked.
- Not used: the `TrackedRange` / `ExpandPolicy` overloads (need `ComposeFoundationFlags.isBasicTextFieldStyledTextEnabled`, Q-2 b); the `TextFieldState(…, onTextChanged)` constructor (added in 1.14 alpha). There is no public composition flag on `TextFieldBuffer` (`hasComposition()` is internal), so the `InputTransformation` cannot tell whether a change is a composing update; it logs `state.composition` read before the edit instead.
- `BasicTextField(value, onValueChange)` and `VisualTransformation` are deprecated in 1.13, so `PlaneatTextField` (`core/designsystem/.../component/PlaneatTextField.kt:35-72`) is on a deprecated overload; the results comment notes this for #961/#962 (OQ-1).

### Risks
| ID | Risk | Fallback or how the spike shows it |
|----|------|------------------------------------|
| R-1 | An `InputTransformation` that changes the text makes the edit restart the IME (`restartImeIfContentChanges`), which may commit or break a composing Hangul syllable (the core FR-1 risk) | C2, C3 record it per keyboard; if it fails, FR-1/2/3 fail and the field stays View (OQ-3) |
| R-2 | Insert mode wedge: cursor or selection start at offset 0 drawn before the prefix; highlight and Copy include the prefix | Q-1 Sentinel mode; C7 runs both |
| R-3 | The IME sees the transformed text (prefix included): autocorrect or suggestions may target prefix characters; after a Read-mode refresh the IME's cached offsets are stale | C7 (autocorrect next to the prefix), C12 (both Refresh modes) |
| R-4 | `TextHandleMove` haptic fires before the selection is committed | Q-5 filter decides one post later; if it cannot tell cases apart, `Haptic: View` is the fallback (OQ-9) |
| R-5 | Overlay rectangles misaligned with the text (decorator padding, scroll) | No decorator padding, field not scrollable (wraps); C9 taps both prefix lines of F4 |
| R-6 | Compose `BaselineShift` rounding or sign differs from the assumption | Readout shows the numbers; C8 compares screenshots with the View |
| R-7 | An API above is missing or experimental in 1.13.1 | CI error → opt-in or drop that switch value; record in the results |
| R-8 | Any text edit an `InputTransformation` makes (`TextFieldBuffer.replace`, as rules 3 and 4 do) commits the composition, so in C3 the first jamo can be committed alone and `ㄱ ㅏ` shows `ㄱㅏ` instead of `가` | A Compose API limit, not a spike bug: record it in C3 and in the results (FR-1, FR-3) |

## Tasks
1. Add `debugImplementation(libs.androidx.compose.foundation)` to `app/build.gradle.kts`, and `Spike949Activity` (edge-to-edge, `PlaneatTheme`, placeholder screen) registered only in `app/src/debug/AndroidManifest.xml`.
   - **Verify**: `git diff --name-only origin/epic/issue932` lists only `app/build.gradle.kts`, `app/src/debug/**` and `docs/spec/issue949/**`; the gradle diff adds only that line; the activity is in no `src/main` manifest. CI compiles it in Task 12.
2. Write `Spike949Prefix.kt`: the five fields' fixed instants, the prefix builder (date/time in the chosen zone, red when overdue and not done, ` ↩ <repeat>  ` with bold and baseline shift on `↩`), the shift math and `Shift` modes.
   - **Verify**: code review against the Spike screen section (red rule matches `ScheduleTimingDisplayFormatter.kt:178-199`; spaces match `:175, 205-212`); compiles in CI.
3. Write `Spike949Tags.kt`: tag range model with `base`, remap through a list of (original range, new range) changes, parse (as `TagsDisplayParser`), format (`#name ` per tag), adjacent-tag rule for the expansion.
   - **Verify**: code review: parse of `·[#a][#b] [#c] ` gives `a, b, c`; parse of unstyled `#a#b` gives `a#b` (OQ-6); compiles in CI. (Debug code has no unit test path in CI.)
4. Write `Spike949InputTransformation.kt` with the five rules in order, both `base` values, and a log line per call.
   - **Verify**: code review against Field behavior (each rule cites its View line); compiles in CI.
5. Write `Spike949OutputTransformation.kt`: Insert/Sentinel, prefix styles and tag styles added after the text is final, prefix read from snapshot state (`Read`) or captured per instance (`Recreate`).
   - **Verify**: code review; the field passes a new instance only in `Recreate` mode; compiles in CI.
6. Write `Spike949Field.kt`: `BasicTextField(TextFieldState)` wiring, `onTextLayout`, the prefix overlay, the Sentinel selection clamp, the 500 ms expansion with `Expand` modes.
   - **Verify**: code review against Field behavior; compiles in CI.
7. Write `Spike949Haptics.kt`: `LocalHapticFeedback` wrapper with `OQ9 | View | Off`, deferred decision for `TextHandleMove`, log per call.
   - **Verify**: `LongPress` is never dropped in `OQ9`; `View` drops all while the selection start ≤ prefix boundary; compiles in CI.
8. Write `Spike949State.kt`, `Spike949Screen.kt`, `Spike949Log.kt`: the five fields, header switches and buttons, `Auto` refresh, readout, Save; wire into `Spike949Activity`.
   - **Verify**: every switch value appears in the readout and in the log `cfg`; compiles in CI.
9. Write `Spike949ViewSeeder.kt`: `@EntryPoint` for `TagRepository` and `ScheduleRepository`; `Seed View items` creates the tags and four items V1–V4 matching F1–F4 (timing and tags), titled `S949 V1`… so they are easy to find.
   - **Verify**: no `src/main` change; no reference to `core:component:schedulelist` classes; compiles in CI.
10. Complete the device test procedure below: setup and environment commands, exact chip labels, step-by-step instructions per check, keeping the pass criteria already written. Done before the device run.
    - **Verify**: every check C1–C14 has steps, the variants and keyboards to run, a View step where marked, and its pass criterion; FR-1 to FR-9, OQ-5, OQ-6, OQ-7, OQ-9 each map to at least one check.
11. Open the docs-only PR from `feature/issue949-docs` (only `docs/spec/issue949/`) to `epic/issue932`.
    - **Verify**: the PR diff contains only `docs/spec/issue949/**`.
12. Open the draft PR from `feature/issue949` to `epic/issue932` and fix compile errors until CI passes.
    - **Verify**: CI "Build check (debug)" and "Build check (release)" pass on the PR.
13. Build and install the debug APK, seed the View items, run the procedure on the phone with Gboard and the device default keyboard (Korean layout), and the View runs. (User; needs the device.)
    - **Verify**: every check has a recorded result per variant and keyboard and a View result where marked; logs and recordings saved; environment recorded.

After Task 13, the coding side fills the templates from the results grid; the #949 comment is posted only after the user approves its text, and then the draft spike PR is closed without merging.

## Verification
testStrategy: unit+ui

### Automated checks
- **Unit**: none can run for this change. `app` has no unit test source set, the spike is debug-only, and CI's release job (`jacocoTestReportJvm`, `jacocoTestReportRelease`) does not compile the app's debug code; it still runs the other modules' existing tests, which this change does not touch (NFR-6).
- **Build**: CI "Build check (debug)" (`assembleDebug`) is the only compile of the spike code.
- **Scope check**: `git diff --name-only origin/epic/issue932` on the spike branch shows only `app/build.gradle.kts` (one `debugImplementation` line), `app/src/debug/**` and `docs/spec/issue949/**`.
- **UI**: `unit+ui` because the spike is Compose UI, but there is no automated UI QA: D13 rules out Compose UI tests and this environment has no device, so the UI check is the user's manual run (Task 13) against the procedure below.

### Device test procedure (pass criteria fixed before the run; steps completed in Task 10)
Environment record: device model, Android version and API level, keyboard package and version for Gboard and the default keyboard (both on the Korean layout; if the default is Gboard, only Gboard is run and that is recorded, OQ-8). Variants: P-I = `Prefix: Insert`, P-S = `Prefix: Sentinel`; R-R / R-C = `Refresh: Read / Recreate`; H-9 / H-V = `Haptic: OQ9 / View`. Keyboards: K-G = Gboard, K-D = device default. Unless a check names them, run with `Refresh: Read`, `Haptic: OQ9`, `Expand: On`, `Shift: Compose`, `Auto: Off`. View = the same steps on the seeded item in the All screen (OQ-4); a Compose result that only matches a View defect is reported as that defect, not a pass.

#### Setup (once, before the first check)
1. Build and install from `feature/issue949` on a machine with Google Maven access, with the phone connected over adb (CI publishes no APK):
   ```
   ./gradlew :app:installDebug
   ```
2. Start from an empty debug database, so the View items exist once (this also clears every other piece of data of the debug app):
   ```
   adb shell pm clear com.nlab.reminder.debug
   ```
3. Start the spike screen:
   ```
   adb shell am start -n com.nlab.reminder.debug/com.nlab.reminder.apps.spike.issue949.Spike949Activity
   ```
4. Tap `Seed View items` once. The readout line `seed:` shows `seed done items=S949 V1,…` (or `seed failed …`). Each tap adds V1–V4 again; to start over, repeat step 2.
5. Record the environment:
   ```
   adb shell getprop ro.product.model
   adb shell getprop ro.build.version.release
   adb shell getprop ro.build.version.sdk
   adb shell ime list -s
   adb shell settings get secure default_input_method
   adb shell dumpsys package com.google.android.inputmethod.latin | grep versionName
   adb shell dumpsys package <default keyboard package from ime list> | grep versionName
   ```
   Switch keyboards with `adb shell ime set <id from ime list -s>` or the keyboard switcher. On each keyboard, switch to the Korean layout before typing (the Latin layout only where a step says so).
6. Turn on touch feedback in the system sound and vibration settings: the field's haptics go through the View's `performHapticFeedback`, which follows that setting (C9, C10). Optional: `adb shell settings put system show_touches 1`, so recordings show the taps.
7. Per check and variant, capture the log, and for the composition checks (C1–C3, C12, C14) a screen recording:
   ```
   adb logcat -c
   adb logcat -v time -s Spike949 > c1-PI-KG.log
   adb shell screenrecord /sdcard/c1-PI-KG.mp4   # Ctrl+C to stop, then: adb pull /sdcard/c1-PI-KG.mp4
   adb exec-out screencap -p > c8-F2-done-off.png
   ```
8. View runs: open the debug app from the launcher (or `adb shell am start -n com.nlab.reminder.debug/com.nlab.reminder.apps.ui.MainActivity`), open All and find `S949 V1` to `S949 V4` (V1–V4 = F1–F4; V2 has `#a #b #c`, since the View cannot show adjacent tags). The View field saves its tags when it loses focus: tap another item's title to save. The View writes no `Spike949` log, so record its result from the screen and the recording.

#### Screen controls
Each chip cycles through its values when tapped; its label shows the current value. Tapping a chip keeps the field's focus and keyboard.

| Chip | Values | Effect |
|------|--------|--------|
| `Prefix:` | `Insert`, `Sentinel` | Prefix mapping (Q-1). Clears the focus and recreates the fields (typed text is lost). F5 always uses Insert. |
| `Refresh:` | `Read`, `Recreate` | How a prefix refresh reaches the field (Q-4). |
| `Haptic:` | `OQ9`, `View`, `Off` | Haptic filter (Q-5). |
| `Expand:` | `On`, `Guard`, `Off` | The 500 ms expansion to tag bounds (OQ-7). Its timer starts on a selection change, so switching to `On` does not expand a selection that is already there. |
| `Shift:` | `Compose`, `Raw` | Baseline shift of `↩` (FR-6). |
| `Done:` | `Off`, `On` | Completion of every field (an overdue prefix is red only when off). |
| `TZ:` | `Seoul`, `UTC`, `LA` | The zone the times are printed in; `UTC` makes the time text longer. |
| `Entry:` | `now`, `+2d` | entryAt; `+2d` makes F1, F3 and F4 overdue too. |
| `Auto:` | `Off`, `3s` | Cycles `TZ` every 3 s (C12). |
| `Save` | | Parses every field into tag names; readout `save:`. |
| `Clear focus` | | Clears the focus and closes the keyboard. |
| `Reset` | | Clears the focus and restores every field's text and tags; keeps the switches. |
| `Seed View items` | | Inserts V1–V4 for the View runs. |

Readout lines, from the top: `focus=<F> text="…" sel= comp= prefixLen=` (the focused field's state text: `·` is the sentinel, `[…]` a tag, `|` the cursor, `{…}` a selection; `comp=` is the composition range or `none`); `cfg=` (the switches, as in the log) with `done`, `tz`, `entry`, `auto`; `shift px= ascent= m=`; `action:` (the last input transformation call, its rule first: `clamp`, `sentinel-revert`, `partial-delete-revert`, `tag-replaced`, `space-confirm` or `remap`, then the field and the details; a call with no change and nothing to clamp, `none`, is logged but does not replace this line); `haptic:` (type, mode, `passed` or `dropped`, reason); `tap:` (`blocked down` or `blocked up`); `save:`; `seed:`. Each of these is also a log line; the log line is `input action=<rule> …`, and the log adds `input action=none`, `state`, `refresh`, `clamp` (the fallback clamp), `expand` and `expand-skip` lines (`Spike949Log.kt`).

| ID | Covers | Check | Run with | Pass criterion |
|----|--------|-------|----------|----------------|
| C1 | FR-1, FR-4 | In F1 and F3 at the end, type `#회의록` on the Korean layout, then space | P-I, P-S × K-G, K-D; View | While typing, the syllable is shown composing and each jamo lands once (no doubled or lost jamo, no early commit); after space the text is the tag `#회의록` in tag style, followed by one space, cursor right after the tag, before its trailing space (the View's position); Save lists it |
| C2 | FR-1, FR-2 | Compose `회의` after the last tag, delete it jamo by jamo with backspace, keep pressing backspace into the confirmed tag before it, then type `가` | P-I, P-S × K-G, K-D; View | Jamo-by-jamo deletion as normal Korean; the first backspace that reaches the tag deletes nothing and selects the whole tag; the next deletes the whole tag; the keyboard stays on the Korean layout and `가` composes normally |
| C3 | FR-1, FR-3 | Place the cursor inside `#여행` (between `여` and `행`) and within 500 ms type `가` on the Korean layout, then `나`; repeat with `Expand: Off` | P-I, P-S × K-G, K-D; View | The tag is removed and replaced by plain composing text; the syllables compose as typed (`가나`, no duplicate or broken syllable); the result has no tag style; cursor after the typed text |
| C4 | FR-2 | Backspace with the cursor right after a tag (`#work|`); select `or` inside `#work` and backspace; select from the middle of `#work` to the middle of `#회의` and backspace | P-I, P-S × K-G; View | Each partial deletion leaves the text unchanged and selects the whole tag it touched (first case: `#work`); a second backspace on a whole selected tag deletes it |
| C5 | FR-3 | Cursor inside `#work` (`#wo|rk`), within 500 ms type `x`; then paste `xyz` inside `#plan` | P-I, P-S × K-G; View | One character: tag replaced by `x`, no tag style, cursor after `x`; paste: tag replaced by `xyz`, the three characters selected |
| C6 | FR-4, OQ-6 | (a) Type `abc` then space; (b) type `#a#b` then space; (c) in F2 put the cursor between `#a` and `#b`, wait 1 s; long press `#b`; Save | P-I, P-S × K-G; View for (a), (b) | (a) becomes tag `#abc `; (b) becomes one tag `#a#b` (Save: `a#b`); (c) no expansion at the boundary, long press selects one tag only, Save lists `a`, `b`, `c` separately |
| C7 | FR-5, #554 | In F1, F3 and F4: long press the first tag and drag left and up into the prefix without the handle; drag the start handle into the prefix; Select All from the toolbar; Copy and paste into F5; delete all tags with backspace and look at the cursor; type a misspelled word right after the prefix and accept Gboard's suggestion | P-I, P-S × K-G, K-D; View | No prefix character is ever highlighted, copied, deleted or changed by the IME; the selection start never goes before the first tag position; with no tags the cursor is drawn right after the prefix, never before it |
| C8 | FR-6 | Screenshot F2 (overdue) and F3 (`↩`) with `Done` off, then on; `Shift: Compose` and `Raw`; same items in the View | P-I; View | `Shift: Compose`: the whole F2 prefix is red only when not done; `↩` is bold and sits higher than the baseline by the same pixel count as in the View (±1 px on a zoomed screenshot); `Raw` shows the opposite direction (records the sign difference) |
| C9 | FR-7 | Tap, double tap and long press on the prefix (both lines of F4, and F1), with the field unfocused and then focused with a cursor in the tags | P-I, P-S × H-9; View | No focus change, cursor and selection unchanged, no toolbar, no handles, no keyboard change, no haptic; the readout shows `blocked` |
| C10 | FR-7, OQ-9 | Long press the first tag of F1; drag a selection handle within the tags, then into the prefix | P-I, P-S × H-9, H-V; View | H-9: long press gives the LongPress haptic; handle moves within the tags give TextHandleMove; reaching or pushing into the prefix gives none. H-V: no haptic while the selection starts at the first tag (long press on the `#` of the first tag; a long press on `work` selects without `#` and passes). Record which mode can be told apart (OQ-9 fallback) |
| C11 | FR-8, OQ-5 | Cursor after `#work ` in F1; switch `TZ`, `Done`, `Entry`; then with `#회의` selected, switch them again | P-I, P-S × R-R, R-C × K-G; View | The cursor and the selection stay on the same characters after every refresh (OQ-5; the View moves to the end, recorded as the intended difference) |
| C12 | FR-8, OQ-5, FR-1 | `Auto: 3s`; type `회의록 ` slowly at the end of F3 so refreshes happen while composing | P-I, P-S × R-R, R-C × K-G, K-D | No refresh commits, duplicates or breaks the composing syllable; the final text is the tag `#회의록` (or the typed text if no space); keyboard stays Korean |
| C13 | FR-9 | Type unconfirmed `메모` after the tags of F2, then switch `Done`, `TZ`, `Entry`; Save | P-I, P-S × R-R, R-C; View (done via the checkbox, zone via system settings) | Only the prefix changes (text and red); tags, their styles and `메모` stay; Save lists the same tags before and after |
| C14 | OQ-7 | Tap inside `#work` and wait 1 s; select from inside `#work` to inside `#회의` and wait; on the Latin layout tap inside `#work` so the keyboard recaptures the word as a composition and wait 1 s; repeat with `Expand: Guard` | P-I, P-S × K-G, K-D; View | A cursor or selection end inside a tag grows to the tag bounds after about 500 ms; a Korean composition is never committed or broken by the expansion. For step 3 (Latin recapture) the pass is that the text is unchanged with no doubled or lost characters; record whether `comp=` clears and compare it with the View run rather than counting it as a fail (record On vs Guard). With `Expand: Guard`, a recaptured composition suppressing the expansion in steps 1–2 (`expand-skip`) is expected, not a fail |

Coverage: FR-1 → C1, C2, C3, C12; FR-2 → C2, C4; FR-3 → C3, C5; FR-4 → C1, C6; FR-5 → C7; FR-6 → C8; FR-7 → C9, C10; FR-8 → C11, C12; FR-9 → C13; OQ-6 → C6; OQ-7 → C14; OQ-9 → C10.

Per-item decision rule (OQ-3): an editing item (FR-1 to FR-5, FR-7 to FR-9) passes when every one of its checks passes with K-G and K-D in at least one `Prefix` mode (and one `Refresh` mode where it applies), using the same mode for all items. If any editing item fails, #962 keeps the whole field in View (`ScheduleDetailsEditText` in `AndroidView`); a failure is split out only if it can live outside the text field (for example an FR-6 styling shortfall), and the comment says for each failure whether it can be split.

#### Steps per check
Before every check: set the switches in its "Run with" column (the others at the defaults above), tap `Reset` and start the log (Setup 7). Repeat the steps for each listed variant and keyboard and fill one results grid row per run. "View" means the same steps on the seeded item named in brackets.

**C1** (F1, F3; View V1, V3)
1. Tap at the end of F1, after `#회의 `; the readout shows `|` at the end.
2. Type `#` (symbols page), then on the Korean layout `ㅎ ㅗ ㅣ ㅇ ㅡ ㅣ ㄹ ㅗ ㄱ`, slowly. Watch the composing syllable and `comp=`.
3. Press space. Read `action: space-confirm …` and the text: `[#회의록]` and one space, with `|` right after `]` and before the space (`[#회의록]| `), the View's position (N-1).
4. Tap `Save`: `save:` lists `회의록` for F1.
5. `Reset`, then steps 1–4 in F3, after `#plan `.
6. View: the same typing at the end of V1 and V3, then tap another item's title; record the text the View shows (N-2).

**C2** (F1; View V1)
1. Tap at the end of F1. On the Korean layout type `ㅎ ㅗ ㅣ ㅇ ㅡ ㅣ` (`회의`, the last syllable still composing).
2. Press backspace one key at a time until the typed text is gone; record each state (`의`, `으`, `ㅇ`, `회`, …).
3. Press backspace once more: the space after `#회의` is deleted (`[#회의]|`).
4. Press backspace: nothing is deleted and `#회의` is selected (`{[#회의]}`, `action: partial-delete-revert`).
5. Press backspace: `#회의` is deleted.
6. Type `ㄱ ㅏ`: `가` composes; the keyboard is still on the Korean layout.
7. View: the same on V1.

**C3** (F3; View V3)
1. Set `Expand: Off`, tap inside `#여행` and drag the cursor handle between `여` and `행`; the readout shows `[#여|행]`.
2. Set `Expand: On` (nothing expands, the selection has not changed since), then type `ㄱ ㅏ ㄴ ㅏ`.
3. Record `action: tag-replaced …` on the first jamo, then `가나` composing normally, with no tag brackets around it and `|` after `나`. If the first jamo is committed alone and the text shows `ㄱㅏ…`, record it as R-8 (N-5).
4. `Reset`, then steps 1–3, leaving `Expand: Off` in step 2.
5. View: put the cursor between `여` and `행` of V3 and type within 500 ms of lifting the finger (otherwise the View selects the whole tag first; record which happened).

**C4** (F1; View V1). Run the Compose steps with `Expand: Off`: the expansion would grow a partial selection to the whole tag before backspace is pressed. In the View, press backspace within 500 ms of lifting the handle.
1. Put the cursor right after `#work`, before its space (`[#work]|`). Backspace: the text is unchanged and `#work` is selected. Backspace again: `#work` is deleted.
2. `Reset`. Long press `work` and drag the handles to select only `or`. Backspace: the text is unchanged and `#work` is selected.
3. `Reset`. Select from the middle of `#work` to the middle of `#회의` with the handles. Backspace: the text is unchanged and the selection becomes `#work` through `#회의` (both tags, the View's combined range). Backspace again: both are deleted.
4. View: the same on V1.

**C5** (F1, F3; View V1, V3). Compose steps with `Expand: Off`, as in C4.
1. Put the cursor between `wo` and `rk` of `#work` and type `x` on the Latin layout: `x` replaces `#work`, without tag style, `|` after `x`.
2. Copy `xyz` (for example type it at the end of F5, select it, Copy), put the cursor inside `#plan` of F3, tap the cursor and choose Paste: `xyz` replaces `#plan` and the three characters are selected.
3. View: the same on V1 and V3, as fast as possible after placing the cursor.

**C6** (F1, F2; View V1 for a and b)
1. (a) At the end of F1, on the Latin layout, type `abc` and space: `[#abc] `.
2. (b) `Reset`. At the end of F1 type `#a#b` and space: one tag `[#a#b]`; `Save` lists `a#b`.
3. (c) `Reset`. In F2 put the cursor between `#a` and `#b` (`[#a]|[#b]`) and wait 1 s: nothing changes and no `expand` line is logged. Long press `b`: after the expansion only `#b` is selected. `Save`: F2 lists `a`, `b`, `c`.
4. View: (a) and (b) on V1 (N-2).

**C7** (F1, F3, F4; View V1, V3, V4)
1. Long press the first tag and, without lifting, drag left and up into the prefix; lift. Record the highlight and `sel=`.
2. Drag the start handle into the prefix and lift.
3. Long press a tag and tap Select all in the toolbar. Record the highlight and `sel=`.
4. Tap Copy, then paste at the end of F5: F5 gains only tag text, no prefix text.
5. `Reset`. Tap at the end of F1 and press backspace until every tag and space is gone. Record where the cursor is drawn (right after the prefix, never before it) and `sel=`.
6. `Reset`. Put the cursor before the first tag of F1 by tapping the left edge of `#work` (`|[#work]` in Insert, `·|[#work]` in Sentinel), switch to the Latin layout, type `teh` and tap Gboard's suggestion `the` (K-G only). The prefix is unchanged.
7. View: steps 1–6 on V1, V3 and V4.

**C8** (F2, F3; View V2, V3)
1. With `Done: Off` and `Shift: Compose`, take a screenshot; then `Done: On`, screenshot; then `Done: Off` with `Shift: Raw`, screenshot.
2. Note the `shift` readout line (`px`, `ascent`, `m`).
3. View: screenshots of V2 and V3, unchecked and checked.
4. Compare zoomed screenshots: the whole F2 prefix is red only when not done; `↩` is bold and sits above the baseline by the View's pixel count (±1 px); with `Raw` it sits below.

**C9** (F1, F4; View V1, V4)
1. Tap `Clear focus`. On F1's prefix: tap, double tap, long press. Then the same on both lines of F4's prefix (F4's prefix ends on the second line; if it fits on one line on this phone, record that and run F4 on its one line).
2. Tap after the last tag of F1 to focus it, then repeat step 1's gestures on F1's and F4's prefix.
3. Each time: `tap: blocked down …` then `blocked up …`; `focus=` and `sel=` unchanged; no toolbar, handles, keyboard change or vibration; `haptic:` unchanged.
4. View: the same on V1 and V4.

**C10** (F1; View V1)
1. `Haptic: OQ9`. Long press `#work`: a vibration and `haptic: … type=LongPress … passed`.
2. Drag the end handle across `#회의` and back: `TextHandleMove … passed`.
3. Drag the start handle left into the prefix: when it stops at the first tag, `… dropped moved=<n><=boundary=<n>`.
4. `Haptic: View`, then steps 1–3, but in step 1 long press the `#` of `#work`: `dropped` while the selection starts at the first tag, the long press included. Record `sel=` after the long press: a long press on `work` selects `work` without `#`, which starts after the boundary and passes in H-V, so if the long press on `#` does not select from the `#` either, record that H-V's long press case could not be reached.
5. Record per mode which haptics were felt and the log lines, and whether OQ9 told the cases apart (OQ-9).
6. View: the same on V1 (long press the `#` of `#work` too).

**C11** (F1; View V1)
1. Put the cursor after `#work ` (`[#work] |[#회의]`).
2. Tap `TZ` (Seoul to UTC makes the prefix longer), then `Done`, then `Entry`. After each, the readout still shows `[#work] |[#회의]` and the drawn cursor is still before `#회의`.
3. Long press `회의` and wait for the expansion to `#회의`, then step 2 again: the selection stays on `#회의`.
4. Steps 1–3 with `Refresh: Recreate`.
5. View: with the cursor in V1's detail field, check V1's checkbox, then change the system time zone (Settings, date and time); record where the cursor goes.

**C12** (F3)
1. `Auto: 3s`. Put the cursor at the end of F3.
2. On the Korean layout type `ㅎ ㅗ ㅣ ㅇ ㅡ ㅣ ㄹ ㅗ ㄱ` and space, one key about every 1.5 s, so that `refresh cause=auto` lines fall between keys.
3. Record: no jamo lost or doubled; no early commit (the `state … comp=` lines keep a composition range until the space); the final text `[#회의록] `; the keyboard still on the Korean layout.
4. `Auto: Off`, then steps 1–3 with `Refresh: Recreate`.

**C13** (F2; View V2)
1. At the end of F2 type `메모` without a space. Tap `Save` and note `save:`.
2. Tap `Done`, `TZ` and `Entry`. After each, only the prefix text and its red change; the tags, their styles and `메모` stay.
3. `Save`: the same list as in step 1.
4. Steps 1–3 with `Refresh: Recreate`.
5. View: on V2 type `메모` at the end, then check the checkbox and change the system time zone; record the text.

**C14** (F1; View V1)
1. Tap inside `#work` (between `o` and `r`) and wait 1 s: the selection grows to `#work` (`{[#work]}`, an `expand` line).
2. Select from inside `#work` to inside `#회의` with the handles and wait 1 s: the selection grows to `#work` through `#회의`.
3. Switch the keyboard to the Latin layout and tap inside `#work` (between `o` and `r`). Check that the readout's `comp=` shows a range (Gboard recaptures the word under the cursor as a composition; if it shows `none`, record that this keyboard does not recapture and skip the rest of this step). Wait 1 s. Record the `expand` or `expand-skip` line, whether `comp=` clears, and that the text is unchanged (no doubled or lost characters).
4. Steps 1–3 with `Expand: Guard`.
5. View: steps 1–3 on V1.

#### Notes from the implementation (read before the run)
- **N-1 (C1).** After a space confirms a tag, the spike puts the cursor where the View does: at `indexOf(' ', <typed space position>)` in the new text (`ScheduleDetailsEditText.kt:162-170`), which is the new tag's trailing space itself. The cursor therefore sits right after the tag, before its space, and C1's criterion judges that position (the View run shows the same).
- **N-2 (C1, C6).** The View names a gap `unwrapTagDisplayText(gap).trim()`, which strips `#` before the whitespace, and a typed gap always starts with the previous tag's space. So in the View, typed `#회의록` becomes the name `#회의록` (shown `##회의록`) and typed `#a#b` the name `#a#b` (shown `##a#b`). The spike trims the whitespace first and gives `회의록` and `a#b`, as the criteria expect. If the View run shows `##`, report it as a View defect (OQ-4).
- **N-3.** A space typed strictly inside a tag confirms it as the View does: rule 3 is skipped when the insertion types a space after a non-space character, the remapped tag grows over the space and `#wo rk` becomes one tag `wo rk` (Field behavior). No check depends on it.
- **N-4 (IME flags).** The Compose field sends `TYPE_CLASS_TEXT | TYPE_TEXT_FLAG_MULTI_LINE` with no auto-correct and no capitalization flag; the View sends the raw `TYPE_CLASS_TEXT` without `MULTI_LINE` (`ContentViewHolder.kt:112`). If a keyboard behaves differently between the two (Enter key, suggestions in C7 step 6), record it in the results' API notes.
- **N-5 (C3, R-8).** Any text edit an `InputTransformation` makes commits the composition (`TextFieldBuffer.replace`), so rule 3 replacing the tag on the first jamo can commit `ㄱ` and the next jamo then starts a new syllable (`ㄱㅏ`). This is a limit of the Compose API, not a spike bug; record it as a C3 failure with that cause.

### Results grid
Fill one row per run; it feeds the #949 results comment.

| Check | Prefix | Refresh | Haptic | Expand | Keyboard | Result (P/F) | Observation | Files |
|-------|--------|---------|--------|--------|----------|--------------|-------------|-------|
| C1 | P-I | R-R | H-9 | On | K-G | | | |
| C1 | View | – | – | – | K-G | | | |

### Result comment template (#949)
Fill the `<...>` parts from the results grid; post only after the user approves the text.

````markdown
## Spike results

Spike code: draft PR #<number> from `feature/issue949` @ `<sha>` (closed without merging). Procedure and pass criteria: `docs/spec/issue949/plan.md`, written before the device run. Compose foundation 1.13.1 (BOM 2026.12.00).

### Environment
| Item | Value |
|------|-------|
| Device | <model> |
| Android | <version> (API <sdk>) |
| Gboard (K-G) | `<package>` <versionName>, Korean layout |
| Default keyboard (K-D) | `<package>` <versionName>, Korean layout (or "same as Gboard") |

### Results per item
P = pass, F = fail, – = not run. Compose cells give the result in the chosen mode; the mode comparison follows.

| Item | Checks | Compose K-G | Compose K-D | View K-G | View K-D | #962 decision | Notes |
|------|--------|-------------|-------------|----------|----------|---------------|-------|
| FR-1 Korean composition | C1, C2, C3, C12 | <P/F> | <P/F> | <P/F> | <P/F> | <Compose/View> | |
| FR-2 Partial tag deletion | C2, C4 | <P/F> | <P/F> | <P/F> | <P/F> | <Compose/View> | |
| FR-3 Typing over a tag (#556) | C3, C5 | <P/F> | <P/F> | <P/F> | <P/F> | <Compose/View> | |
| FR-4 Space confirms; adjacent tags | C1, C6 | <P/F> | <P/F> | <P/F> | <P/F> | <Compose/View> | |
| FR-5 Prefix not editable or selectable (#554) | C7 | <P/F> | <P/F> | <P/F> | <P/F> | <Compose/View> | |
| FR-6 Prefix styles | C8 | <P/F> | – | <P/F> | – | <Compose/View/split> | <shift px Compose vs View> |
| FR-7 Prefix tap block; haptics | C9, C10 | <P/F> | – | <P/F> | – | <Compose/View> | <OQ-9 mode that works> |
| FR-8 Selection on prefix refresh | C11, C12 | <P/F> | <P/F> | <P/F> | – | <Compose/View> | |
| FR-9 Refresh keeps typed text | C13 | <P/F> | – | <P/F> | – | <Compose/View> | |
| OQ-7 500 ms tag-bounds expansion | C14 | <P/F> | <P/F> | <P/F> | <P/F> | <Compose/View> | <On vs Guard> |

### Mode comparison
| Check | P-I | P-S | R-R | R-C | H-9 | H-V | Notes |
|-------|-----|-----|-----|-----|-----|-----|-------|
| C<n> | <P/F> | <P/F> | <P/F> | <P/F> | <P/F> | <P/F> | |

### Decision for #962
- **Field**: <pure Compose with Prefix <Insert/Sentinel>, Refresh <Read/Recreate>, Haptic <OQ9/View>, Expand <On/Guard> | View (`ScheduleDetailsEditText` in `AndroidView`) because <failing items>>
- **Failures and whether each can be split out of the field (OQ-3)**: <item: yes/no, why> (or "None")
- **API notes**: #962's field uses the `TextFieldState` overload, unlike `PlaneatTextField` (value overload, deprecated in foundation 1.13); tag ranges live in a side model because styled `TextFieldState` needs `ComposeFoundationFlags.isBasicTextFieldStyledTextEnabled`. IME flags: the Compose field sends `TYPE_CLASS_TEXT | TYPE_TEXT_FLAG_MULTI_LINE` (no auto-correct, no capitalization), the View the raw `TYPE_CLASS_TEXT` without `MULTI_LINE` (`ContentViewHolder.kt:112`); <keyboard difference seen, or "no difference seen">. <An InputTransformation text edit commits the composition (R-8), if C3 showed it.>

### New intended differences for #932
- Cursor and selection stay on the same characters when the prefix refreshes (the View moves to the end) (OQ-5).
- <long press on the first tag gives the normal haptic (OQ-9), if H-9 passed>
- <other differences found> (or "None")

### View defects found (OQ-4)
- <defect, check, what the View did> (or "None")

### Artifacts
Logs (`adb logcat -s Spike949`), screenshots and screen recordings: <where they are>
````

---

## Device results (2026-12-18)
Run on a Pixel 6, Android 17 (API 37), Gboard 18.8.4 on the Korean and English layouts, against `feature/issue949` @ `32e92ab5`. Full results: [#949 results comment](https://github.com/skaengus2012/REMINDER_ANDROID/issues/949#issuecomment-7851081507).

- **C3 fails in every Compose mode** (FR-1, FR-3): typing Korean over a tag gives `ㄱㅏ나`, because the tag is replaced on the first jamo (N-5, R-8). The View field breaks the same way.
- **C12 fails in every mode** (FR-1, FR-8): a prefix refresh while a syllable is composing breaks it (`회의록` becomes `회으ㅣ록`). With `Auto: Off` the same typing is correct.
- **C7 fails with `Prefix: Insert`** (FR-5) and passes with `Sentinel`.
- Every other check passes in both `Prefix` modes. `Haptic: OQ9` tells the cases apart, so no fallback is needed.

### Decision for #962
By the OQ-3 rule, **#962 keeps the whole field in View** (`ScheduleDetailsEditText` in `AndroidView`). Neither failure can be split out of the field: C3 is the text edit itself, and C12's refresh happens inside the field.

The two new behaviors found in Compose (the cursor stays on the same characters when the prefix refreshes, and pending text stays plain when the done state changes) do not apply while the field stays in View.

### View defects
The run found three defects in the current View field: `##` shown after a space confirms a tag, Korean typed over a tag breaking the first syllable, and the second backspace sometimes not deleting the first tag (2 of 9 runs). They exist in the app today, so they are proposed as bug issues separate from #932.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-13 | Initial draft with Q-1 to Q-5 open for Gate 2 | requirements.md (Gate 1 approved), #949, #932, #950 plan (`feature/issue950`) |
| 2026-12-13 | Resolved Q-1 to Q-5 with the recommended answers | User (Gate 2) |
| 2026-12-14 | Completed the device test procedure (Task 10): setup, screen controls, steps per check, notes N-1 to N-3 | Spike code (Tasks 1–9) |
| 2026-12-14 | Review round 1: rule 0 (Sentinel clamp in the same edit) and the space exception to rule 3; keyboard flags; readout `action` first; C1 cursor criterion, C10 step 4 (long press `#`), C14 step 3 (recaptured composition over `#work`) and criterion; F4/V4 long repeat; R-8; notes N-1, N-3 to N-5; IME flags in the results template | Review round 1 |
| 2026-12-14 | Review round 2: C14 uses F1/V1 only; step 3 passes on unchanged text, `comp=` clearing is recorded and compared with the View | Review |
| 2026-12-19 | Added the device results and the decision for #962 (whole field stays in View by the OQ-3 rule) | #949 device run |
