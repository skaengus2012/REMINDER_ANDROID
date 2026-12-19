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
  `top`/`bottom` are the focused row's edges in list viewport coordinates, `vpBottom` the visible list bottom, `dy` the focused row's movement this frame (previous top minus top, positive when the content moves up; 0 when the row is not laid out in this frame or the previous one). A segment is a run of frames with scroll movement; a new segment starts after 3 frames without movement or on a direction change (counted as a reversal). The counter is one plain Kotlin class shared by both loggers.
- Compose: on each focus gain and each IME inset change while focused, log every frame for 2 s (`withFrameNanos`), reading `LazyListState.layoutInfo` for the focused item and `WindowInsets.ime` for the inset; `dy` is the change of the focused item's offset, with the previous top seeded when the run starts so frame 0 counts movement before the first frame.
- View (debug hook, no release code): `Spike950ViewScrollLogInitializer`, an `androidx.startup` initializer registered only in the debug manifest, registers `ActivityLifecycleCallbacks`; on each resumed activity it adds a global focus change listener to the decor view (once per activity). When focus enters a view inside a `RecyclerView`, it finds that `RecyclerView` and the row (its direct child), and logs every frame for 2 s with `Choreographer` frame callbacks: row edges relative to the `RecyclerView`, `dy` as the row's movement since the previous frame (not from a scroll listener, because `scrollToPosition` and the relayout on a keyboard resize report `onScrolled(0, 0)`), `height - paddingBottom` as `vpBottom`, and the IME inset from `ViewCompat.getRootWindowInsets`. A finished run removes its listener and is dropped, so the hook keeps no `RecyclerView` or row after a run. It touches no class of `core:component:schedulelist` and does nothing until a `RecyclerView` child gets focus. Because it only exists in this unmerged branch, it never reaches the epic.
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

FR coverage: FR-1 → C1, C2; FR-2 → C3, C4; FR-3 → C5; FR-4 → C6; FR-5 → C7–C10; FR-6 → C3, C4, C6, C10, C11.

#### 1. One-time setup (computer and phone)
1. Build and install the debug APK from `feature/issue950` on your machine (CI publishes no APK):
   ```
   ./gradlew :app:installDebug
   ```
2. Record the environment once (paste the outputs into the results comment):
   ```
   adb shell getprop ro.product.model
   adb shell getprop ro.build.version.release
   adb shell getprop ro.build.version.sdk
   adb shell settings get secure long_press_timeout   # "null" means the default, 400 ms
   adb shell ime list -s                               # keyboard IDs, one per line
   adb shell settings get secure default_input_method  # the keyboard in use now
   ```
   For each of the two keyboards, take the package (the part of the ID before `/`) and record its version:
   ```
   adb shell dumpsys package <package> | grep versionName
   ```
   Gboard's package is `com.google.android.inputmethod.latin`; the device default keyboard is the other ID in the list (for example `com.samsung.android.honeyboard` on Samsung phones).
3. Optional, helps the recordings: show touches with `adb shell settings put system show_touches 1` (turn it off afterwards with `0`).
4. Enter the dummy items in the All screen for the View runs (Q-3), exactly as listed in step 2 below, in order from `Item 01` to `Item 20`. If the All screen already has items, either clear the debug app's data first (`adb shell pm clear com.nlab.reminder.debug`, which deletes everything in the debug app) or add the 20 items after the existing ones and, in each View run, use rows from these 20 items.

#### 2. Dummy items (the spike list holds exactly these)
Every item has a title only, except the four below. `⏎` is a line break (Enter in the note).

| Item | Title | Note |
|------|-------|------|
| Item 01 to Item 20 | `Item 01`, `Item 02`, … `Item 20` (two digits) | (empty) |
| Item 04 | `Item 04` | `A one-line note` |
| Item 07 | `Item 07` | `Line one⏎Line two⏎Line three` |
| Item 10 | `Item 10 has a long title that wraps onto a second line` | (empty) |
| Item 14 | `Item 14` | `First line⏎Second line` |

In the spike list an empty note shows the hint `Add note` in both rendering variants, so the row height does not depend on the variant.

#### 3. Before every run
1. Start the spike screen:
   ```
   adb shell am start -n com.nlab.reminder.debug/com.nlab.reminder.apps.spike.issue950.Spike950Activity
   ```
   For a View run, start the app normally instead and open the All screen:
   ```
   adb shell am start -n com.nlab.reminder.debug/com.nlab.reminder.apps.ui.MainActivity
   ```
