# Plan: [Task] Port drag-to-select range and auto scroll (#959)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/959
- Requirements: docs/spec/issue959/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
Add drag-to-select to the Compose list: a DOWN on a selection button starts it, the range follows the row under the
finger with the revert rule of D19, and the list scrolls by itself in the View's hotspots, on a time base. Rules that
are not composables are pure Kotlin in `...schedulelist.content`, tested on the JVM; the gesture and the frame loop
stay in `ui/content/compose`. The row only changes its selection button's callbacks (#957 and #966 edit the row at
the same time).

## Architecture/Design

### D1. PR stack and CI
Branch `feature/issue959` from `feature/issue958` (#1033, on #1031, #1030, #1027, #1026, #1025). The PR base is
`feature/issue958`, and the body says it is stacked on #1033. CI runs only for PRs to `master` or `epic/**`, so the
base is `epic/issue932` while CI runs, then goes back. Parent updates come in with a merge commit (conflicts: the
resolve-conflict flow). The PR stays a Draft.

### D2. Start from the selection button (FR-1 to FR-3, FR-13, FR-14)
- The same press report as the handle (#958 D2): on a DOWN while enabled, the selection button calls
  `onSelectionPress(pointerId)` (`requireUnconsumed = false`, also for a DOWN another modifier consumed; the list
  decides). TalkBack's click has no pointer, so the button gets a second callback, `onSelectionClick()`. The list records
  `(key, pointerId)` in the drag-to-select controller. The list's drag-to-select detector got the same DOWN at
  `Initial`, reads whether the list was scrolling then, awaits that event's `Final` pass (after the row's `Main`
  pass), takes the record for `down.id` and starts. The record is cleared whenever it is read and matched by pointer.
- `scheduleListCanStartDragSelect(item, selectionSynced, dragging, scrollInProgress, conditions)`: a Content row,
  after the first selection sync, no drag running (a settling drop is allowed: the order is fixed while it settles,
  and the View allows it), not scrolling at the DOWN, and the contract's `selectionButtonEnabled` (selection mode).
- The drag-to-select detector sits before the drag detector in the modifier chain, so its consumption is seen by the
  drag detector in the same pass. The drag's long-press wait now also ends when the down pointer's change is consumed
  (the usual Compose long-press rule); otherwise a finger resting on a row while selection mode ends mid
  drag-to-select would start a reorder in the same gesture.
- The start plan takes the start value at once (`!decided`), so a tap is still one flip (#955). The DOWN is consumed
  at `Final`. No haptic.
- TalkBack: the button's semantics click calls `onSelectionClick`, which flips the plan with `toggleSelected` as
  before. A double tap and hold passes a touch through at the button's centre and starts drag-to-select, as in the
  View.
- Rejected: hit-testing the button's bounds in the list (coordinates to keep fresh, RTL), and running drag-to-select
  in the row's own gesture (the row scrolls away during the auto scroll; the list owns gestures that outlive a row,
  #956 D2).

### D3. Range and revert (FR-4, FR-5, FR-12)
- Pure state `ScheduleListDragSelect`: start key, end key, start value, the current range (plan ids) and, for each
  plan in it, the value it had when it entered the range this time (the record is dropped when it leaves).
  `moveTo(endKey, rows)` recomputes the range between the start and end rows in the current list order, skipping rows
  without a plan, and returns the full wanted state, not only the difference: plans in the range take the start
  value, plans that just left go back to their recorded value. Applying the full state each time puts the range back
  after a pending external sync (`SyncableState` applies it 300 ms after the last set) changed plans inside it. So moving back shrinks the range and crossing the
  start clears the other side (D19), and a plan that was already selected before stays selected when a selecting drag
  passes over it and leaves again.
- A `null` end key (no row under the finger) keeps the last end (FR-5); while the end row is no longer in the list,
  the applied range stays as it is until the finger is over a known row again (a list update that removed one row
  does not clear the range). The start key leaving the list ends drag-to-select (FR-11).
- Changes go to `ScheduleListUserInteractionSync.setSelected(changes)`, a batch form of `setSelected` that applies
  them to the latest decided set and emits one `SelectionUpdate` only when the set changed (FR-12).
- Rejected: the library's "unselect" (sets left plans to `false`, wrong for a deselecting drag and for plans selected
  before), and reverting to `!value` (loses plans that already had the start value).

### D4. Hotspot and auto scroll (FR-6 to FR-9)
- Pure: `scheduleListDragSelectHotspot(listHeight, minHeight)` = `max(0.25 × height, 120 dp)` as an int, as the View.
  `scheduleListDragSelectScrollVelocity(y, listHeight, hotspot)`: the View's formulas, signed px per 15 ms. Top band
  `y in [0, hotspot]` → `−((hotspot − y).toInt() / 2)`; bottom band `y in [h − hotspot, h]` →
  `(y − (h − hotspot)).toInt() / 2`; both inclusive, top first when they overlap (lists under 240 dp); 0 outside
  both, so also outside the list. `h` is the viewport height with its content padding, as the View's
  `measuredHeight`. `scheduleListDragSelectScrollDistance
  (velocity, frameMillis)` = velocity × frame / 15 ms, with a frame counted for at most three 60 Hz frames, as #958.
- The hotspot follows the list's current height: it is read from the layout each frame. The View computes it once at
  the first layout, which only differs when the list is resized while it stays attached (split screen); an intended
  difference.
- Timing without a clock: the same stopwatch as #958 (a linear animation whose value is its played time, at a
  `MotionDurationScale` of 1). Only the clock is extracted into a shared helper that hands each frame's length to a
  callback; each caller keeps its own `listState.scroll(MutatePriority.PreventUserInput)` and the
  catch-and-restart (drag-to-select needs it too, because a new list's `requestScrollToItem` stops a scroll).
- The controller owns the job, which also watches the layout (so the list does not read `isActive` in
  composition) and skips the layout an auto scroll step already used. The rows keep a key index and a plan set built
  once per list, so a step does not scan the list.
- The controller owns the job: started with drag-to-select, it waits until the finger has moved once (the View sets
  its hotspot flags only on `ACTION_MOVE`, so a tap on a button inside a hotspot never scrolls) and the velocity is not
  0 (`snapshotFlow` of the pointer position and the list height), and stops at once on every end.
- The range is updated after every pointer move, right after every auto scroll step, and after every layout while
  active (`snapshotFlow` of `layoutInfo`, for new lists), so it follows the rows that the auto scroll brings under a
  still finger (FR-9).
- User scrolling is blocked because the detector consumes every change from the start until all pointers are up.
- Rejected: `delay(15)` steps (the issue asks for a time base; not frame aligned), frame time stamps (no-clock rule).

### D5. Ends (FR-10, FR-11)
- The first pointer released or cancelled ends it; other pointers are consumed until all are up. Leaving selection
  mode (an effect on `multiSelectionEnabled`), a list without the start plan and the list leaving the composition end
  it too. Every end cancels the auto scroll in the same call. Changes made so far stay.

### D6. Pointer ownership (FR-15, NFR-4)
- Selection button: the row reports the DOWN; drag-to-select owns the gesture from that DOWN, in selection mode,
  when the list is not scrolling and no drag runs or settles.
- Drag-to-select auto scroll (new row): the drag-to-select controller, while the finger is in a hotspot, at
  `PreventUserInput`.
- A step applied after selection mode ended (an auto scroll frame before the list's end call) ends drag-to-select
  and writes nothing; the list ends it in a `SideEffect` of the composition that leaves selection mode. The screen's
  reducer still takes any `SelectionUpdate` outside selection mode; guarding it there is outside this issue.
- Mutual exclusion: a gesture's other pointers are consumed by whichever owner started (each detector waits for all
  pointers up between gestures), and drag-to-select only runs in selection mode, where swipe (#960) and long-press
  drag are off. The controller exposes `ownsGesture` (from the start until all pointers are up, longer than the
  active range) for #960's start rule.
- Rule for later detectors (#960): list-level detectors go in the order drag-to-select, drag, then any other; a
  detector that waits (slop, long press) ends its wait when its pointer's change was consumed at `Initial`.
  No ancestor of the list consumes at `Initial`; otherwise the long-press wait of a normal drag would end too.
- A selection button pressed by a second finger while another finger is already down does nothing: the press is
  taken only as the first DOWN of a gesture, as the drag handle's (#958). The View flips it (split touches); an
  intended difference, so a finger resting on the list never turns a later tap into half of a gesture.

### D7. Maestro (requirements, Conflicts)
- I3's assert reads the selection buttons through `flows/common/wait_row_button_state.yaml`; `id-contract.md` notes
  that B1 and A2 move with #965.

## Implementation Steps
1. Pure start rule (`ScheduleListContentInteraction.kt`) with tests.
2. Pure range state, hotspot, velocity and distance (`content/ScheduleListDragSelect.kt`) with tests.
3. Batch `setSelected` in `ScheduleListUserInteractionSync` with tests.
4. Shared frame scroll helper; the drag controller uses it.
5. Drag-to-select controller and detector, the selection button's press report, the list wiring.
6. Maestro I3 and docs.

## Verification
- `./gradlew :core:component:schedulelist:test` (CI); local JVM run of the pure tests.
- Device check prompt: I3 on both lists, D19 shrink and side switch, deselecting drag, hotspot speeds on 60 Hz and
  120 Hz, still finger, cancel, leaving selection mode, TalkBack click.

testStrategy: unit

## Risks and Mitigations
- Pass order between the row's report and the list's `Final`: the same contract as #958, checked on the device.
- External selection sync during a drag-to-select replaces the decided set after its delay; the next range update
  (any move, scroll step or layout) applies the full range on top of it.
- Recomposition: every range change emits a new set and visible rows read it; checked on the device during a fast
  auto scroll.
- #957 and #966 change the row: only the selection button's callback changes here.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | requirements.md |
| 2026-12-22 | Design review: per-entry record and full wanted state, keep the range while the end row is gone, TalkBack click callback, auto scroll only after the first move, consumed check in the drag's long-press wait, settling drop allowed, clock-only helper, `ownsGesture` | Design review (Opus) |
| 2026-12-22 | PR review: selection mode guard and `SideEffect` end, layout watch in the controller, row index once per list, second-finger press documented | Code and performance review on #1036 |
