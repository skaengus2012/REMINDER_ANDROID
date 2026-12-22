# Plan: [Task] Port drag handle start, thumbnail scale, scroll guard and auto scroll (#958)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/958
- Requirements: docs/spec/issue958/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
Finish the Compose drag of #956: the handle start, the thumbnail scale, the scroll guard and the edge auto scroll.
Rules that are not composables are pure Kotlin in `...schedulelist.content`, tested on the JVM; the gesture, timing
and drawing stay in `ui/content/compose`. The row only gains a press callback on its handle (#966 edits the row's
measure code at the same time).

## Architecture/Design

### D1. PR stack and CI
Branch `feature/issue958` from `feature/issue955` (#1031, on #1030, #1027, #1026, #1025). The PR base is
`feature/issue955`, and the body says it is stacked on #1031. CI runs only for PRs to `master` or `epic/**`, so the
base is `epic/issue932` while CI runs, then goes back. Parent updates come in with a merge commit (conflicts: the
resolve-conflict flow). The PR stays a Draft.

### D2. Handle start (FR-1 to FR-3)
- The handle reports its press; the list's detector starts the drag. On a DOWN while enabled (selection mode, not
  the mirror) the handle calls `onHandlePress(pointerId)`; the list records `(key, pointerId)` in the controller.
  The list's detector (`Initial` pass) already got the same DOWN; it then awaits that event's `Final` pass (the
  pattern `waitForUpOrCancellation` uses), when the handle's `Main` pass has run, takes the record for `down.id` and
  starts the drag at once with the LONG_PRESS haptic. Without a record it goes on to the long-press wait as before.
- The record is cleared whenever a gesture reads it and is matched by pointer id, so a second finger on a handle
  mid-drag or a cancelled DOWN cannot start a later gesture.
- `scheduleListCanStartHandleDrag(item, reorderIdle, scrollInProgress, conditions)`: a Content row, no drag running
  or settling, not scrolling when the DOWN arrived (read at the `Initial` pass, before the list's scroll handles the
  DOWN: the View's RecyclerView takes a DOWN that stops a fling), and `canStartHandleDrag` of the contract.
- After the start, the follow loop of #956 runs unchanged (FR-3), and the DOWN is consumed at `Final`.
- Rejected: hit-testing handle geometry in the list (coordinates to register, stale after moves, RTL), and a drag
  run by the handle itself (duplicates the follow loop the list owns since #956 D2).

### D3. Thumbnail scale and mirror geometry (FR-4 to FR-6)
- `scheduleListDragScaleNeeded(item)`: `linkMetadata.imageUrl != null`, as the View's thumbnail visibility.
- `scheduleListDragScale(rowHeight, targetHeight)` = `min(1, 150 dp / rowHeight)`, with the laid-out height.
- Mirror frame offset y (pure): for a scaled row `rowHeight/2·(1−s) − rowHeight/4` (the View's
  `getLocationInWindow` of the scaled original minus h/4), else 0. Offset x (pure): the View's `dragXOffset`, fixed
  at the start from the touch x, the list width and s; 0 when s = 1.
- `overshootEasing(fraction)` = `OvershootInterpolator` with tension 2.
- The controller keeps `rowScale` and `mirrorScale` as snapshot floats, set in `start()` in the same snapshot as the
  mirror (row s, mirror 1), then the mirror animates to s (250 ms, Overshoot). On drop the row animates s → 1
  together with the recover slide; `settle` finishes when both end. The overlay applies `mirrorScale` in its
  `graphicsLayer` (centre pivot); the dragged row modifier applies `rowScale`.
- Swap rule and auto scroll keep the unscaled height and position, as `ItemTouchHelper`.
- Known parity: at the drop the scaled row appears at the drawn top, not at the mirror's −h/4 place, as in the View.

### D4. Auto scroll (FR-8 to FR-11)
- Pure: `scheduleListAutoScrollOutOfBounds(drawnTop, rowHeight, travelY, contentTop, contentBottom)` from
  `ItemTouchHelper.scrollIfNecessary` (up only while the finger travelled up, down only while it travelled down;
  bottom before the content padding), and `scheduleListAutoScrollPerFrame(outOfBounds, rowHeight,
  maxScrollPerFrame, elapsedMillis)` from `interpolateOutOfBoundsScroll` (int per 60 Hz frame, 0 → ±1).
  `scheduleListAutoScrollDistance(perFrame, frameMillis)` turns it into the distance of one real frame.
- Timing without handling a clock in the code: a linear animation (`animate`) is the internal timer; its value is
  the played time and each frame adds the difference to the elapsed time. The code handles no time value itself;
  the animation computes the played time from the frame times, so the timer depends on the frame clock indirectly
  (user, 2026-12-22: internal timers are fine, the code should not handle the clock itself). It runs with a `MotionDurationScale` of 1, so the developer animator scale does not change the speed (the
  View's scroll ignores it too).
- The controller owns the job: started with the drag, cancelled in the same call that ends it (drop, forced end,
  dispose). It waits until the row is out of bounds (`snapshotFlow`), then scrolls inside
  `listState.scroll(MutatePriority.PreventUserInput)`; any frame with the row in bounds restarts the elapsed time at
  0. A cancelled scroll restarts the loop with the elapsed time kept.
- A frame counts for at most three 60 Hz frames, so a long pause does not jump the list ahead of the moves.
- Moves are checked after every measure by the existing `snapshotFlow` (FR-10).
- Rejected: frame time stamps (`withFrameNanos` deltas; the user's no-clock rule), frame counting with the refresh
  rate (wrong under dropped frames and variable rates), `delay` loops (not frame aligned), `dispatchRawDelta`
  (bypasses the scroll mutex and never shows the scrollbar).

### D5. Scroll guard (FR-7)
- Pure: `scheduleListScrollGuardBlocked(mirrorCenterY, listHeight, margin)`; the centre is the mirror frame top
  (with D3's offset) + rowHeight/2 in list coordinates; the list's bounds include its content padding.
- In the Compose list the only scroll during a drag is the auto scroll, so the guard skips its steps while the
  elapsed time keeps growing (the View reverts every scroll and its acceleration keeps running).

### D6. Pointer ownership table (FR-12)
- Drag handle: the row reports the DOWN, the list's detector owns the drag from that DOWN.
- Auto scroll: the drag controller, while the dragged row is past an edge in the direction of travel; it holds the
  scroll at `PreventUserInput`, stops on drop, forced end and dispose, and pauses while the guard is on.
- #959 can reuse the press report for the selection button.

## Implementation Steps
1. Pure scale geometry and easing (`content/ScheduleListDragScale.kt`) with tests.
2. Pure auto scroll rules and guard (`content/ScheduleListAutoScroll.kt`) with tests.
3. Handle start rule (`ScheduleListContentInteraction.kt`) with tests.
4. Controller, detector, overlay, row handle callback and list wiring.

## Verification
- `./gradlew :core:component:schedulelist:test` (CI); local JVM run of the pure tests.
- Device check prompt for the handle, auto scroll speed (60 Hz and 120 Hz), guard and frame stats.

testStrategy: unit

## Risks and Mitigations
- Pointer pass order: covered by the Compose pass contract; checked on the device.
- `requestScrollToItem` during the auto scroll: the loop restarts with the elapsed time kept.
- #966 conflicts in the row: only the handle's parameters change.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | requirements.md, design review |
