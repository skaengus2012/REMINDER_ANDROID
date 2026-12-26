# Plan: [Refactor] Extract shared ScheduleList sync and event rules (#952)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/952
- Requirements: docs/spec/issue952/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
The completion and selection sync rules live in `ScheduleListAdapter` and `ScheduleListFragment`. Move them into
`internal` classes in `com.nlab.reminder.core.component.schedulelist.content`, test them with virtual time, and make
the View list use them, so the Compose list (#953) can use the same classes.

## Requirements
FR-1 to FR-10 and NFR-1 to NFR-2 in `requirements.md`. Accepted decisions for the open questions:
- Q1: a selection update made while not STARTED is held (latest only) and delivered once on the next STARTED.
- Q2: completion events are delivered whatever the lifecycle state, all of them, in order (buffer 128, drop oldest).
- Q3: events made before the first sync are held and delivered after it.
- Q4: keep today's behavior when no consumer is set: completion events are dropped; the latest selection update
  waits for a consumer (today's replay of the latest value does the same).

## Architecture/Design

### D1. No clock: a sequence plus coroutine `delay` (changes FR-1)
`SyncableState` uses the clock only to stamp values so it can tell whether a value is newer than the one last
applied. A per-instance sequence number answers that question exactly, and also fixes FR-2 (two `set()` calls in the
same millisecond get different numbers). The only waiting is `delay(300 ms)`, which already runs on virtual time under
`runTest`, so tests need no clock either. An injected clock would be an unused parameter.

So FR-1 became (approved with the plan on 2026-12-22): "`SyncableState` runs on a plain `CoroutineScope` and uses no wall clock (`SystemClock`); ordering
comes from a sequence and waiting from coroutine `delay`, so tests run on virtual time."

### D2. `SyncableState<T>` (moved to `...schedulelist.content`, `internal`)
```kotlin
internal class SyncableState<T>(
    scope: CoroutineScope,
    initialValue: T,
    syncDelay: Duration = 300.milliseconds,
) {
    val state: StateFlow<T>
    fun set(value: T)    // local: shown at once
    fun sync(value: T)   // external: first at once, later ones after syncDelay
    fun snapshot(): T    // latest local value even if not yet emitted
}
```
- Same algorithm as today (`combine(local, sync).collectLatest`), with `Long` sequence stamps instead of
  `SystemClock.elapsedRealtime()`. Sequences start at 1; 0 still means "never".
- Kept as is: a newer sync within the delay replaces a pending one; a local change cancels a pending sync and the
  sync is applied `syncDelay` after the local change.

### D3. `ScheduleListUserInteractionSync` (new, `internal`, `...schedulelist.content`)
One object per list screen; the Adapter (and later the Compose list) talks to it instead of owning two
`SyncableState`s and the event channels.
```kotlin
internal class ScheduleListUserInteractionSync(
    scope: CoroutineScope,
    syncDelay: Duration = 300.milliseconds,
) {
    val completionCheckedIds: StateFlow<PersistentSet<ScheduleId>>
    val selectedIds: StateFlow<PersistentSet<ScheduleId>>

    fun syncCompletionChecked(ids: PersistentSet<ScheduleId>)
    fun syncSelected(ids: PersistentSet<ScheduleId>)

    fun updateCompletion(update: CompletionUpdate)          // set() + queue the event
    fun setSelected(id: ScheduleId, selected: Boolean)      // set() + queue SelectionUpdate only if changed (FR-7)

    // Waits for the first completion sync, then hands every event to the current consumer; none -> dropped.
    suspend fun forwardCompletionUpdates(consumers: Flow<(CompletionUpdate) -> Unit>)

    // Waits for the first selection sync; delivers only while `started` is true; latest only; each update once.
    suspend fun forwardSelectionUpdates(started: Flow<Boolean>, consumers: Flow<(SelectionUpdate) -> Unit>)
}
```
- Completion events: `Channel(capacity = 128, onBufferOverflow = DROP_OLDEST)`, as today.
- Selection events: a `MutableStateFlow` holding the latest update with a sequence number, plus the sequence of
  the last delivered update. The forwarder delivers an update only if its sequence is newer and marks it in the same
  step as the consumer call, so an update is never delivered twice (FR-6), an update made while stopped waits for
  the next STARTED (Q1), and a stop or consumer change that cancels the forwarder cannot lose one. This replaces the
  replay=1 `SharedFlow`. (A conflated `Channel` was tried first; review round 2 showed it could lose an update that
  was handed over in the same dispatch round as a stop.)
- First sync: one `CompletableDeferred` per stream, completed by the first `sync…()` call.
- STARTED is passed in as `Flow<Boolean>` so the rule lives (and is tested) in the shared class without Android
  types. The Fragment passes `viewLifecycle.currentStateFlow.map { it.isAtLeast(STARTED) }`.
- `CompletionUpdate` and `SelectionUpdate` stay where they are (`ui.content`, used by other modules); no public API
  changes.

### D4. View wiring
- `ScheduleListFragment` creates `ScheduleListUserInteractionSync(viewLifecycleScope)` and gives it to
  `ScheduleListAdapter`.
- The Adapter reads `completionCheckedIds`/`selectedIds` for the ViewHolders and calls `updateCompletion` /
  `setSelected`; its `syncCompletionChecked`, `syncSelected`, `completionUpdateRequests` and
  `selectionUpdateRequests` are removed.
- The Fragment keeps `createUserInteractionSyncFlow()` (it reads View list items) and feeds the two sync calls
  while STARTED, as today; `withSync` and the two completion/selection `forwardEventToConsumer` uses are replaced by
  the two `forward…` calls.
- Everything else (other event channels, `MutableLatestSharedFlow`, drag state) is untouched.

## Tasks
1. Move `SyncableState` to `...schedulelist.content`, replace the clock with sequences and `LifecycleCoroutineScope`
   with `CoroutineScope`, add `SyncableStateTest` (first sync at once, later sync after 300 ms, newer sync replaces a
   pending one, local set at once and cancels a pending sync, two sets at the same virtual time both applied,
   `snapshot()` before emission and while the change is still being dispatched).
   - **Verify**: `./gradlew :core:component:schedulelist:test --tests '*SyncableStateTest'`
2. Add `ScheduleListUserInteractionSync` with tests for state and local changes (completion set + event, selection
   set + event only on change).
   - **Verify**: `./gradlew :core:component:schedulelist:test --tests '*ScheduleListUserInteractionSyncTest'`
3. Add `forwardCompletionUpdates` with tests: nothing before first sync, then held events in order, consumer switch,
   no consumer drops, buffer keeps the latest 128, an event for an unchanged id is still sent. (There is no lifecycle
   input, so "delivered while not started" needs no test.)
   - **Verify**: same test class
4. Add `forwardSelectionUpdates` with tests: nothing before first sync, only while started, latest only, an update
   made while stopped delivered once on restart, no re-delivery on restart or consumer change, waits for a consumer.
   - **Verify**: same test class
5. Switch `ScheduleListAdapter` and `ScheduleListFragment` to the shared class and remove the old code.
   - **Verify**: `./gradlew :core:component:schedulelist:test` and `:app:assembleDebug` (CI)
6. Check the Jacoco report lists the two classes in `content` with every reachable line covered (closing braces
   after loops that only end by cancellation stay reported as missed).
   - **Verify**: `./gradlew :core:component:schedulelist:jacocoTestReport` (CI or local)

## Verification
testStrategy: unit+ui

- Unit: `./gradlew :core:component:schedulelist:test`. This cloud environment has no Android SDK, so tasks 1 to 4
  are also run in a local JVM harness built from the same sources; the module test and the debug build run on
  GitHub CI for the Draft PR.
- UI: the #948 Maestro flows (`bash maestro/scripts/run-baseline.sh`) on the reference device, run by the user from
  their laptop (no device here). Areas B (completion) and I (selection) cover this change.
- Manual, on the device: in selection mode select items, clear the selection, go home and come back; the
  selection stays cleared (FR-6).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | requirements.md (approved 2026-12-22) |
| 2026-12-22 | Approved (Gate 2), including the FR-1 change | User |
| 2026-12-22 | Review round 1: `snapshot()` returns the latest decided value; thread and single-forwarder contract in KDoc; more tests (task 1, 3, 4) | Code review |
| 2026-12-22 | Review round 2: selection forwarding by sequence instead of a conflated channel; step test uses an infinite delay so it starts no real timer; task 6 wording | Code review |
| 2026-12-22 | Remaining steps run without waiting for the user; decisions recorded in a PR comment for later review | User |