2. In a second terminal, clear the log and start saving it; name the file after the check and combination (for example `c07-rf-main-enabledfalse-kg-bivoff.log`):
   ```
   adb logcat -c
   adb logcat -s Spike950 | tee <file>.log
   ```
3. For C3, C4, C6, C7–C10 and C12, start a screen recording before the check and stop it with Ctrl+C right after (the limit is 3 minutes), then pull it:
   ```
   adb shell screenrecord --bit-rate 8000000 /sdcard/<file>.mp4
   adb pull /sdcard/<file>.mp4
   ```
   Step through it frame by frame (for example VLC's `e` key) where the log is unclear.
4. Set the header chips of the spike screen (tap a chip to switch it):
   - `Render: Field` = R-F, `Render: Swap` = R-S.
   - `Detect: Main` or `Detect: Initial`.
   - `Disable: enabledFalse` (the fields get `enabled=false` while dragging) or `Disable: readOnly`.
   - `Row BIV: Off` (only the text field's own bringIntoView) or `Row BIV: On` (the row also asks for its whole bounds).
5. Switch the keyboard when the check asks for the other one: `adb shell ime set <keyboard ID>` (IDs from `adb shell ime list -s`), or the keyboard switch key on the keyboard itself. Check the readout and the keyboard on screen before you start.
6. Reset the screen: tap `Clear focus` (the keyboard goes down), `Reset data` if you typed anything, and fling the list to the top so the readout shows `first=0/0`.

#### 4. Reading the screen and the log
- The readout under the header: `focus=<item>/<field> sel=<cursor|range> drag=<item|none> first=<index>/<offset> ime=<px>`, then `cfg=<Render,Detect,Disable,BIV>` (for example `cfg=Field,Main,enabledFalse,bivOff`), then `last:` with the summary of the last focus scroll.
- Each focus gain of a title or note starts a logging run of at least 2 s. In the spike list (Compose), a keyboard inset change while a field is focused also starts a new run when no run is going, and extends a running one. The View hook starts runs only on focus gain; an inset change only extends a running run. The log has one `scroll` line per frame and ends with one `summary` line:
  ```
  scroll impl=compose run=3 cfg=Field,Main,enabledFalse,bivOff f=12 t=200 row=14 top=812 bottom=1004 vpBottom=1240 ime=0 dy=0
  summary impl=compose run=3 segments=1 reversals=0 totalDy=436 gapBottom=0/0.0 gapTop=740/281.9
  ```
  - `dy` is the focused row's movement this frame (previous top minus top, positive when the content moves up), computed the same way in both lists, so the View list's `dy` also counts the scroll from `scrollToPosition` and from the relayout on a keyboard resize. It is 0 when the row is not laid out in this frame or the previous one (in the View list, also for the frame after the row was detached or reattached, and when its adapter position is unknown; a shift in adapter position is still counted, as in Compose, one frame later).
  - `row` is the item number in the spike list and the adapter position in the View list (`-1` when nothing is focused; in the View list `-1` only when the row is not attached, and a run keeps the row it started with after focus leaves); `top`/`bottom` are `na` when the row is not laid out.
  - `segments`: runs of frames with scroll movement; a new one starts after 3 still frames or on a direction change. `reversals`: direction changes. `totalDy`: the sum of the absolute scroll of every frame, so a scroll that goes and comes back is not 0.
  - `gapBottom`/`gapTop`: distance from the row's bottom to the visible list bottom and from the row's top to the list top at the last frame, in px and dp.
- View runs (`impl=view`) have `cfg=view` and only one combination; run them with Gboard.

#### 5. Checks
Record every run in the results grid (step 6). Unless a step says otherwise, start from the state in step 3.6.

**C1 — long press on an unfocused title (FR-1).** Run with R-F and R-S, each with `Detect: Main` and `Detect: Initial`; keyboard down.
1. Press and hold on the text `Item 05` (the title of Item 05) for about 1 s without moving.
2. Without lifting, move the finger down about two rows, then release.
3. Pass: the row lifts (shadow, `drag=05` in the readout) and follows the finger, then returns to its place on release; no selection handles or text toolbar appear; the keyboard does not appear. Also record what the readout shows for `focus`.

**C2 — long press on an unfocused note (FR-1).** Same runs as C1. Repeat C1 on the note text `Line two` of Item 07. Pass: same as C1.

**C3 — long press on the focused title with only a cursor (FR-2, FR-6).** Run with R-F and R-S × Gboard and the default keyboard × `Detect: Main` and `Initial` × `Disable: enabledFalse` and `readOnly` (16 runs).
1. Tap at the end of the title `Item 03`; the keyboard opens and the readout shows `focus=03/title sel=cursor`. Type `x`.
2. Press and hold on the text `Item 03x` for about 1 s, then move down about two rows and keep holding.
3. While holding, tap a letter on the keyboard with another finger, then release the drag.
4. Pass: the drag starts (`drag=03`, the row follows the finger); the letter from step 3 does not appear in the title; `Item 03x` stays visible. Record whether the keyboard stays up and whether `focus=03/title` stays, per Disable mode.

**C4 — long press on another row while one row is focused (FR-2, FR-6).** Same 16 runs as C3.
1. Tap at the end of the title `Item 02`; the keyboard opens (`focus=02/title sel=cursor`).
2. Press and hold on the text `Item 03` for about 1 s, move down about two rows, release.
3. Pass: the drag starts for Item 03 (`drag=03`). Record what happens to `focus` (stays on 02, moves, or `none`) and to the keyboard.

**C5 — range selection blocks the drag (FR-3).** Run with R-F and R-S, each with `Detect: Main` and `Initial`.
1. Tap the title of Item 10, then double-tap the word `long` so it is selected; the readout shows `focus=10/title sel=range`.
2. Press and hold on the selected title text for about 1 s, move down about two rows, release.
3. Select `long` again if the selection was lost. Press and hold on the same row outside the text (the empty area left of the title), move down, release.
4. Pass: no drag starts in either place (`drag=none`, the row does not move); in step 2 the text field keeps its own behavior (the selection, its handles or toolbar, or a selection change). Record what the field did.

**C6 — a focused row scrolled out keeps editing (FR-4, FR-6).** Run with R-F and R-S × Gboard and the default keyboard.
1. Tap at the end of the title `Item 09`, type `a`.
2. Fling the list up until Item 09 is off the top of the screen; type `b`.
3. Fling the list back to the top until Item 09 is visible, then fling down until it is off the bottom; type `c`.
4. Scroll back to Item 09.
5. Pass: the keyboard stays up throughout; the readout keeps `focus=09/title`; the title reads `Item 09abc`. Record whether typing in steps 2 and 3 scrolled Item 09 back into view.

**C7 — focus on a row the keyboard will cover (FR-5).** Run with R-F and R-S × Gboard and the default keyboard × `Row BIV: Off` and `On` (8 runs), then the View list with Gboard.
1. With the keyboard down and `first=0/0`, pick the lowest row that is fully visible.
2. Tap its title text once. Wait 3 s, then read the `last:` summary (or the log's `summary` line).
3. Pass: `segments=1`, `reversals=0`, `gapBottom` within 1 dp of 0 (for example `gapBottom=2/0.8`), and the whole row is visible above the keyboard.
4. View run: in the All screen, with the list at the top (or, with older items, scrolled so the 20 dummy items fill it) and the keyboard down, tap the title of the lowest fully visible row, read the `summary impl=view` line, and check that it shows the same relation (one segment, no reversal, row fully visible, gap near 0). Record both summary lines.
5. Note on `Row BIV: On`: the row asks for its whole bounds once, at focus gain, before the keyboard resizes the list. If On fails C7 (for example the row ends under the keyboard, or a second segment follows the resize), record it as a fail with the summary line, and note in the results that a follow-up variant (ask for the row again once the keyboard inset settles) is left for #954/#961 to decide. It is not built in this spike.

**C8 — focus on a row partly above the list top (FR-5).** Run with R-F and R-S × Gboard × `Row BIV: Off` and `On`, then the View list.
1. With the keyboard down, scroll slowly so a row is cut by the list top (under the header) with about its top third hidden and part of its title still visible.
2. Tap the visible part of its title text. Wait 3 s, read the summary.
3. Pass: `segments=1`, the row is fully visible, `gapTop` within 1 dp of 0; the View run (same procedure in the All screen) shows the same relation.
4. View run: record the screen as well. The All screen's sticky header overlays the top of the `RecyclerView`, while the View `gapTop` is measured from the `RecyclerView` top plus `paddingTop`, so `gapTop` near 0 can still mean the row is under the header. In the recording, check that the row ends up fully below any sticky header, and record whether a sticky header was showing.

**C9 — focus on a row that stays visible (FR-5).** Run with R-F and R-S × Gboard × `Row BIV: Off` and `On`, then the View list.
1. With the keyboard down and `first=0/0`, tap the title text of Item 02 (in the View list, the second row).
2. Wait 3 s, read the summary.
3. Pass: `totalDy=0` in Compose and in View.

**C10 — move focus without the keyboard dropping (FR-5, FR-6).** Run with R-F and R-S × Gboard and the default keyboard.
1. Tap at the end of the title `Item 01` (keyboard opens). Wait 3 s.
2. Press the keyboard's action key (Next arrow or Enter); the readout shows `focus=01/note`. Wait 3 s.
3. Tap the title text of Item 02 (visible above the keyboard). Wait 3 s.
4. Pass: the runs started by steps 2 and 3 have `totalDy=0`; no `scroll` line of those runs has `ime=0`, and the recording shows the keyboard does not go down and come back.

**C11 — the keyboard stays up (FR-6).** No separate steps: review C3, C4, C6 and C7–C10. Pass: the keyboard never went down except where C3 or C4 records it as the outcome.

**C12 — swap keeps the layout and the cursor (FR-7).** Swap only: run with R-S × Gboard and the default keyboard.
1. Keyboard down, Item 10 in the top half of the list. Start the recording.
2. Tap the middle of the word `second` on the second line of Item 10's title.
3. Pass: in the recording, the row's height and the title's line breaks are the same before and after the swap; the cursor is inside `second` where you tapped; the keyboard opens and stays up.

**C13 — frame stats while flinging (reference only, D25).** Run with R-F and R-S, keyboard down.
1. Reset the stats: `adb shell dumpsys gfxinfo com.nlab.reminder.debug reset`
2. Fling the list up and down for 10 s.
3. Save the stats: `adb shell dumpsys gfxinfo com.nlab.reminder.debug > c13-<rf|rs>.txt`
4. Record `Janky frames` and the 50th, 90th and 99th percentiles. Not a pass criterion.

#### 6. Results grid
Fill one row per run; it feeds the #950 results comment.

| Check | Render | Detect | Disable | BIV | Keyboard | Result (P/F) | Summary line or observation | Files |
|-------|--------|--------|---------|-----|----------|--------------|-----------------------------|-------|
| C1 | R-F | Main | – | – | – | | | |

### Result comment templates
Fill the `<...>` parts from the results grid; post only after the user approves the text (Task 12).

#### #950 results comment
````markdown
## Spike results

Spike code: draft PR #<number> from `feature/issue950` @ `<sha>` (closed without merging). Procedure and pass criteria: `docs/spec/issue950/plan.md`, written before the device run.

### Environment
| Item | Value |
|------|-------|
| Device | <model> |
| Android | <version> (API <sdk>) |
| `long_press_timeout` | <ms> |
| Gboard (K-G) | `<package>` <versionName> |
| Default keyboard (K-D) | `<package>` <versionName> |

### Results per check
P = pass, F = fail, – = not part of the check. A cell passes when at least one of its detector and Disable combinations passes; the combinations are in the table below.

| ID | FR | R-F / K-G | R-F / K-D | R-S / K-G | R-S / K-D | View | Notes |
|----|----|-----------|-----------|-----------|-----------|------|-------|
| C1 | FR-1 | <P/F> | – | <P/F> | – | – | <focus shown in the readout> |
| C2 | FR-1 | <P/F> | – | <P/F> | – | – | |
| C3 | FR-2, FR-6 | <P/F> | <P/F> | <P/F> | <P/F> | – | <keyboard and focus per Disable mode> |
| C4 | FR-2, FR-6 | <P/F> | <P/F> | <P/F> | <P/F> | – | <focus and keyboard> |
| C5 | FR-3 | <P/F> | – | <P/F> | – | – | <what the field did> |
| C6 | FR-4, FR-6 | <P/F> | <P/F> | <P/F> | <P/F> | – | <does typing scroll the row back> |
| C7 | FR-5 | <P/F> | <P/F> | <P/F> | <P/F> | <P/F> | <BIV Off vs On; if On failed: what happened, and a follow-up variant (ask for the row again once the keyboard inset settles) for #954/#961 to decide> |
| C8 | FR-5 | <P/F> | – | <P/F> | – | <P/F> | <BIV Off vs On; View: row below the sticky header in the recording (yes/no), header showing (yes/no)> |
| C9 | FR-5 | <P/F> | – | <P/F> | – | <P/F> | |
| C10 | FR-5, FR-6 | <P/F> | <P/F> | <P/F> | <P/F> | – | |
| C11 | FR-6 | <P/F> | <P/F> | <P/F> | <P/F> | – | <where the keyboard went down> |
| C12 | FR-7 | – | – | <P/F> | <P/F> | – | <height, line breaks, cursor> |
| C13 | FR-7 | <janky %, p50/p90/p99> | – | <janky %, p50/p90/p99> | – | – | Reference only (D25) |

### Long press: detector and Disable combinations (C1–C5)
| ID | Detector | Disable | R-F / K-G | R-F / K-D | R-S / K-G | R-S / K-D |
|----|----------|---------|-----------|-----------|-----------|-----------|
| C1 | Main | – | <P/F> | – | <P/F> | – |
| C1 | Initial | – | <P/F> | – | <P/F> | – |
| C2 | Main | – | <P/F> | – | <P/F> | – |
| C2 | Initial | – | <P/F> | – | <P/F> | – |
| C3 | Main | enabled=false | <P/F> | <P/F> | <P/F> | <P/F> |
| C3 | Main | readOnly | <P/F> | <P/F> | <P/F> | <P/F> |
| C3 | Initial | enabled=false | <P/F> | <P/F> | <P/F> | <P/F> |
| C3 | Initial | readOnly | <P/F> | <P/F> | <P/F> | <P/F> |
| C4 | Main | enabled=false | <P/F> | <P/F> | <P/F> | <P/F> |
| C4 | Main | readOnly | <P/F> | <P/F> | <P/F> | <P/F> |
| C4 | Initial | enabled=false | <P/F> | <P/F> | <P/F> | <P/F> |
| C4 | Initial | readOnly | <P/F> | <P/F> | <P/F> | <P/F> |
| C5 | Main | – | <P/F> | – | <P/F> | – |
| C5 | Initial | – | <P/F> | – | <P/F> | – |

### Focus scroll compared with the View list (C7–C9, Gboard)
| Check | List | Render | Row bringIntoView | segments | reversals | totalDy | gapBottom | gapTop |
|-------|------|--------|-------------------|----------|-----------|---------|-----------|--------|
| C7 | Compose | <R-F/R-S> | <Off/On> | <n> | <n> | <px> | <px/dp> | <px/dp> |
| C7 | View | – | – | <n> | <n> | <px> | <px/dp> | <px/dp> |
| C8 | … | | | | | | | |
| C9 | … | | | | | | | |

### FR-7 decision: how non-focused rows render text
- **Decision**: <always `BasicTextField` | `Text` swapped to `BasicTextField` on tap>
- **Eligible variants**: <R-F: passes C1–C11 with …> / <R-S: passes C1–C12 with …>
- **Reasons**: <the checks that decided it; if both were eligible, Q-4: always `BasicTextField` (simpler), with the swap variant as the measured fallback if #968's release performance check fails>
- **For #954, #956, #961**: detector <Main/Initial>, Disable mode <enabled=false/readOnly>, row bringIntoView <Off/On>

### New intended differences for #932
- <difference, the check that found it, and why it is intended> (or "None")

### Artifacts
Logs (`adb logcat -s Spike950`), screen recordings and `gfxinfo` dumps: <where they are>
````

#### #932 pointer ownership table draft
````markdown
## Pointer ownership table (draft from #950)

Drafted in #950; finalized in #956 and updated by #959 and #960. "Verified by #950" rows were checked on <device>, Android <version>; the other rows come from the View code on `epic/issue932` and the interaction contract and are verified in the issue named.

| Gesture | Owner | When it owns the gesture | Blocked by | Source | Verification |
|---------|-------|--------------------------|------------|--------|--------------|
| Scroll | The list (`LazyColumn`) | A vertical drag past touch slop that no row has claimed; also the focus scroll that brings a focused row fully into view | A started row drag (it consumes the pointer); drag-to-select's own auto scroll (#959) | View: `RecyclerView` scrolling, focus scroll `ScheduleListFragment.kt:460-471`; contract (minimal scroll to fully visible) | Verified by #950: C6–C10 (<result>) |
| Swipe | The row | A horizontal drag on a row | A range selection in title or note (`ContentViewHolder.kt:514-520`, `userSwipeable()` line 476); selection mode (`ScheduleListFragment.kt:447-458`); a drag in progress | View: `ScheduleListItemTouchCallback`, `ContentViewHolder`; contract | From View code / contract, verify in #960 |
| Long press | The row (drag) | A long press anywhere on the row, title and note text included, while neither field has a range selection; the row's fields are disabled once it starts | A range selection (`isInteractable()`, `ContentViewHolder.kt:514-520`); selection mode (`ScheduleListFragment.kt:447-458`); a swipe in progress (`getDragDirs`, `ScheduleListItemTouchCallback.kt:138-153`) | View: `isLongPressDragEnabled()` (`ScheduleListItemTouchCallback.kt:98`), fields disabled while dragging (`ContentViewHolder.kt:247-257`); contract | Verified by #950: C1–C5 with the <Main/Initial> detector and <enabled=false/readOnly> (<result>) |
| Drag handle | The row (drag) | `ACTION_DOWN` on the handle starts the drag at once, without a long press | A range selection (`userDraggable()`, `ContentViewHolder.kt:395`) | View: `ContentViewHolder.kt:260-263`, `ScheduleListFragment.kt:520` (`itemTouchHelper.startDrag`) | From View code / contract, verify in #956 |
| Selection button | Drag-to-select | `ACTION_DOWN` on the selection button in selection mode starts drag-to-select, which runs its own auto scroll | Not in selection mode | View: `ContentViewHolder.kt:266-269`, `ScheduleListFragment.kt:524`, `ScheduleListSelectionHelper.kt`, `MultiSelectTouchListener.kt` | From View code / contract, verify in #959 |
| Text field (title, note) | The focused `BasicTextField` | A tap (focus and cursor); a double tap, or a long press while a range selection exists (selection, handles, toolbar); typing | A started row drag (fields disabled); selection mode, dragging or swiping (`ContentViewHolder.kt:247-257`). The detail field follows the contract and is checked in #962 | Contract; #950 | Verified by #950: C3–C5, C12 (<result>) |
````

---

## Device results (2026-12-18)
Run on a Pixel 6, Android 17 (API 37), Gboard 18.8.4 on the English layout, against `feature/issue950` @ `86abd037`. Full results: [#950 results comment](https://github.com/skaengus2012/REMINDER_ANDROID/issues/950#issuecomment-7847738852).

- **Field** (always `BasicTextField`) fails C7 only. **Swap** fails C7, C10 and C11: focus moves to none after Next and the keyboard closes.
- C1–C5 pass for both variants only with the `Initial` detector. With `Main`, a text field under the finger takes the long press.
- C7 fails in both `Row BIV` modes: only the title line is brought above the keyboard, so the note line stays behind it (`gapBottom` -88 px, View 0). The row is scrolled once, before the keyboard inset settles.
- C8 passes only with `Row BIV: On`. The View list misses C8 by one extra scroll segment and 0.5 dp.

### FR-7 decision
Neither variant was eligible, so the user decided (2026-12-19): **Field**, always `BasicTextField`, read-only while not focused.

For #954, #956 and #961:
- **Detector:** `Initial`.
- **Disable mode while dragging:** `enabled=false`, as the View disables the row's fields. With `readOnly`, focus moved to the dragged row in C4.
- **Row bringIntoView:** On.
- **C7 follow-up for #961:** once the keyboard inset has settled, bring the whole focused row into view again, so the note line is not behind the keyboard (`gapBottom` ≥ 0). Not tested in this spike.

Because Swap is not eligible, it is no longer a ready fallback for #968's release performance check. It would first need the C10 fix (the row ends editing when it briefly reports no focus between title and note).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-13 | Initial draft | requirements.md (Gate 1 approved) |
| 2026-12-13 | Resolved Q-1 to Q-5 with the recommended answers | User (Gate 2) |
| 2026-12-13 | Completed the device test procedure: FR coverage, setup and environment commands, exact dummy items, per-run setup (adb am start, logcat, screenrecord, keyboard switch), how to read the readout and log, steps for C1–C13, results grid | Task 8 |
| 2026-12-13 | Wrote the result comment templates: the #950 results comment and the #932 pointer ownership table draft | Task 9 |
| 2026-12-13 | Review round 1 fixes: View `dy` is the focused row's movement per frame, as in Compose; run triggers per list in Reading the log; C7 note and template line on `Row BIV: On` failing (follow-up variant for #954/#961); C8 View step checks the row ends below the sticky header | Review round 1 |
| 2026-12-13 | Review round 2: View hook installs on activity resume; View `dy` reset rules and `row` value described as the code does them | Review round 2 |
| 2026-12-19 | Added the device results and the FR-7 decision (Field, chosen by the user because neither variant was eligible) with the settings for #954, #956 and #961 | #950 device run, user |
