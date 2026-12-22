# Plan: [Task] Port completion toggle (#965)

- Requirements: [requirements.md](requirements.md)
- Branch: `feature/issue965` from `feature/issue964` (stacked on PR #1029)

## Context/Goals
Make the complete button of the Compose Content row toggle the completion like the View row (500 ms throttle, local
update at once, disabled in selection mode), and feed `completionPending` of the #932 interaction contract.

## Architecture/Design
The decisions were reviewed by a separate Opus reviewer before the code was written.

### D1. PR stack and CI
Same as #1026, #1027 and #1029: the PR's base is `feature/issue964`, switched to `epic/issue932` only while CI must
run (CI runs only for PRs to `master` and `epic/**`), then switched back.

### D2. Throttle (FR-2, FR-9)
`ScheduleListThrottleGate<K>(scope, window = 500 ms)` in `content`: `tryPass(key)` closes the key and reopens it with
`delay(window)` in the list's coroutine scope, started undispatched so the window starts at the tap, and opened again
when the scope is cancelled. One gate per list, keyed by schedule id, made in
`ScheduleListLazyContent`. Rejected: the shared `throttleClick` composable (reads the wall clock inside
`throttleFirst`, cannot run under virtual time, one collector per row, and its window is lost when a row leaves
composition), and a gate per row (a scope per row, same loss). Keying by id keeps the View's per-row behaviour, so two
rows can be tapped quickly. The window also survives the row moving or scrolling out, which is stricter than the View
(its throttle restarts on rebind) and not visible. The shared `throttleFirst` is not touched.

### D3. Target and policy (FR-1, FR-4, FR-5)
The target is `!shown completion` (the View's `isSelected.not()`), handed in by the row through
`Modifier.toggleable`'s `onValueChange`. The sync's snapshot is not used: before the first completion sync it is
empty while rows show their item's value, so a completed row would ask to be completed again.
`toggleScheduleListCompletion(update, selectionMode, gate, updateCompletion)` in `content` drops the tap in selection
mode (before the gate, so the window is not used), drops it while the gate is closed for the id, and otherwise calls
`updateCompletion`. The list also checks selection mode at tap time, apart from the row's `enabled`, so the tested
policy does not rely on the row. Taps before the first completion sync are accepted: the sync queues the event and
forwards it after the first sync (#952); the row shows the result once the backlog comes back.

### D4. Click modifier (FR-5, FR-7)
`CompleteButton` uses `Modifier.toggleable(role = Checkbox, interactionSource = null, indication = null)`, which also
sets the toggle state, the click action and `disabled` semantics, so the manual semantics keep only the content
description. No ripple, and the drawing does not read `enabled`, so a disabled button looks the same. TalkBack
activation goes through the same lambda and so through the throttle. Only the button's modifier and parameters change
in `ScheduleListContentRow.kt`.

### D5. `completionPending` (FR-6)
`scheduleListContentCompletionPending(completionChecked, savedComplete) = completionChecked != savedComplete`, from the
row's shown completion and `schedule.isComplete`. It covers the local value, the 300 ms sync and the backlog worker's
debounce, which is the span in which the row can move or disappear. It is also true for the 300 ms sync delay after a
completion changed elsewhere or a completed row newly shown (later syncs apply late), so #960 may block swipe on such a
row for that time; a tap-only rule would need a "local value newer than the last sync" signal from the sync. If #960
reads it only when a swipe starts, it can take it as a `() -> Boolean` so a save does not recompose the row. Rejected:
shown vs the item's backlog value (ends before the row moves), a time window (time handling), and leaving it unfed (in
the issue's scope). If the worker fails, swipe stays blocked on that row until the data settles. Today it only changes
`canStartSwipe`, read by #960.

### D6. Wiring (NFR-1)
The row gets `completionPending` and `onCompletionToggle: (Boolean) -> Unit`; `ScheduleListLazyItem` binds the id with
`remember(id, handler)`; the list's handler is remembered on the sync and the gate only, so rows are not recomposed by a
new lambda, and the `derivedStateOf` completion path stays, so a toggle recomposes one row.

### D7. Maestro (FR-10)
`flows/common/wait_row_button_state.yaml` and its two README lines are copied byte for byte from #955
(`feature/issue955`), so the later merge sees identical additions. B1's three `selected:` waits run that flow with
`BUTTON: button_complete`. `id-contract.md` is not edited: #955 already says B1 moves with #965; its sentence is updated
once #955 and this branch meet.

### Intended differences
- #822: swipe cannot start while a completion waits to apply (no swipe yet; #960 reads it).
- The throttle window outlives a row that scrolls out or moves (the View restarts it on rebind).
- If the completion work fails, `completionPending` stays true on that row until the data settles, so swipe stays
  blocked there (#960).
- A completion changed elsewhere, or a completed row newly shown, is pending for the 300 ms sync delay, so swipe is
  blocked on it for that time (#960).

## Tasks
1. Docs: requirements and plan.
2. `ScheduleListThrottleGate`, `toggleScheduleListCompletion`, `scheduleListContentCompletionPending`, with tests.
3. Row, item and list wiring.
4. Maestro B1 and the common flow.

## Verification
testStrategy: unit+ui

- Unit: the new tests in `core:component:schedulelist`, also run in a local JVM harness built from the same sources;
  the full build and the module tests run on CI.
- UI: Maestro B1 on both lists and manual checks on the reference device from the user's laptop.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial plan, after the Opus design review | requirements.md, review |
| 2026-12-22 | D2: undispatched window, key opens on cancel; failed completion work in intended differences | Code review round 1 |
| 2026-12-22 | D5: pending also during the sync delay without a tap | PR review (code) |
| 2026-12-22 | D3: reason for the tap-time check; D5: note for #960 on reading pending lazily | PR review (code, performance) |
