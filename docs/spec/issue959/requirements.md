# Requirements Analysis: [Task] Port drag-to-select range and auto scroll (#959)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/959
- Parent issue: #932 (task list item 13)
- Depends on: #955 (selection mode layout, Draft PR #1031), #956 (drag reordering, Draft PR #1030); stacked on #958
  (Draft PR #1033)
- Labels: none
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body (D13, D19, spec corrections, interaction
  contract, intended differences) and its pointer ownership comment; decision comments of #1030, #1031 and #1033 as of
  2026-12-22; View code (`ScheduleListSelectionHelper`, `MultiSelectTouchListener`, `ContentViewHolder`,
  `ScheduleListFragment`)

## Background and Problem
#955 drew the selection button in the Compose list, and a press on it only flips that plan. In the View list a DOWN on
the selection button starts drag-to-select: moving over other rows selects them, and the list scrolls by itself near
its top and bottom edges. The View code also has latent bugs: it ignores the `selected` value it is given, so it only
"paints" and never reverts, it does not handle a touch cancel, and the range only updates on a finger move.

## Goals
The Compose list supports drag-to-select from the selection button with a range that can shrink and switch sides
(D19), the View's hotspot auto scroll converted to a time base, and a clean end on cancel.

## Scope
### In Scope
- Starting drag-to-select on DOWN on a selection button in selection mode; the list owns the rest of the gesture.
- The range rule of D19 and the start value (opposite of the start plan's current selection).
- Skipping non-Content items, blocking list scrolling while active, ending when selection mode ends.
- The hotspot and its auto scroll, time-based, stopping when the finger leaves the list.
- Ending cleanly on a touch cancel; updating the range while the finger is still (during the auto scroll).
- The pointer ownership table row for the selection button and the new auto scroll row.
- Moving Maestro I3 to `flows/common/wait_row_button_state.yaml` so it reads `checked` on the Compose list.
- A device check prompt for the D13 gesture scripts.
### Out of Scope
- The selection mode transition animation (#957), swipe (#960), editing (#961, #962), completion (#965).
- Maestro B1 and A2: they read the complete button, which belongs to the completion toggle (#965).
- Haptics: none (issue body).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | In selection mode, a DOWN on a Content row's selection button starts drag-to-select at once; from then on the list owns every pointer of the gesture until all are up. | Body; View (`buttonSelection.touches()` filtered to `ACTION_DOWN`, `MultiSelectTouchListener` intercepts) |
| FR-2 | The start value is the opposite of the start plan's current (latest decided) selection, and the start plan takes it at once, so a tap still flips one plan. | Body; View (`dragSelected = findSelected(id).not()`, `setIsActive` selects the initial index); #955 |
| FR-3 | It does not start while the list is scrolling when the DOWN arrives, before the first selection sync, or while a row drag runs (a settling drop does not block it). | #1031 (no flip while scrolling, first sync); #956/#958 (mutual exclusion) |
| FR-4 | The range is every Content plan between the start row and the row under the finger, in list order. Plans that leave the range go back to the value they had before they first entered it: moving back toward the start shrinks the range, and crossing the start clears the other side (D19). Non-Content items are never changed. | Body; Parent (D19, intended differences) |
| FR-5 | When the finger is not over a row (between rows, over padding, outside the list), the last row under it stays the end of the range. | View (`NO_POSITION` keeps `lastDraggedIndex`) |
| FR-6 | While active, the list does not scroll by the user; only drag-to-select's own auto scroll moves it. | Body; View (the listener intercepts every event) |
| FR-7 | The hotspot height is `max(25% of the list height, 120 dp)`, at the top and the bottom of the list (content padding included). Whether it follows list height changes is stated in the plan. | Body; View (`hotspotHeight`, set in `doOnLayout`) |
| FR-8 | In the top hotspot the list scrolls up by `(hotspot − (y − top)) / 2` px per 15 ms, in the bottom hotspot down by `(y − bottomStart) / 2` px per 15 ms (integer pixels as the View), converted to a time base so every refresh rate scrolls as far in the same time. It stops when the finger leaves the hotspots, including leaving the list, and starts only after the finger has moved once. | Body; View (`MultiSelectTouchListener`, `autoScrollDelayTimeInMillis = 15`) |
| FR-9 | The range follows the row under the finger after every finger move and after every auto scroll step, so it updates while the finger is still. | Body; Parent (intended differences, D6) |
| FR-10 | Releasing or cancelling the first pointer ends drag-to-select and its auto scroll; the changes already made stay. The rest of the gesture keeps being consumed until all pointers are up. | Body; Parent (intended differences) |
| FR-11 | Leaving selection mode, a new list that no longer holds the start plan, or the list leaving the composition ends it the same way. | Body; View (`multiSelectionHelper.disable()`) |
| FR-12 | Each change of the range emits one `SelectionUpdate` at once (only when the set changes), through `ScheduleListUserInteractionSync`. | #932 spec corrections; #955 |
| FR-13 | No haptic feedback. | Body |
| FR-14 | TalkBack keeps the button's click action, which flips one plan as before. | #955 (D7); D26 |
| FR-15 | The pointer ownership table is updated for the selection button and drag-to-select's auto scroll. | Body; #932 |
| FR-16 | Logic that is not a composable lives in `...schedulelist.content` and is `internal`. | User (2026-12-22) |
| FR-17 | No code reads the current time (`SystemClock`, `Clock`, frame time stamps); waits use `delay` or animations, ordering uses sequence. Tests use `runTest` virtual time where time is needed. | User (2026-12-22) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | The View list is unchanged and stays the default. | Parent (Strategy) |
| NFR-2 | No Compose UI tests; gestures are checked on the device with the D13 scripts. | Parent (D13) |
| NFR-3 | The row changes only in the selection button's callbacks (a press with its pointer, a TalkBack click), because #957 and #966 change the row at the same time. | Coordinator note (stack) |
| NFR-4 | The gesture structure leaves room for the swipe of #960, stacked on this branch. | Coordinator note |

## Acceptance Criteria
- [ ] Unit tests: the start rule, the range and its revert, the hotspot, the auto scroll speed and its time base, the
      batch selection update.
- [ ] CI builds debug and release and runs the unit tests.
- [ ] Maestro I3 passes on both lists; the device prompt covers D19, the hotspot speed, cancel and the still finger.

## Impact
- `core:component:schedulelist`: new pure logic in `content`; a new drag-to-select controller and gesture in
  `ui/content/compose`; the selection button's press callback; `ScheduleListUserInteractionSync` gains a batch set.
- `maestro/flows/i/i3_drag_select/assert.yaml`, `maestro/id-contract.md`.

## Open Questions
None. Decisions were made without stopping (user, 2026-12-22) and are recorded in `plan.md` and the PR comment.

## Conflicts and Notes
- #1031 says B1, A2 and I3 move to the shared state flow "with #965 and #959". A2 and B1 read the complete button, so
  they stay with #965; this issue moves I3.
- The View computes the hotspot once, at the first layout; the Compose list reads the current height (FR-7, plan).
- The View's auto scroll runs every 15 ms of the main thread's handler, so a busy frame scrolls less; the Compose list
  scales each frame's step by its length (FR-8).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Issue body, #932, #1030, #1031, #1033, View code |
| 2026-12-22 | FR-3 settling allowed, FR-8 start after the first move, NFR-3 two callbacks | Design review (Opus) |
