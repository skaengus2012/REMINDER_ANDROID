# Requirements Analysis: [Task] Port drag reordering with overlay mirror (#956)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/956
- Parent issue: #932 (task list item 10, ★)
- Depends on: #954 (Content row, Draft PR #1027), #950 (text field decision, closed)
- Labels: none
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body and comments (pointer ownership table) and
  #950 decision comments as of 2026-12-22

## Background and Problem
Drag reordering with a mirror in a top-level overlay is a top-priority area of the Compose port (#932). The View list
uses `ItemTouchHelper`, a `FrameLayout` overlay added by `MainActivity` and a separate mirror layout that has drifted
from the original row (#902). The Compose list (#953, #954) has no drag yet; `ScheduleListLazyContent` has a TODO for
the wait on a running drag before new items are applied.

## Goals
Long-press drag reorders rows in the Compose list like the View list: the same row drawn as a mirror in an app-level
overlay, the same swap rule, and the same order of events when the list changes during a drag.

## Scope
### In Scope
- A Compose drag overlay at the app root, provided through a CompositionLocal, shown only while STARTED.
- Long-press drag start with the LONG_PRESS haptic.
- The mirror: the same composable with the same state as the original (alpha 0.8, 8 dp elevation), x following the
  finger and y following the original position; the original keeps its space.
- A drag that survives the dragged row leaving the composition, and no jump when the first visible row takes part in
  a move.
- The swap rule, movable types and the fully visible range.
- External list updates during and after a drag, and `ItemPositionUpdate`.
- The contract rows for selection mode and swipe ↔ drag, and the final pointer ownership table.
- A device check with the D13 gesture scripts and debug frame stats (D25, reference only).
### Out of Scope
- The drag handle, thumbnail scale, scroll guard and auto scroll (#958); the selection mode layout (#955).
- Drag-to-select (#959), swipe clamp (#960), editing (#961, #962).
- Group headers drawn as real rows (#967) and the inline form (#963): they are movable types here, but are drawn by
  those issues.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | A Compose drag overlay sits at the app root and is provided to the list through a CompositionLocal. It draws the mirror only while the host is at least STARTED. | Body |
| FR-2 | A long press on a Content row starts a drag and performs the LONG_PRESS haptic. | Body; Parent (spec corrections) |
| FR-3 | The mirror is the same composable as the original row with the same state (D26), drawn at alpha 0.8 with an 8 dp elevation. | Body; Parent (D26) |
| FR-4 | The mirror's x follows the finger and its y follows the original position; the original keeps its space in the list. | Body |
| FR-5 | The drag gesture is not cut off when the dragged row is disposed. | Body |
| FR-6 | Moving a row with the first visible row does not make the list jump. | Body |
| FR-7 | A row moves after the dragged row has moved half of its own height from its place, choosing the target by edges as `ItemTouchHelper` does, using the unscaled height. The move is a real move (remove and insert), not a swap. | Body; Parent (spec corrections, intended differences) |
| FR-8 | A move targets only rows that are fully visible and of a movable type: Content, Form, GroupHeader, SubGroupHeader (D17). Only Content rows can be dragged. | Body; View code (`MovableViewHolder`, `DraggableViewHolder`) |
| FR-9 | When a new list arrives during a drag, the drag ends at once: the local order is committed, the drop settles, `ItemPositionUpdate` is emitted once, and then the new list is applied. | Body |
| FR-10 | Of the lists that arrive while a drag is ending, only the latest is applied. | Body |
| FR-11 | Moves are rejected while a list is being applied. | Body |
| FR-12 | A drop emits `ItemPositionUpdate` once, even when nothing moved. | Body |
| FR-13 | After a drop, the list keeps the local order until the next list arrives. | Body |
| FR-14 | After a forced end, leftover finger movement does not scroll the list. | Body |
| FR-15 | Moves already on screen are not animated again when the new list is applied. | Body |
| FR-16 | Contract rows: in selection mode the long-press drag does not start (the handle drag is #958); swipe and drag exclude each other (swipe arrives in #960). | Body; Parent (interaction contract) |
| FR-17 | The pointer ownership table on #932 is finalized for drag. | Body; Parent (comment 2026-12-20) |
| FR-18 | `ScheduleListContent`'s `onItemPositionUpdated` reaches the Compose list. | `ScheduleListContent` API (unchanged, #932 strategy) |
| FR-19 | Logic that is not a composable lives in `...schedulelist.content` and is `internal`. | User (2026-12-22); #954 FR-15 |
| FR-20 | No code reads the current time (`SystemClock`, `Clock`, time values); waits use `delay` and ordering uses sequence. Tests use `runTest` virtual time. | User (2026-12-22) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | The View list is unchanged and stays the default. | Parent (Strategy) |
| NFR-2 | No Compose UI tests; gestures are checked on the device with Maestro and `adb shell input motionevent` (D13). | Parent (D13) |
| NFR-3 | Frame stats are recorded on the debug build for reference only (D25). | Body; Parent (D25) |
| NFR-4 | The structure leaves room for #955 (selection mode layout) and #966 (link card) to add row content without touching the drag code. | Coordinator note (stack order) |

## Acceptance Criteria
- [ ] Unit tests: the swap rule, the reorder state machine (drop, forced end, latest pending list, rejected moves,
      emit on drop without movement, local order kept), the drag start decision (selection mode, busy list).
- [ ] CI builds debug and release and runs the unit tests.
- [ ] On the device (gesture scripts): long-press drag reorders on the Compose list, the order survives a relaunch,
      the mirror looks like the original, a forced end by an external update behaves as FR-9, and frame stats are
      recorded (device prompt).

## Impact
- `core:component:schedulelist`: new pure logic in `content`, a drag layer and an overlay host in
  `ui/content/compose`, changes in `ScheduleListLazyContent`, `ScheduleListLazyItem`, `ScheduleListContentRow` and
  `ScheduleListContent`.
- `app`: `MainActivity` puts the overlay host at the root. The View overlay `FrameLayout` stays for the View list.

## Open Questions
None. Decisions were made without stopping (user, 2026-12-22) and are recorded in `plan.md` and the PR comment.

## Conflicts and Notes
- `ItemTouchHelper` emits `ItemPositionUpdate` right after the drop and waits for the 250 ms scale animation before a
  new list goes in. The issue lists "commit order, wait for settle, emit, apply"; both orders give the same visible
  result, and the plan follows the View timing.
- The View swaps the two positions (`tryMove`); #932 lists the real move as an intended difference.
- The View mirror differs from the original (#902, #932 spec corrections); the Compose mirror is the original
  composable, so it matches by construction (D26).
- J2 and J3 (`flows/j`) need a focused field, so they cannot pass on the Compose list before #961. #950 left the C4
  rule (the dragged row's fields must not take focus) to #956 and #961; it is wired here and checked once #961 adds
  focus.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Issue body, #932, #950, View code |
