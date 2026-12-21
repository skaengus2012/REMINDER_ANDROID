# Requirements Analysis: [Task] Spike: text field gestures and focus inside LazyColumn (#950)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/950
- Parent issue: #932 (task list item; not linked as a GitHub sub-issue)
- Labels: Compose
- Created: 2026-12-13
- Last Updated: 2026-12-13
- Analysis Baseline: 2026-12-04T06:06:26Z (issue `updatedAt`; no comments). Parent #932 read up to its comment of 2026-12-13T10:01:39Z.

## Background and Problem
In the View list, `ItemTouchHelper` intercepts long press at the `RecyclerView` level, so a long press on the title starts a row drag. In Compose, `BasicTextField` consumes long press for text selection first, which can block drag reordering, the highest-risk feature. Focus and scrolling behavior inside `LazyColumn` also differ from the View list (body).

#954 (content item layout), #956 (drag reordering) and #961 (inline title and note editing) depend on this spike: #954 and #961 follow its decision on how text fields are rendered, and #932 says the pointer ownership table is drafted here, finalized in #956 and updated by #959 and #960. #932's work plan notes that a delay here moves the critical path, because #950 blocks #954 and #956.

## Goals
Find out on the physical device whether long-press drag, focus and IME scrolling can work as #932 requires with Compose text fields inside a `LazyColumn`, decide how non-focused rows render their text, and draft the pointer ownership table for #932.

