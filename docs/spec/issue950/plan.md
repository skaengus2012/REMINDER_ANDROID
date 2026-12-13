# Plan: [Task] Spike: text field gestures and focus inside LazyColumn (#950)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/950
- Requirements: docs/spec/issue950/requirements.md
- Created: 2026-12-13
- Last Updated: 2026-12-13

## Context/Goals
Find out on the physical device whether long-press drag, focus scroll and the keyboard behave as #932 requires when title and note are Compose text fields inside a `LazyColumn`, decide how non-focused rows render their text (FR-7), and draft the pointer ownership table for #932 (FR-8). #954, #956 and #961 wait on this, so the spike stays inside its 1–2 day time box (NFR-1).

The code is throwaway: it lives on `feature/issue950` in a draft PR to `epic/issue932` that CI compiles and that is closed without merging once the results are posted (OQ-1). Nothing can be built or run in this environment (no device, no local Android build), so the coding side delivers code that passes CI plus a test procedure with pass criteria written before the device run; the user runs it on the phone.

## Requirements
FR-1 to FR-8 and NFR-1 to NFR-4 of [requirements.md](requirements.md), with the Gate 1 answers to OQ-1 to OQ-10.

## Architecture/Design

### Decisions resolved at Gate 2 (2026-12-13, user approved the recommended answers)
- **Q-1 Which `BasicTextField` API the spike uses.** Decided: the value-based `BasicTextField` through the existing `PlaneatTextField` (the only text field in the design system; `TextFieldState` is not used anywhere in the repo).
- **Q-2 Where the row's long-press detector sits relative to the text field.** Decided: both, behind a switch: the standard `detectDragGesturesAfterLongPress` on the row (Main pass, runs after the text field), and an Initial-pass detector that claims the gesture at the long-press timeout unless the row has a range selection.
- **Q-3 How the View list gets "the same data" for the OQ-10 comparison.** Decided: the user adds the same items (fixed list below) by hand in the All screen before the View run.
- **Q-4 What decides FR-7 when both rendering variants pass every check.** Decided: always `BasicTextField` (simpler); the swap variant stays the measured fallback if #968's release performance check fails.
- **Q-5 Whether `docs/spec/issue950/` reaches `epic/issue932`.** Decided: a separate docs-only PR (`feature/issue950-docs`, only `docs/spec/issue950/`) is merged into `epic/issue932`; the spike code PR stays draft and is closed unmerged.

### Where the code lives
Everything is debug-only. No file under `src/main` of any module changes, and nothing reaches release.
```
app/
├── build.gradle.kts                       # + debugImplementation(libs.androidx.compose.foundation)
│                                          # + debugImplementation(libs.androidx.recyclerview)
└── src/debug/
    ├── AndroidManifest.xml                # + Spike950Activity, + Spike950ViewScrollLogInitializer meta-data
    └── kotlin/com/nlab/reminder/apps/spike/issue950/
        ├── Spike950Activity.kt            # entry point, edge-to-edge, PlaneatTheme
        ├── Spike950Screen.kt              # header switches, readout, LazyColumn
        ├── Spike950Row.kt                 # row: both rendering variants, long-press drag
        ├── Spike950State.kt               # dummy items, per-row TextFieldValue, switch state
        ├── Spike950ScrollLog.kt           # shared log format and scroll segment counter
        ├── Spike950ComposeScrollLogger.kt # per-frame log for the spike list
        └── Spike950ViewScrollLogInitializer.kt # per-frame log for the View list (debug hook)
```
- **Dependencies**: the app gets Compose runtime, ui and tooling from the convention plugin and `foundation-layout` transitively, but `LazyColumn` and `BasicTextField` need `foundation`, so it is added as `debugImplementation`. `recyclerview` reaches the app today only through `core:androidx:recyclerview`'s `api`, which #947 (draft PR #987) removes from the app, so the hook declares it as `debugImplementation` too. `PlaneatTextField` and `PlaneatTheme` come from `core:designsystem`, already an app dependency. No Material3.
- **Entry point (OQ-2)**: `Spike950Activity` is a plain `ComponentActivity` (no Hilt), registered only in `app/src/debug/AndroidManifest.xml` with `exported="true"` (needed for `adb shell am start`), `windowSoftInputMode="adjustResize"` and the post-splash theme `Theme.Reminder.App`, matching `MainActivity`. It calls `enableEdgeToEdge()` like `MainActivity`. Started with:
  ```
  adb shell am start -n com.nlab.reminder.debug/com.nlab.reminder.apps.spike.issue950.Spike950Activity
  ```

