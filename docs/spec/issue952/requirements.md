# Requirements Analysis: [Refactor] Extract shared ScheduleList sync and event rules (#952)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/952
- Parent issue: #932 (task list item 6)
- Labels: Refactor, Compose
- Created: 2026-12-21
- Last Updated: 2026-12-22
- Analysis Baseline: 2026-12-04T06:06:31Z (issue `updatedAt`; no comments)

## Background and Problem
`SyncableState` and the selection/completion sync rules live inside the View list (`ScheduleListFragment`,
`ScheduleListAdapter`). They use `SystemClock` and `LifecycleCoroutineScope` and have no tests. The Compose list
built from #953 onward must follow exactly the same rules, so the rules have to be shared instead of re-implemented
(#932: "Share only `SyncableState` and the sync/event rules (#952)").

`SyncableState` stamps every `set()` with `SystemClock.elapsedRealtime()`. Two `set()` calls in the same millisecond
get the same stamp, so the second one is treated as already applied and is lost.

## Goals
One tested, Android-independent implementation of the sync and event rules that both the View list and the Compose
list use, with the View list switched to it and its behavior unchanged except for the fixed bugs listed under
Conflicts and Notes (FR-2, FR-6 and two found during the work).

## Scope
### In Scope
- `SyncableState` on a `CoroutineScope` with a monotonic sequence (no clock, see FR-1).
- The completion/selection sync and the event routing to consumers, moved into a shared class.
- Unit tests on virtual time (`runTest`).
- Switching the existing Fragment/Adapter to the shared class.
### Out of Scope
- The drag/pending state machine (rebuilt in Compose, #932).
- AnnotatedString precomputation (D5).
- The Compose list itself (#953).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | `SyncableState` runs on a plain `CoroutineScope` (not `LifecycleCoroutineScope`) and uses no wall clock (`SystemClock`): ordering comes from a sequence and waiting from coroutine `delay`, so tests run on virtual time. (Changed 2026-12-22: the injectable clock was dropped, see plan D1.) | Body; User (plan approval) |
| FR-2 | `SyncableState` orders local changes with a monotonic sequence, so two `set()` calls in the same millisecond are both applied (the last value wins and is never dropped). | Body; Parent (Intended differences) |
| FR-3 | Every sync after the first is applied 300 ms late, whether or not there was a local change. The first sync is applied at once. | Body; Parent (Spec corrections) |
| FR-4 | A local change (`set()`) is reflected at once; the 300 ms delay applies only to external (synced) values. | Parent (Spec corrections) |
| FR-5 | Completion and selection sync and event routing live in a shared class: each consumer (completion, selection) receives events only after its own first sync. | Body; Parent |
| FR-6 | Selection updates are delivered only while the screen is STARTED, and only the latest one. The replay=1 re-subscription is not carried over: returning from home does not deliver an already delivered selection again, so a cleared selection does not come back. A consumer change does not deliver an already delivered selection again either. | Body; Parent (Intended differences) |
| FR-7 | A `SelectionUpdate` is emitted at once on a local selection change, and only when the selected set actually changes. | Parent (Spec corrections) |
| FR-8 | The shared classes live in the package `com.nlab.reminder.core.component.schedulelist.content` (outside `**/ui/**`, which Jacoco excludes). | Body |
| FR-9 | The existing View Fragment/Adapter uses the shared class instead of its own copy of the rules. | Body |
| FR-10 | The shared classes belong to the schedulelist module, not a common module, and stay `internal` (as `SyncableState` is today). Nothing new becomes `public`. | User (2026-12-22, project chat) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | Unit tests for the shared classes run on virtual time (`runTest`, no real waiting). | Body |
| NFR-2 | The #948 Maestro flows still pass on the device with the View list. | Body |

## Acceptance Criteria
- [ ] `SyncableState` takes a `CoroutineScope`; no `SystemClock` or `LifecycleCoroutineScope` in the shared code.
- [ ] A test shows two `set()` calls at the same virtual time both take effect.
- [ ] Tests cover: first sync at once, later syncs 300 ms late, local change at once, events only after first sync, selection only while STARTED and latest only, no re-delivery after STOP → START.
- [ ] The classes are in `...schedulelist.content`, are `internal`, and appear in the Jacoco report.
- [ ] `ScheduleListFragment`/`ScheduleListAdapter` use the shared class.
- [ ] `./gradlew :core:component:schedulelist:test` passes (CI).
- [ ] The #948 flows (`maestro/scripts/run-baseline.sh`) pass on the reference device.

## Impact
- `core/component/schedulelist/.../ui/content/SyncableState.kt` (moved and changed)
- `core/component/schedulelist/.../ui/content/ScheduleListAdapter.kt` (completion/selection `SyncableState`, `setSelected`, `syncSelected`, `syncCompletionChecked`, event channels)
- `core/component/schedulelist/.../ui/content/ScheduleListFragment.kt` (`createUserInteractionSyncFlow`, `withSync`, `forwardEventToConsumer` for completion and selection)
- `core/component/schedulelist/.../ui/content/FlowExt.kt` (`MutableLatestSharedFlow`, used by many other flows too)
- New tests under `core/component/schedulelist/src/test/.../schedulelist/content/`
- `maestro/flows/b/b1_completion_toggle.yaml`, `maestro/flows/i/*` cover the behavior on the device.

## Open Questions
N/A. Q1 to Q4 were decided at approval on 2026-12-22; the decisions are under Conflicts and Notes.

## Conflicts and Notes
- The issue body and #932 agree. #932's "Spec corrections" add FR-4 and FR-7, which the body does not repeat.
- Decisions on the open questions (approved 2026-12-22):
  - Q1: a selection update made while not STARTED and not yet delivered is delivered once (the latest) on the next
    STARTED; an update already delivered is never delivered again. This also holds when the stop happens in the
    same dispatch round as the change.
  - Q2: completion events are delivered whatever the lifecycle state, every event in order, buffer of 128 dropping
    the oldest (today's behavior).
  - Q3: events made before the first sync are held and delivered after it: every completion event, the latest
    selection.
  - Q4: while no consumer is set, completion events are dropped and the latest selection update waits for a
    consumer (today's behavior for both; the old replay kept the latest selection).
- Fixed during the work (intended differences, found in review on 2026-12-22):
  - Completion events made before the first sync were meant to be held and delivered (Q3), but the old
    `forwardEventToConsumer` dropped them on `Main.immediate`: the consumer collector was still queued when the
    buffered events were read. They are now delivered.
  - `SyncableState.snapshot()` could return the value before a just-applied change for a few dispatches, so a quick
    second change could build on a stale set. It now returns the latest decided value.
- Today a later sync is applied with `collectLatest`, so a newer sync within the 300 ms replaces a pending one, and a
  new local change cancels a pending sync. This is current behavior, not a stated requirement; the plan keeps it.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-21 | Initial draft | Body, Parent #932 |
| 2026-12-22 | Approved (Gate 1); open questions Q1-Q4 accepted as proposed | User |
| 2026-12-22 | FR-1: injectable clock dropped in favour of a sequence and coroutine `delay` (plan D1) | User, plan approval |
| 2026-12-22 | Recorded two fixes found in review as intended differences; FR-6 also covers consumer changes; wording updated for FR-1 (virtual time) | Code review round 1 |
| 2026-12-22 | Open questions moved to decisions; Q4 split by event type to match today's behavior; Q1 holds when stop and change land in the same round | Code review round 2 |
| 2026-12-22 | Added FR-10: shared classes stay `internal` in the schedulelist module | User, project chat |
