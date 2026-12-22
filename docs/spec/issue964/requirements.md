# Requirements Analysis: [Task] Precompute timing and tag text with AnnotatedString (#964)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/964
- Parent issue: #932 (task list item 18, decision D5)
- Depends on: #954 (Content row, Draft PR #1027)
- Related: #804 (tag colours, closed)
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body; the #954 decisions comment on PR #1027

## Background and Problem
The View list keeps the detail line (timing and tags) as `Spanned` text in identity caches
(`ScheduleTimingDisplayFormatter`, `TagsDisplayFormatter`). In a `LazyColumn`, `remember` is reset when a row
scrolls back in, so formatting in composition would be slower than the View list (D5). Until now the Compose row from
#954 shows the detail as plain text formatted in composition, without the overdue red, the repeat symbol style or the
tag style.

## Goals
The Compose row shows the detail line styled as the View does, from text built off the main thread, and only colours
are applied while drawing.

## Scope
### In Scope
- Timing text as `AnnotatedString`: the overdue red, the repeat symbol (bold, with the View's baseline shift).
- Tag text as `AnnotatedString`: bold, in the tag colour.
- Building both on a background thread for the Compose list only, with a cache that is refreshed when `entryAt`, the
  time zone, the format patterns (formatter) or the completion state change.
- Colours applied at render time from `PlaneatTheme.colors`.
- #804 tag colours on the Compose list.
### Out of Scope
- The View list and its formatters (they stay as they are).
- Editing the detail field (#962), the completion toggle (#965).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | The timing text is written as in the View: date text, a space, then for a repeat a space, `↩`, a space, the repeat text and two spaces. With an empty date text only the repeat part is written. | Body; View `ScheduleTimingDisplayFormatter` |
| FR-2 | When the schedule is not completed and its trigger is before `entryAt` (a date-only timing: before the date of `entryAt`), the whole timing text is `red1`. A completed schedule is never red. | Body; View formatter |
| FR-3 | The repeat symbol `↩` is bold and shifted by `schedule_repeat_symbol_baseline_adjust` (−0.5 sp, rounded to pixels as the View does), converted to a Compose `BaselineShift`. | Body; View `RepeatSymbolBaselineShiftSpan` |
| FR-4 | Each tag is written as `#name` followed by a space, after the timing text; the tag name is bold and drawn in `point1Sub`, also on completed rows (the View's `TagStyleSpan`). | Body; View `TagsDisplayFormatter` |
| FR-5 | The text (FR-1 to FR-4 without colours) is built off the main thread, for the Compose list only, and reaches the rows together with the items it belongs to. | Body; Parent (D5) |
| FR-6 | Built texts are cached; a cached text is used again while the timing and tags of its schedule and the environment (`entryAt`, time zone, format patterns) are unchanged, and the cache holds only the schedules of the current list. | Body |
| FR-7 | A change of `entryAt`, time zone, format patterns or completion state updates the shown text. | Body |
| FR-8 | Colours (`red1`, `point1Sub`) are applied at render time from `PlaneatTheme.colors`; a theme change needs no new build. | Body; Parent (D5) |
| FR-9 | Tag colours follow #804 (`point1Sub`: `#4FC498` light, `#60B190` dark). | Body; #804 |
| FR-10 | New logic that is not a composable lives in `...schedulelist.content` and is `internal`. The one exception is the part that needs Android `Resources` (the factory that formats dates and repeats), which stays in `ui/content/compose`. | #953 FR-18, #954 FR-15 |
| FR-11 | No code reads the current time; `entryAt` comes from the caller. | User (2026-12-22) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | No formatting work in composition for a row whose text is cached; scrolling a row back in only applies colours. | Body; Parent (D5) |
| NFR-2 | Unit tests for every new pure function and for the background operator (runTest, virtual time). | AGENTS.md (TDD) |

## Acceptance Criteria
- [ ] An overdue, not completed schedule shows its timing in `red1` in the Compose list; completed, it does not.
- [ ] A repeating schedule shows a bold `↩` at the View's height.
- [ ] Tags are bold and `point1Sub` in both themes.
- [ ] The text is built off the main thread and the rows never show a missing or stale detail for a new list.
- [ ] The View list is unchanged.

## Dependencies and Impact
- `core:component:schedulelist`: new files in `content` and `ui/content/compose`; `ScheduleListLazyContent.kt`,
  `ScheduleListLazyItem.kt` and the detail field in `ScheduleListContentRow.kt`.
- `TriggerAtFormatPatterns` is now also called off the main thread (KDoc).

## Conflicts and Notes
- #932 intended difference: tag bold affects measurement in Compose (the View applies it only when drawing), so line
  breaks may differ.
- The baseline View list already draws tags with `point_1_sub`, which holds the #804 values, so matching the baseline
  already applies #804.

## Open Questions
- None. Design choices are recorded in `plan.md` and in the PR decisions comment.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Body, #932, PR #1027 |
| 2026-12-22 | FR-10 names the Resources exception | Code review round 1 |