### Spike screen
- **Data (OQ-2, Q-3)**: an in-memory list of 20 items, `Item 01` to `Item 20`, title only except: `Item 04` has a one-line note, `Item 07` a three-line note, `Item 10` a title long enough to wrap to two lines, `Item 14` a two-line note. The exact strings are written in the test procedure so the user can enter the same items in the All screen. Each row holds its title and note as `TextFieldValue` in snapshot state, so the selection (cursor vs range) is readable for the contract gate. Edits stay in memory; a header button resets the data.
- **Row**: title (`PlaneatTypography.bodyLarge`) and note (`bodyMedium`), the View row's styles (`layout_schedule_adapter_item_content.xml`), with padding close to the View row. Title: IME action Next moves focus to the note. Note: Enter inserts a line break (#932 spec corrections). No detail field (OQ-5).
- **Header switches** (one build tests every combination; the current values are part of every log line):
  - Rendering (OQ-3): `Field` = always `PlaneatTextField`; `Swap` = `BasicText` until tapped, then the row's title and note become `PlaneatTextField`s, the tapped field gets focus with the cursor at the tapped character (`TextLayoutResult.getOffsetForPosition`), and the row goes back to `BasicText` when focus leaves it.
  - Detector (Q-2): `Main` or `Initial` (see below).
  - Disable on drag: `enabled=false` (the contract's "fields are disabled") or `readOnly` (alternative, recorded because disabling a focused field may drop focus and hide the keyboard; requirements, Conflicts and Notes).
  - Row bringIntoView: `Off` = the text field's own behavior only (it brings the cursor into view); `On` = the row also calls `BringIntoViewRequester.bringIntoView()` for its whole bounds on focus gain, the candidate for "minimal scroll to fully visible".
  - Buttons: Clear focus, Reset data.
- **Readout** (one line under the header): focused row and field, selection collapsed or range, drag state, first visible index and offset, IME bottom inset, and the summary of the last focus scroll (segments, total scroll, final gap to the viewport bottom).
- **List**: `LazyColumn` with `key = item.id` and `.imePadding()` on its container, as `ScheduleListContent.kt:90` does for the View list. The focused row is kept by Compose's default pinning when scrolled out (D22); the spike adds nothing for it.

### Long-press drag (OQ-4)
- One minimal custom drag on the row: when it starts, LONG_PRESS haptic, the row is raised (`zIndex`) and follows the finger by `graphicsLayer { translationY }`; on release or cancel it returns to its place. No swap, mirror or auto scroll.
- Gate (interaction contract): a drag cannot start while the row's title or note has a range selection. When it starts, the row's fields are disabled per the Disable switch.
- `Main` detector: `Modifier.pointerInput { detectDragGesturesAfterLongPress(...) }` on the row. It sees events after the text field, so it shows whether the field's own long-press handling blocks it.
- `Initial` detector: `awaitEachGesture` reading `PointerEventPass.Initial`; if the pointer stays within touch slop for `viewConfiguration.longPressTimeoutMillis` and the gate is open, it claims the gesture and consumes every later change in the Initial pass so the text field and the list scroll see consumed events. If the field still shows selection handles or a toolbar at the same moment, that is recorded as the result.

### Scroll logging (OQ-10)
- Both lists write the same line format to logcat with tag `Spike950`, so a run can be filtered with `adb logcat -s Spike950` and compared side by side:
  ```
  scroll impl=<compose|view> run=<n> cfg=<render,detector,disable,biv> f=<frame> t=<ms> row=<id> top=<px> bottom=<px> vpBottom=<px> ime=<px> dy=<px>
  summary impl=<compose|view> run=<n> segments=<n> reversals=<n> totalDy=<px> gapBottom=<px>/<dp> gapTop=<px>/<dp>
  ```
  `top`/`bottom` are the focused row's edges in list viewport coordinates, `vpBottom` the visible list bottom, `dy` the scroll this frame. A segment is a run of frames with scroll movement; a new segment starts after 3 frames without movement or on a direction change (counted as a reversal). The counter is one plain Kotlin class shared by both loggers.
- Compose: on each focus gain and each IME inset change while focused, log every frame for 2 s (`withFrameNanos`), reading `LazyListState.layoutInfo` for the focused item and `WindowInsets.ime` for the inset; `dy` is the change of the focused item's offset.
- View (debug hook, no release code): `Spike950ViewScrollLogInitializer`, an `androidx.startup` initializer registered only in the debug manifest, registers `ActivityLifecycleCallbacks`; on each created activity it adds a global focus change listener to the decor view. When focus enters a view inside a `RecyclerView`, it finds that `RecyclerView` and the row (its direct child), adds a scroll listener for `dy`, and logs every frame for 2 s with `Choreographer` frame callbacks: row edges relative to the `RecyclerView`, `height - paddingBottom` as `vpBottom`, and the IME inset from `ViewCompat.getRootWindowInsets`. It touches no class of `core:component:schedulelist` and does nothing until a `RecyclerView` child gets focus. Because it only exists in this unmerged branch, it never reaches the epic.
- Screen recordings (`adb shell screenrecord`) are taken for the focus and keyboard checks, stepped frame by frame where the log is unclear.

### Pointer ownership table (FR-8, OQ-6)
Rows: scroll, swipe, long press, drag handle, selection button, text field, each with who owns the gesture, when, and what blocks it. Each row is marked either **verified on device by #950** (long press vs text field, scroll vs focused text field) or **from View code / contract, verify in #956, #959 or #960** (swipe: #960; drag handle: #956; selection button and drag-to-select: #959). The View references are those in requirements.md, Impact.

### Commits and PR
- `Docs #950 - ...` for `docs/spec/issue950/`, `Implement #950 - ...` (with body) for the spike code, per `docs/guidelines/commit-rules.md`.
- Draft PR from `feature/issue950` to `epic/issue932`; never merged, closed after the results are posted (OQ-1). Docs per Q-5.

## Tasks
1. Add `debugImplementation` for Compose `foundation` and `recyclerview` in `app/build.gradle.kts`, and `Spike950Activity` (edge-to-edge, `PlaneatTheme`, placeholder screen) registered in `app/src/debug/AndroidManifest.xml`.
   - **Verify**: `git diff --name-only origin/epic/issue932` lists only `app/build.gradle.kts`, `app/src/debug/**` and `docs/spec/issue950/**`; the `app/build.gradle.kts` diff adds only `debugImplementation` lines; the activity appears in no `src/main` manifest. CI "Build check (debug)" passes once the PR is open (Task 10).
2. Write `Spike950State.kt`: the 20 dummy items, per-row title and note `TextFieldValue`, switch state, focused row and drag state, reset.
   - **Verify**: the item strings match the list in the test procedure (Task 8); compiles in CI.
3. Write `Spike950Row.kt` with both rendering variants: `Field` (always `PlaneatTextField`) and `Swap` (`BasicText`, tap swaps both fields of the row and focuses the tapped one with the cursor at the tapped character; back to `BasicText` on focus loss); title Next to note; Enter in note inserts a line break.
   - **Verify**: code review against the Spike screen section; compiles in CI.
4. Add the long-press drag to the row: `Main` and `Initial` detectors, range-selection gate, haptic, row follows the finger and returns on release or cancel, fields disabled per the Disable switch while dragging.
   - **Verify**: code review against the Long-press drag section (gate reads both fields' selection; Initial detector consumes only after it claims); compiles in CI.
5. Write `Spike950Screen.kt`: header switches and buttons, readout, `LazyColumn` with `imePadding`, row bringIntoView on focus when the switch is On; wire it into `Spike950Activity`.
   - **Verify**: every switch value is shown in the readout and passed to the log `cfg`; compiles in CI.
6. Write `Spike950ScrollLog.kt` (line format, segment counter) and `Spike950ComposeScrollLogger.kt`, and show the last summary in the readout.
   - **Verify**: the format matches the Scroll logging section; the counter starts a new segment after 3 still frames and counts a direction change as a reversal (checked by code review; debug-only code has no unit test path in CI).
7. Write `Spike950ViewScrollLogInitializer.kt` and register it in `app/src/debug/AndroidManifest.xml`.
   - **Verify**: no `src/main` file changes; the hook references no class of `core:component:schedulelist`; it logs `impl=view` with the same format; compiles in CI.
8. Complete the device test procedure in Verification below: setup and environment commands, the exact dummy item strings, and step-by-step instructions for each check, keeping the pass criteria already written there. Done before the device run.
   - **Verify**: every check C1–C13 has steps, the variants and keyboards to run, and a pass criterion; FR-1 to FR-6 each map to at least one check.
9. Write the two result comment templates in Verification below: the #950 results comment (environment, per-check pass/fail per variant and keyboard, FR-7 decision with reasons, new intended differences for #932) and the #932 pointer table draft (rows filled from View code and the contract, each marked verified by #950 or to verify in #956/#959/#960).
   - **Verify**: the #950 template covers every check and FR-7; the pointer table has the six rows, each with a source and a verification mark.
10. Open the draft PR from `feature/issue950` to `epic/issue932` and fix any compile errors until CI passes.
    - **Verify**: CI "Build check (debug)" and "Build check (release)" pass on the PR.
11. Build and install the debug APK, run the procedure on the phone with Gboard and the device default keyboard, and the View comparison runs. (User; needs the device.)
    - **Verify**: every check has a recorded result per variant and keyboard; logs and recordings are saved; environment is recorded.
12. Fill the templates with the results; after the user approves the text, post the results comment on #950 and the pointer table comment on #932, then close the draft PR without merging. (Posting needs the user's approval.)
    - **Verify**: both comments are on GitHub; the PR is closed, not merged.

## Verification
testStrategy: unit+ui

### Automated checks
- **Unit**: none can run for this change. `app` has no unit test source set, the spike is debug-only, and CI's release job (`jacocoTestReportJvm`, `jacocoTestReportRelease`) does not compile the app's debug code. CI's release job still runs the existing unit tests of the other modules, which this change does not touch (NFR-4).
- **Build**: CI "Build check (debug)" (`assembleDebug`) is the only compile of the spike code; there is no local Android build in this environment.
- **Scope check**: `git diff --name-only origin/epic/issue932` shows only `app/build.gradle.kts` (`debugImplementation` lines), `app/src/debug/**` and `docs/spec/issue950/**`.
- **UI**: there is no automated UI QA for this spike. D13 rules out Compose UI tests, and this environment has no device, so the Maestro UI step is skipped and marked manual. The UI check is the user's manual device run (Task 11) against the procedure below.

### Device test procedure (pass criteria fixed before the run; steps completed in Task 8)
Environment record per run: device model, Android version and API level, `long_press_timeout`, keyboard package and version for Gboard and the default keyboard. Variants: R-F = Rendering `Field`, R-S = Rendering `Swap`. Keyboards: K-G = Gboard, K-D = device default. The Detector switch matters only for C1–C5, so run those with both detectors; the Disable switch matters only once a drag starts on a focused row, so run C3 and C4 with both Disable modes. Record which combinations pass.

| ID | FR | Check | Run with | Pass criterion |
|----|----|-------|----------|----------------|
| C1 | FR-1 | Long press on the title text of an unfocused row, keyboard down | R-F, R-S | The row lifts and follows the finger; no selection handles or text toolbar; the keyboard does not appear |
| C2 | FR-1 | Same as C1 on the note text | R-F, R-S | Same as C1 |
| C3 | FR-2, FR-6 | Title focused with only a cursor, keyboard up; long press on that title's text | R-F, R-S × K-G, K-D | Drag starts; the row's fields stop accepting input while dragging; the typed text stays visible. Record whether the keyboard stays up per Disable mode |
| C4 | FR-2, FR-6 | A row focused with only a cursor; long press on the text of another, unfocused row | R-F, R-S × K-G, K-D | Drag starts for the pressed row. Record what happens to focus and the keyboard |
| C5 | FR-3 | Range selection in a title (select a word); long press on that title's text, then on the same row outside the text | R-F, R-S | No drag starts in either place; the text field keeps its selection behavior |
| C6 | FR-4, FR-6 | Focus a title, type, fling the list until the row is off screen both ways, keep typing | R-F, R-S × K-G, K-D | The keyboard stays up; the typed characters are in that row's field when scrolled back; focus is not lost. Record whether typing scrolls the row back into view |
| C7 | FR-5 | Tap the title of a row that the keyboard will cover | R-F, R-S × K-G, K-D, both bringIntoView modes; View list | `segments=1`, `reversals=0`; the row is fully visible; `gapBottom` within 1 dp of 0; the same relation holds in the View run |
| C8 | FR-5 | Tap the visible part of a row partly above the list top | R-F, R-S × K-G, both bringIntoView modes; View list | `segments=1`; the row is fully visible; `gapTop` within 1 dp of 0; same relation as the View run |
| C9 | FR-5 | Tap a row that stays fully visible after the keyboard opens | R-F, R-S × K-G, both bringIntoView modes; View list | `totalDy=0` in Compose and View |
| C10 | FR-5, FR-6 | Move focus title to note (IME Next), then tap another visible row | R-F, R-S × K-G, K-D | No scroll when the target is visible; the keyboard does not hide and reappear (the IME inset never drops to 0 in the log; recording confirms) |
| C11 | FR-6 | Across C3, C4, C6, C7–C10 | all runs above | The keyboard never hides unless the check records it as the outcome (C3, C4) |
| C12 | FR-7 | Swap only: tap the middle of `Item 10`'s two-line title | R-S × K-G, K-D | The row's height and line breaks do not change on swap (same before/after in the recording); the cursor lands at the tapped character; the keyboard opens and stays up |
| C13 | FR-7 | Frame stats while flinging the list for 10 s (`dumpsys gfxinfo`) | R-F, R-S | Reference only (D25); not a pass criterion |

FR-7 decision (OQ-9, Q-4): a variant is eligible when it passes C1–C11 with at least one detector and Disable mode; the swap variant must also pass C12. If only one variant is eligible, it is chosen. If both are, the Q-4 answer decides. If neither is, the failing checks and combinations are reported to the user, who decides. The chosen detector, Disable mode and bringIntoView mode are reported with it for #954, #956 and #961.

### Result comment templates
Written in Task 9.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-13 | Initial draft | requirements.md (Gate 1 approved) |
| 2026-12-13 | Resolved Q-1 to Q-5 with the recommended answers | User (Gate 2) |
