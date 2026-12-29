# Plan: Port swipe clamp actions (#960)

## Overview
Port the View list's swipe clamp to the Compose list as a list-level gesture with a small state controller, a clamp
layer behind each Content row, and pure rules taken from `ScheduleListItemTouchCallback`.

## Decisions
| # | Topic | Decision |
|---|---|---|
| D1 | Branch | `feature/issue960` from `feature/issue959`, with `feature/issue965` merged (#964 inside); PR base `feature/issue959` |
| D2 | Where the gesture lives | One `Initial`-pass detector on the LazyColumn after drag-to-select and the drag (#959 order), so it survives the row leaving the composition and sees consumption by the others |
| D3 | Start | Past the slop, strictly more horizontal than vertical, on the row under the finger at that moment; not when the DOWN stopped a scroll; decided once per gesture |
| D4 | State | `ScheduleListSwipeController`: per-row offsets as snapshot state, an injected animate function (Compose `animate` with `tween`), no `Animatable`, no clock |
| D5 | Close triggers | DOWN outside the clamp of the row swiped last; `DragInteraction.Start` of the list (ignored for a DOWN that stopped a fling); selection mode; drag start; schedule change (reset); composition leave (reset); a row that left the list closes at once |
| D6 | Contract | `listSwiping` = a swipe follows a finger (the View's action state); `rowSwiping` = offset not 0 |
| D7 | #822 | Pending completion read at swipe start (shown != saved). A pressed Delete marks the row until it leaves the composition or its schedule changes; while a marked row has left the list but fades out, no row may start a swipe |
| D8 | Rendering | `ScheduleListLazyItem` wraps the row in a Box cut at the item's bounds: the clamp (composed only while open, not for the mirror) and the row translated in a graphics layer; swipe state only on schedule rows |
| D9 | Buttons | Positions from `scheduleListSwipeDetailsStart`/`DeleteStart` (floats, no per-frame objects); each button draws its own background, widened past the open width, so the delete background covers the details text as the View's child order; `placeRelative` and mirrored drawing for RTL |
| D10 | Press feedback | None, as the View's transparent buttons (user: same behaviour for now); D24 pressed colour later |

## Tasks
1. Pure rules and tests (`ScheduleListSwipe.kt`).
2. Controller and tests (`ScheduleListSwipeController`).
3. Clamp layer, animations, gesture (`ScheduleListSwipeClamp.kt`).
4. Wiring in `ScheduleListLazyItem`, `ScheduleListLazyContent`, `ScheduleListContent`.
5. Review, CI, device prompt.

## Verification
testStrategy: unit

- JVM harness for the rules and the controller; CI for the module tests and the Compose code.
- Device checks with Maestro and the gesture scripts (prompt in the PR decisions comment).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial plan | Requirements, design review (Opus) |
| 2026-12-22 | D5: a fading row closes at once; D4: DOWN state kept in the controller | Code review (Opus) |
| 2026-12-22 | D8: item clip, swipe state on schedule rows only; D9: per-button backgrounds, float geometry; D5: selection mode closes in a side effect, changed clamps checked with each list's keys | Code and performance reviews of #1037 |
