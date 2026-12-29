# Requirements Analysis: [Task] Port drag handle start, thumbnail scale, scroll guard and auto scroll (#958)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/958
- Parent issue: #932 (task list item 12, ★)
- Depends on: #956 (drag reordering, Draft PR #1030), #955 (selection mode layout, Draft PR #1031)
- Labels: none
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body (spec corrections, interaction contract);
  decision comments of #1030 (pointer ownership table) and #1031 (handle) as of 2026-12-22; View code
  (`ScheduleListItemTouchCallback`, `ScrollGuard`, `ScheduleListFragment`, `ContentViewHolder`) and
  `ItemTouchHelper` 1.x defaults

## Background and Problem
#956 added long-press drag to the Compose list and #955 drew the drag handle, but the rest of the View drag is
missing: the handle does not start a drag, rows with a link thumbnail are not scaled, nothing guards scrolling while
the finger is far outside the list, and a drag cannot scroll the list at its edges.

## Goals
The Compose drag behaves like the View drag for the handle, the thumbnail scale, the scroll guard and the edge auto
scroll, with the auto scroll at the same speed on 60 Hz and 120 Hz screens.

## Scope
### In Scope
- Starting a drag from the handle on DOWN in selection mode, with the LONG_PRESS haptic.
- Scaling rows with a link thumbnail to a 150 dp target height while dragged, and the mirror's position for them.
- The scroll guard (24 dp outside the list).
- The edge auto scroll with `ItemTouchHelper`'s defaults, time-based.
- The pointer ownership table rows for the handle and the auto scroll.
### Out of Scope
- Drawing the link card and its thumbnail (#966). Until it lands, a row with a thumbnail URL gets the mirror offset
  but its height (and so its scale) comes from the row as drawn.
- Drag-to-select and its own auto scroll (#959), swipe (#960), editing and range selection (#961, #962).
- Accessibility actions to move a row (#1031 D8, follow-up).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | In selection mode, a DOWN on a row's drag handle starts a drag of that row at once and performs the LONG_PRESS haptic. | Body; Parent (spec corrections); View (`button_dragHandle` touches filtered to `ACTION_DOWN`, `startDrag`) |
| FR-2 | The handle drag starts only when the contract allows it (`canStartHandleDrag`: selection mode, no range selection, detail not focused, no swipe), for a Content row, while no drag runs or settles, and not when the DOWN stops a scroll in progress. | Parent (interaction contract); View (RecyclerView takes a DOWN that stops a fling) |
| FR-3 | After a handle start, the drag follows the same pointer rules as a long-press drag (#956 FR-5, FR-14): only the first pointer moves it, every pointer is consumed until all are up. | Body ("Follow the pointer ownership table"); #1030 D2 |
| FR-4 | A dragged row whose item has a link thumbnail URL (`linkMetadata.imageUrl`) is scaled to `min(1, 150 dp / height)`: the hidden original at once, the mirror from 1 with an Overshoot interpolator over 250 ms. | Body; View (`isScaleOnDraggingNeeded`, `dragToScaleTargetHeight`, `DRAG_SCALE_ANIMATE_DURATION`) |
| FR-5 | On drop the original row scales back to 1 with the same Overshoot animation (250 ms), together with the recover slide. | Body; View (`onSelectedChanged(IDLE)`) |
| FR-6 | For such rows the mirror is offset by −height/4 from the position the View reads for the scaled original, and its x is placed as the View's `dragXOffset` does (the scaled mirror centred on the touch, kept inside the list width). | Body; View (`onChildDrawIfDraggableViewHolder`) |
| FR-7 | While the mirror's centre is more than 24 dp above or below the list, the list does not scroll; the drag goes on. | Body; View (`ScrollGuard`, `scrollGuardMargin`) |
| FR-8 | While the dragged row's drawn edge is past the list's top (moving up) or past the bottom before the content padding (moving down), the list scrolls toward it with `ItemTouchHelper.Callback.interpolateOutOfBoundsScroll`: at most 20 dp per 60 Hz frame, capped by how far the row is out of bounds relative to its height, accelerated by t^5 over 2 s, at least 1 px per frame. | Body; Parent (spec corrections); `ItemTouchHelper` |
| FR-9 | The auto scroll is time-based: on any refresh rate it scrolls the distance a 60 Hz device scrolls in the same time. The acceleration restarts whenever the row is back in bounds. | Body |
| FR-10 | Moves keep being checked while the list auto scrolls (the swap rule of #956 on the new layout). | `ItemTouchHelper` (`moveIfNecessary` after each scroll) |
| FR-11 | The auto scroll stops at once on drop, a forced end and when the list leaves the composition. | #956 FR-9; View (`ACTION_STATE_IDLE` stops the scroll runnable) |
| FR-12 | The pointer ownership table is updated for the handle and the auto scroll. | Body; #932 |
| FR-13 | Logic that is not a composable lives in `...schedulelist.content` and is `internal`. | User (2026-12-22) |
| FR-14 | No code reads the current time (`SystemClock`, `Clock`, frame time stamps); waits use `delay` or animations, ordering uses sequence. Tests use `runTest` virtual time where time is needed. | User (2026-12-22) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | The View list is unchanged and stays the default. | Parent (Strategy) |
| NFR-2 | No Compose UI tests; gestures are checked on the device (D13). | Parent (D13) |
| NFR-3 | Row layout code is touched as little as possible, because #966 changes the row's measure code at the same time. | Coordinator note (stack) |
| NFR-4 | Frame stats during auto scroll are recorded on the debug build for reference only (D25). | Parent (D25) |

## Acceptance Criteria
- [ ] Unit tests: the handle start decision, the scale and mirror geometry, the Overshoot easing, the out-of-bounds
      and scroll step rules, the scroll guard.
- [ ] CI builds debug and release and runs the unit tests.
- [ ] On the device: the handle starts a drag in selection mode with haptic; rows auto scroll at the edges at the same
      speed as the View list on 60 Hz (and, where available, at the same speed in time on 120 Hz); the guard stops the
      scroll past 24 dp; the thumbnail scale is checked once #966 draws the thumbnail.

## Impact
- `core:component:schedulelist`: new pure logic in `content`; changes in `ScheduleListDragController`,
  `ScheduleListLazyContent`, `ScheduleListDragLayer`, `ScheduleListDragOverlay`, `ScheduleListLazyItem` and the
  handle in `ScheduleListContentRow` (a press callback only).

## Open Questions
None. Decisions were made without stopping (user, 2026-12-22) and are recorded in `plan.md` and the PR comment.

## Conflicts and Notes
- The issue says "mirror y offset −height/4". The View subtracts h/4 from `getLocationInWindow` of the scaled
  original, which already moves its top by h/2·(1−s); D12 asks for the View's positions, so both terms are kept.
- `ItemTouchHelper` scrolls per frame, so on 120 Hz it scrolls twice as fast; FR-9 is an intended difference.
- `ItemTouchHelper` measures its acceleration with the wall clock. Here the elapsed time comes from an animation that
  ignores the system animator scale, so the user's no-clock rule holds and the speed matches.
- The View's guard reverts every scroll while blocked and its acceleration keeps running; in the Compose list the
  only scroll during a drag is the auto scroll, so the guard skips its steps while the elapsed time keeps growing.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Issue body, #932, #1030, #1031, View code, design review |