## Scope
### In Scope
- Everything in the issue's Needs: long press on text (unfocused, and focused with only a cursor), focused item kept when scrolled out (D22), `bringIntoView` vs IME resize, keyboard staying up, the `Text` vs `BasicTextField` rendering decision, and the pointer ownership table draft posted on #932.
- Spike code needed to run these checks on the device, and a test procedure with pass criteria (see Constraints).
### Out of Scope
- Production implementation of the content row (#954), drag reordering, mirror and swap rules (#956), swipe clamp (#960), drag-to-select (#959), inline editing rules such as save timing and IME actions (#961).
- The timing and tag field and Korean IME composition (#949, #962).
- The list-implementation debug toggle (#953) and the Maestro baseline (#948, #951).
- Finalizing the pointer ownership table (#956).

## Constraints
These are facts about the working environment, not requirements from the issue.
- The analysis and the spike code are written in a cloud container. There is no Android device or emulator there, and a local Gradle Android build is not possible (Google's Maven repository is blocked). GitHub Actions CI (`.github/workflows/ci.yml`) runs on pull requests to `master` and `epic/**`: `assembleDebug` for debug, and the JVM and release unit test reports for release. A branch push alone does not trigger CI.
- CI does not publish an APK. Installing the spike on the phone needs a build on the user's machine.
- The checks are run by the user (Thalys) on the one physical device (D11), within the 1–2 day time box. The deliverable from the coding side is the spike code plus a test procedure with pass criteria written before testing; the user runs it on the phone, and results are posted on #950 / #932.
- #949 states "Spike code is not merged." #950 and #932 say nothing about merging #950's spike code; OQ-1 resolved it as a draft PR that is never merged.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | Check whether a long press on the text of a row whose field is not focused starts a row drag. | Body |
| FR-2 | Check whether a long press on the text of a focused field with only a cursor (no range selection) starts a row drag, and whether the row's fields become disabled when it starts. | Body; Parent (interaction contract) |
| FR-3 | Check that with a range selection in title or note, a long press does not start a row drag (the text field keeps the gesture). | Parent (interaction contract) |
| FR-4 | Check that a focused item scrolled out of the viewport keeps editing (D22). | Body; Parent (D22) |
| FR-5 | Check that focusing a field scrolls the row with the minimal scroll to be fully visible, and that `bringIntoView` and the IME resize do not scroll twice. | Body; Parent (spec corrections) |
| FR-6 | Check that the keyboard stays up across the cases in FR-1 to FR-5. | Body |
| FR-7 | Decide whether non-focused rows render as `Text` and swap to `BasicTextField` on tap, or always use `BasicTextField`, and record the decision with its reasons for #954 and #961. | Body; #954, #961 |
| FR-8 | Draft the pointer ownership table for scroll, swipe, long press, drag handle, selection button and text field, and post it on #932. | Body; Parent |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | Time box: 1–2 days. | Body |
| NFR-2 | Checks run on the one physical device; no emulator. | Body; Parent (D11) |
| NFR-3 | No Compose UI tests; gestures are checked by hand or with Maestro and `adb shell input motionevent` scripts. | Parent (D13) |
| NFR-4 | If the spike code is opened as a pull request, the CI debug build and release unit tests pass. | Repo CI |

## Acceptance Criteria
- [ ] A test procedure lists every check in FR-1 to FR-6 with its steps and pass criteria, written before the device run.
- [ ] Spike code exists that lets the user run every check in the procedure on the phone (entry point per OQ-2, variants per OQ-3).
- [ ] The user has run the procedure on the device, with the device model, OS version and keyboard recorded (see OQ-8). (Needs the phone.)
- [ ] Each of FR-1 to FR-6 has a pass/fail result posted (where: OQ-7).
- [ ] The rendering decision (FR-7) is posted with its reasons.
- [ ] The pointer ownership table draft is posted as a comment on #932 (FR-8).
- [ ] Any new intended difference found by the spike is reported for #932's list ("More items may be added from the results of #949 and #950").

## Impact
Confirmed in the code on `epic/issue932` @ `67196cd` (the current View behavior the spike is compared with):
- Long-press drag: `core/component/schedulelist/src/main/kotlin/com/nlab/reminder/core/component/schedulelist/ui/content/ScheduleListItemTouchCallback.kt`. `isLongPressDragEnabled()` (line 98) is a flag; `getDragDirs` (lines 138–153) allows a drag only while not swiping and `userDraggable()` is true; `onSelectedChanged` (line 426) hides the row and shows the mirror in the overlay. `ItemTouchHelper` is attached in `ScheduleListFragment.kt:168, 198`.
- Drag and swipe gate on text state: `ContentViewHolder.kt:514-520` `isInteractable()` is true only when title and note have no range selection and the detail field is not focused. Both `userDraggable()` (line 395) and `userSwipeable()` (line 476) use it.
- Fields disabled while in selection mode, dragging or swiping: `ContentViewHolder.kt` lines 247-257.
- Long press and swipe turned off in selection mode: `ScheduleListFragment.kt:447-458`.
- Drag handle starts a drag on `ACTION_DOWN`: `ContentViewHolder.kt:260-263` (`buttonDragHandle.touches().filterActionDone()`), then `ScheduleListFragment.kt:520` `itemTouchHelper.startDrag`. Selection button starts drag-to-select on `ACTION_DOWN`: `ContentViewHolder.kt:266-269`, `ScheduleListFragment.kt:524`, `ScheduleListSelectionHelper.kt`, `core/androidx/recyclerview/src/main/kotlin/com/nlab/reminder/core/androix/recyclerview/selection/MultiSelectTouchListener.kt` (an `OnItemTouchListener` with its own auto scroll).
- Focus scroll: `ScheduleListFragment.kt:460-471` waits one frame (`awaitPost`) after a focus gain and calls `scrollToPosition` if the position did not change.
- Keyboard hide: `ScheduleListFragment.kt:473-500` hides the keyboard when a row loses focus; when the focused row is off screen (recycled), it hides at once, otherwise after 100 ms so moving focus between fields does not drop and raise it. So in the View list, scrolling the editing row out ends editing; D22 makes Compose keep editing (intended difference).
- IME insets: `MainActivity` calls `enableEdgeToEdge()` and the manifest sets `android:windowSoftInputMode="adjustResize"` (`app/src/main/AndroidManifest.xml:36`); `ScheduleListContent.kt:90` applies `.imePadding()` to the list container.
- Fields: `core/component/schedulelist/src/main/res/layout/layout_schedule_adapter_item_content.xml` has `edittext_title` (`actionNext`, next focus `edittext_note`), `edittext_note`, and `edittext_detail` (`ScheduleDetailsEditText`); `ContentViewHolder.kt:111-112` sets raw input type on title and detail. Cursor is shown only in the focused field (`bindCursorVisible`, line 172).
- Drag mirror overlay: `app/src/main/java/com/nlab/reminder/apps/ui/MainActivity.kt:71-88` (`FrameLayout`).
- Existing Compose text field: `core/designsystem/src/main/kotlin/com/nlab/reminder/core/designsystem/compose/component/PlaneatTextField.kt` wraps the value-based `BasicTextField`. No `TextFieldState` or `bringIntoView` usage exists in the repo. Compose BOM is `2026.12.00` (`gradle/libs.versions.toml:16`).
- Debug-only code today: `app/src/debug` holds only DI and startup initializers; there is no debug activity or list-implementation toggle yet (#953).
- No spike branch for #949 or #950 exists on the remote.

## Open Questions
Resolved at Gate 1 (2026-12-13, user approved the recommended answers):
- **OQ-1** (b) The spike code goes in a draft PR from `feature/issue950` to `epic/issue932` so CI compiles it. The PR is never merged and is closed after the results are posted.
- **OQ-2** (a) The spike screen is a debug-only Activity in `app/src/debug`, started with `adb shell am start`, showing an in-memory dummy list (no database).
- **OQ-3** (a) Both variants are built (always `BasicTextField`, and `Text` swapped to `BasicTextField` on tap), with an on-screen switch so one build tests both.
- **OQ-4** (a) Long press is tested against a minimal custom long-press drag on the row: the row follows the finger; no swap, mirror or auto scroll.
- **OQ-5** (a) Spike rows have title and note fields only; the detail-field rows of the pointer table come from the contract and are checked in #962.
- **OQ-6** (a) Every pointer table row is drafted and marked either verified on the device by this spike, or taken from the View code and the contract and to be verified in #956, #959 or #960.
- **OQ-7** (a) Results go in one comment on #950 (per-check pass/fail, device, OS, keyboard, FR-7 decision); the pointer table goes in a separate comment on #932.
- **OQ-8** (b) Checks run with Gboard and the device's default keyboard, with the OS version recorded.
- **OQ-9** (b) FR-7 is decided by the gesture and focus results plus, for the swap variant, no row height or wrap shift on swap and the cursor landing where tapped with the keyboard staying up. Debug frame stats are reference only (D25).
- **OQ-10** (c) Scroll position is logged on each frame during focus (logcat and/or an on-screen readout), together with a screen recording, and compared with the View list on the same device and data.

## Conflicts and Notes
- No conflicts within #950, since it has no comments.
- FR-2 and FR-6 may pull against each other: the contract disables the row's fields when a drag starts, and the issue asks that the keyboard stay up across the long-press case. If disabling a focused Compose field drops focus and hides the keyboard, the spike reports it and the user decides.
- The View list ends editing when the focused row scrolls out (`ScheduleListFragment.kt:473-500`). D22 keeps editing in Compose; this is an intended difference already listed in #932.
- #950 is a checklist item of #932 and not linked as a GitHub sub-issue (`parent_issue_url` is null).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-13 | Initial draft | Body, parent issue #932, #949, #954, #956, #961 |
| 2026-12-13 | Resolved OQ-1 to OQ-10 with the recommended answers | User (Gate 1) |
