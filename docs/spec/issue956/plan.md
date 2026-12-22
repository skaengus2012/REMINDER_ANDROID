# Plan: [Task] Port drag reordering with overlay mirror (#956)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/956
- Requirements: docs/spec/issue956/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
Add long-press drag reordering to the Compose list with a mirror drawn in an app-level overlay. Rules that are not
composables (swap target, reorder state machine, drag start decision) are pure Kotlin in `...schedulelist.content`,
tested on the JVM; the gesture, overlay and animations are in `ui/content/compose`.

## Architecture/Design

### D1. PR stack and CI
Branch `feature/issue956` from `feature/issue954` (#1027, on #1026, on #1025). The PR base is `feature/issue954` and
the body says it is stacked on #1027. `ci.yml` runs only for PRs to `master` or `epic/**`, so the base is
`epic/issue932` while CI runs, then goes back. Parent updates come in with a merge commit (conflicts: the
resolve-conflict flow, conflict commit then fix commit). The PR stays a Draft.

### D2. Where the gesture lives
One detector on the `LazyColumn` modifier, not on each row. It reads the `Initial` pass (#950 decision: with `Main`, a
text field under the finger takes the long press), so it sees every pointer before the rows and the list's own
scroll. It hit-tests `listState.layoutInfo` by key at the moment the long press fires. Because it does not belong to
a row, the gesture goes on when the dragged row leaves the composition (FR-5).
- Long press: `awaitFirstDown(requireUnconsumed = false, Initial)`, then wait `viewConfiguration.longPressTimeoutMillis`
  with `withTimeoutOrNull` while the pointer stays within touch slop (the #950 spike detector). Nothing is consumed
  before the claim.
- After the claim only the first pointer (`down.id`) moves the drag, and every pointer's changes are consumed in the
  `Initial` pass until all pointers are up, also after the first pointer lifts and after a forced end (FR-14), so
  neither the fields nor the list scroll see the rest of the gesture.
- A platform `ACTION_CANCEL` arrives as a release (`pressed = false`) and drops normally, as `ItemTouchHelper` treats
  it. Coroutine cancellation drops the row in `finally` (the detector can restart while the list stays, on a density
  or view configuration change); when the list leaves the composition, D7 `dispose` follows.
- `pointerInput(Unit)`; callbacks and state are read through `rememberUpdatedState`, so nothing restarts the
  gesture mid-drag. Placed as `modifier.then(detector)` before the scrollbar drawing.
- Hit test: `pointer y + layoutInfo.viewportStartOffset` against `LazyListItemInfo.offset`.
- Each event first asks whether the drag is still running; after a forced end it stops moving the drag and only
  consumes.
- No start hook for the drag handle here: #958 adds one (a touch on the handle starts at once, without the long
  press) to this detector when the handle exists. Adding it now would be an unused parameter.

### D3. Overlay host (FR-1)
- `ScheduleListDragOverlayHost(content)` (public, `ui/content/compose`) is the one new public API. `MainActivity`
  wraps `PlaneatApp` with it, inside `PlaneatTheme` and the providers. It provides the internal
  `LocalScheduleListDragOverlay` and draws one mirror slot above `content`.
- The mirror shows only while both the host's and the list's `LocalLifecycleOwner` are at least STARTED. The View
  toggles its overlay on the list fragment's START / STOP; the list's own gate is the parity one, the host's keeps an
  Activity in the background from drawing.
- A registration carries an owner token: only the list that registered the mirror can clear it, so a list leaving
  the composition during a navigation transition cannot clear a newer list's mirror. It is removed in a
  `DisposableEffect`.
- Without a host, or when the host is in another root (a dialog or popup window), `ScheduleListLazyContent` wraps the
  `LazyColumn` in a host of its own (the caller's modifier stays on the list), so the drag still works, drawn over
  the list only.
- The View overlay `FrameLayout` stays as it is for the View list.

### D4. Mirror (FR-3, FR-4)
- The list registers the dragged row's content in the overlay while a drag runs: the same item composable the
  `LazyColumn` calls, with the same arguments, under the list's `currentCompositionLocalContext` (read through
  State, so a change during the drag reaches the mirror), so theme, time zone and lifecycle owner are the list's.
- The drag controller shows and hides the mirror itself, from the gesture and the drop, outside composition and in
  the same snapshot change as the row's visibility, so the row and the mirror swap in the same frame.
- The overlay places it with `Modifier.layout`/`graphicsLayer` lambdas that read the drag position in the layout and
  draw phases, so a finger move does not recompose the mirror. Size: the list width; height: its own content.
- `graphicsLayer { alpha = 0.8f; shadowElevation = 8.dp; shape = RectangleShape }`.
- Position in the overlay: `hostCoordinates.localPositionOf(listCoordinates, Offset.Zero)`, which also follows
  transforms during a transition, plus
  `x = finger dx` and `y = dragged row's start top + finger dy`. In the View, `ItemTouchHelper` moves the invisible
  original by the finger's dy and the mirror copies the original's window position, so y ends up the same; x is the
  finger minus its offset at the start (the finger dx when there is no scale, #958).
- The original stays laid out with `graphicsLayer { alpha = 0 }` while dragging and is hidden from accessibility
  (View: `INVISIBLE`), so a uiautomator dump has one copy of each id.
- The mirror is inert: a container `pointerInput` consumes everything (a second finger must not press its complete
  button), `focusProperties { canFocus = false }`, its fields and complete button are disabled, and it is composed with
  `LocalSaveableStateRegistry provides null` (the captured registry belongs to the list, not the item).
- Rows get a role (`List` or `Mirror`), so a row skips its side effects in the mirror (focus reporting,
  `bringIntoView`, later the selection button and edit state of #955 and #961).
- The mirror container is tagged `scheduleList:dragMirror`; its rows keep their own tags (the View mirror layout also
  reuses the row ids). The host applies `testTagsAsResourceId()` because it sits outside the `PlaneatApp` root.

### D5. Swap rule (FR-7, FR-8)
Pure `scheduleListDragTargetKey(...)`, a port of `ItemTouchHelper.moveIfNecessary` and `chooseDropTarget` for a
vertical list:
- Input: the dragged row's slot (index, top, unscaled height), its drawn top (`start top + finger dy`), and the
  visible rows (index, top, height). All in viewport pixels from `LazyListLayoutInfo` (laid-out positions, not the
  animated ones, as `getTop()`).
- No move until `|drawn top - slot top| >= height / 2` (`getMoveThreshold` 0.5).
- Candidates: visible rows other than the dragged one that overlap the drawn rectangle vertically (touching edges
  count), ordered by distance from the drawn centre, so a tie goes to the nearest one.
- Down: rows whose bottom is above the drawn bottom and below the slot bottom; the one furthest from the drawn
  bottom wins. Up: rows whose top is below the drawn top and above the slot top; the furthest wins.
- The winner is rejected (no move) when it is not a movable type or not fully visible (top at or below the viewport
  start, bottom at or above the viewport end minus the end content padding), as `onMove` returns false in the View.
- The move is a real move to the winner's position; the call names the winner by key, and the reducer checks it
  against its own list, so a stale layout cannot move the wrong row.
- The gesture checks after every finger move, and a `snapshotFlow` over the layout info checks after each measure
  (#958's auto scroll needs that). Before anything is allocated, a check returns while the dragged row is less than
  half its height from its slot. No new move is checked until the layout shows the dragged key at its new index
  (`ItemTouchHelper` skips while a layout is requested). No dragged key in the layout means no move.

### D6. First visible row (FR-6)
`LazyColumn` keeps the first visible key in place, so moving that row scrolls the list. When `firstVisibleItemIndex`
lies between the move's two positions (inclusive), the list calls
`requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)` in the same frame, which keeps the
position by index for the next measure. Only then, because the call also stops a running scroll (#958's auto scroll
must scroll with `scrollBy`).

### D7. Reorder state machine (FR-9 to FR-13, FR-15)
Pure, immutable `ScheduleListReorder` in `content`: the shown `ScheduleListDisplay`, the drag (`key`, phase
`Dragging` / `Settling`) and the latest pending display. Each call returns the next value and the effects for the
caller.

| Call | Idle | Dragging | Settling |
|------|------|----------|----------|
| `offer(display)` | shows it (`Show`) | keeps it as pending, ends the drag: `EndDrag`, `PositionUpdate` | replaces the pending one |
| `startDrag(key)` | `Dragging` if the key is a shown Content row | rejected | rejected |
| `move(key, to)` | rejected | real move if `to` is movable | rejected |
| `drop()` | - | `Settling`, `PositionUpdate` | - |
| `settle()` | - | - | `Idle`; `Show(pending)` when there is one, else the local order stays |

- `PositionUpdate` carries `ItemPositionUpdate(snapshot = shown items)`, emitted once per drag, with or without a
  move. It goes out at the drop (View: `onMoveEnded` → `syncMoving` right after the drop); the new list waits for the
  settle (View: `stopDragging` completes after the 250 ms scale animation).
- After the settle without a pending list the local order stays, so the echo from the repository changes nothing on
  screen (FR-13, FR-15): the keys are already in that order.
- The caller feeds every display from `toScheduleListDisplays` through `offer`; the scroll restore and the formatter
  cache release run where a `Show` is applied, as now. A `Hidden` display during a drag is pending like any other;
  the `LazyColumn` stays until the settle.
- `dispose()` (the list leaves the composition mid-drag): back to idle, with a `PositionUpdate` only when a row moved,
  so a reorder is not lost. A judgement call; the View clears its resources and loses the order.
- Selection mode turning on during a drag does not end it (View: `isLongPressDragEnabled` only gates the start).
- `isLineVisible` in the local order stays as it was until the echo arrives, as in the View.
- The keys come with each shown list (`ScheduleListDisplay.Shown.keys`, worked out off the main thread since the #953
  review; a schedule's key is its id as a `Long`) and are used by the list, the move check and the settle; a move
  computes the keys of the moved list once. Keys are `Any`.
- A schedule shown twice gets its key suffix by position, so a move that would give the dragged row its twin's key
  is rejected (the drag would otherwise follow the twin).

### D8. Drop and settle
- On the drop the mirror is removed and the original is drawn again, offset by `drawn top - slot top`, and animates
  to 0 in 250 ms with accelerate-decelerate (`ItemTouchHelper`'s recover animation takes the item animator's move
  duration, `DefaultItemAnimator` 250 ms, and `ValueAnimator`'s default interpolator).
- `settle()` runs when the recover animation ends (250 ms, the length of the View's scale animation, which is what
  `stopDragging` waits for), or at once when the dragged key is not laid out (View: `NO_POSITION`).
- The recover offset is taken from a slot that is laid out (after the move gate of D5).
- The dragged row has no placement animation while dragging or settling (`animateItem(placementSpec = null)`), draws
  above its neighbours (`zIndex`, as `ItemTouchHelper`'s drawing order until `clearView`) and is pinned
  (`LocalPinnableContainer`), so it stays composed for #958 and #961.
- The drag position and the recover `Animatable` live in the list's drag state, not in the row.
- A forced end (D7 `EndDrag`) does the same as a drop; the gesture keeps consuming until the finger lifts (D2).

### D9. Contract wiring (FR-16)
- `ScheduleListContentRow` gets `rowDragging`; the list passes `rowDragging` and `listDragging` into
  `ScheduleListContentConditions`, so the dragged row's fields are disabled and cannot take focus (#950 C4 rule) and
  #960 sees `listDragging`.
- Pure `scheduleListCanStartLongPressDrag(item, conditions, reorderIdle)`: a Content row, the reorder idle, and the
  contract's `canStartLongPressDrag` (false in selection mode, during a drag or swipe, or with a range selection).
  #961 adds the row's range selection; #960 adds `listSwiping`.
- Haptic: `LocalHapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)` when the drag starts.
- `ScheduleListContent` passes `onItemPositionUpdated` to `ScheduleListLazyContent` (FR-18), read through
  `rememberUpdatedState`.

### D10. Structure for #955 and #966
The item composable (`ScheduleListLazyItem`) is the only thing the mirror calls, so new row content (selection
button, link card) shows in the mirror with no drag change. Per-row values stay parameters of the item composable
(no row-local state the mirror cannot see); #961 hoists edit state to the list for the same reason.

### D11. Pointer ownership table (FR-17)
Rows changed for drag: Scroll is blocked by a claimed drag from the list detector; Long press is owned by the list
(not the row) at the `Initial` pass; Drag handle keeps its row for #958; a new row: a second pointer on the list is
consumed during a drag, and the mirror takes no input. The final table is in the PR comment and is
posted on #932 after the device check.

### D12. No clock
Waits are `AwaitPointerEventScope.withTimeoutOrNull` and animations are `Animatable`. No `SystemClock`, `Clock` or time values.

## Tasks
1. Swap target rule with tests.
   - **Verify**: harness `ScheduleListDragTargetTest`
2. Reorder state machine with tests.
   - **Verify**: harness `ScheduleListReorderTest`
3. Drag start decision with tests.
   - **Verify**: harness `ScheduleListDragStartTest`
4. Overlay host, drag state and gesture, mirror; list wiring (`offer`, settle, `ItemPositionUpdate`, first visible
   row, `animateItem` for the dragged row); row `rowDragging`; `MainActivity` host.
   - **Verify**: CI `assembleDebug`, release unit tests and Jacoco
5. Docs (`maestro/id-contract.md`), device prompt, pointer ownership table.

## Verification
testStrategy: unit+ui

- Unit: the new tests in `core:component:schedulelist`, also run in a local JVM harness built from the same sources.
- UI: on the reference device from the user's laptop with `maestro/scripts/gesture.sh` (D13 of #932); no Compose UI
  tests.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | requirements.md |
| 2026-12-22 | Design review (opus): gesture keys, hit test, pointers, forced end (D2); list lifecycle gate, owner token, other roots (D3); inert mirror, role, accessibility (D4); ties, key-checked moves, check after measure (D5); scroll request only around the first visible row (D6); dispose, Hidden, selection mode (D7); settle on the animation end, zIndex, pin (D8); FR-18 | Review |
| 2026-12-22 | Code review round 1 (opus): drop in `finally` when the detector restarts, mirror shown and hidden by the controller in the same frame as the row, mirror locals read through State, mirror focus and complete button off, keys cached | Code review |
| 2026-12-22 | Code review round 2 (opus, ready): presenter cleared only by its owner, recover offset set before the swap, one key list per shown list | Code review |
| 2026-12-22 | PR review (code, performance): twin key check in `move`, keys per shown list, one move check per finger move with an early return, no start hook until #958, function name | PR review |
| 2026-12-22 | Merged the #952 to #954 review fixes: keys are `Any` and come with `Shown`, a replay is told apart by its stamp | Parent branches |
