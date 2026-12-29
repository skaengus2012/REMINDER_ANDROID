# Requirements Analysis: [Task] Port completion toggle (#965)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/965
- Parent issue: #932 (task list item 19, interaction contract)
- Depends on: #964 (detail texts, Draft PR #1029)
- Related: #822 (swipe blocked during completion and delete transitions), #955 (Maestro `wait_row_button_state.yaml`)
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body; the decisions comments on PRs #1025, #1027,
  #1029 and #1031

## Background and Problem
The Compose Content row from #954 draws the complete button but ignores taps (#954 D2 moved the click here). The View
row throttles taps on `button_complete` by 500 ms and sends `CompletionUpdate(id, targetCompleted = !isSelected)` to
the shared `ScheduleListUserInteractionSync`, which shows the new value at once and applies later external values
300 ms late (`SyncableState`, #952). The row's text tones and the styled detail line (#964) already follow the synced
completion state, so the visible part of the immediate update only needs the tap to reach the sync.

## Goals
Tapping the complete button of a Compose Content row toggles the completion as the View row does, and the row reports
when its completion is waiting to apply, for the #932 interaction contract.

## Scope
### In Scope
- Tap on the complete button: 500 ms throttle, local update through `ScheduleListUserInteractionSync`.
- Disabled in selection mode, without a change of look.
- `completionPending` of `ScheduleListContentConditions` (feeds "swipe cannot start", used by #960).
- Maestro B1 reading the button state on both lists.
### Out of Scope
- The View list (unchanged).
- Swipe itself (#960), delete animation (#822 part for deletes), selection mode layout (#955).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | A tap on the complete button sends `CompletionUpdate(id, targetCompleted = !shown completion)` to the list's `ScheduleListUserInteractionSync`, which forwards it to `onCompletionUpdated` under the existing rules. | Body; View `ContentViewHolder` |
| FR-2 | Taps on the same row within 500 ms of a passed tap are dropped; taps on other rows are not affected. | Body; View `throttleClicks()` per row |
| FR-3 | The row shows the new completion at once: title, note and detail in `content_3`, the overdue red removed from the detail line, the checked circle. A later external value applies 300 ms late. A tap before the list's first completion sync shows once the saved value comes back (#952: the first sync replaces a local value). | Body; #952; #954; #964 |
| FR-4 | In selection mode the tap does nothing and the button looks the same. | Body; #932 contract; View `isEnabled` |
| FR-5 | A TalkBack activation follows the same path (throttle, selection mode). | #932 D26; View `performClick` |
| FR-6 | `completionPending` is true while the shown completion differs from the saved `isComplete` of the schedule. | #932 contract; #822 |
| FR-7 | No ripple or pressed look (D24). | #932 D24 |
| FR-8 | New logic that is not a composable lives in `...schedulelist.content` and is `internal`. | #953 FR-18 |
| FR-9 | No code reads the current time; waiting uses `delay`. | User (2026-12-22) |
| FR-10 | Maestro B1 reads the complete button state through `flows/common/wait_row_button_state.yaml` (the same file as #955), so it runs on both lists. | PR #1031 decisions comment |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | A toggle recomposes only the toggled row. | #954 D6 |
| NFR-2 | Unit tests for the new logic with `runTest` virtual time. | AGENTS.md (TDD) |
| NFR-3 | Minimal changes to `ScheduleListContentRow.kt`, which sibling branches rewrote. | Coordinator note |

## Acceptance Criteria
- [ ] Tapping the button on the Compose list toggles the plan, and the row changes at once.
- [ ] Two taps within 500 ms on one row toggle once.
- [ ] In selection mode the tap does nothing.
- [ ] Maestro B1 passes on both lists.
- [ ] The View list is unchanged.

## Dependencies and Impact
- `core:component:schedulelist`: a new file in `content`; `ScheduleListLazyContent.kt`, `ScheduleListLazyItem.kt` and
  the complete button in `ScheduleListContentRow.kt`.
- `maestro/`: B1, a new common flow, README.

## Conflicts and Notes
- The View list has no "completion pending blocks swipe" rule; this is #822, listed in #932 as an intended difference.
- `maestro/id-contract.md` is left as is here; #955's text already says B1 moves to the common flow with #965.

## Open Questions
- None. Design choices are recorded in `plan.md` and in the PR decisions comment.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Body, #932, PRs #1025, #1027, #1029, #1031 |
| 2026-12-22 | FR-3 notes a tap before the first completion sync | Code review round 1 |
