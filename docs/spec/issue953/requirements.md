# Requirements Analysis: [Task] Add LazyColumn ScheduleList skeleton with debug toggle (#953)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/953
- Parent issue: #932 (task list item 7)
- Depends on: #952 (shared sync and event rules, Draft PR #1025)
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body and comments as of 2026-12-22

## Background and Problem
The schedule list is still a `RecyclerView` in a `Fragment`, hosted by `AndroidFragment` inside the Composable
`ScheduleListContent(...)`. #932 replaces it with a `LazyColumn` step by step, side by side with the View list, so the
two can be compared on the device (D7, D8, D11, D12). This issue builds the first skeleton of the Compose list: the
switch between the two implementations, the wrapper layout, the non-schedule rows, the list-level behaviour (hidden
while absent, undo replay, toolbar and bottom app bar values, rotation) and the scrollbar. The schedule row itself is
only a temporary title row; its layout is #954.

## Goals
A debug build can show either list behind the unchanged public `ScheduleListContent(...)` API, and the Compose list
already behaves like the View list at the list level, so #954 onward only add row content.

## Scope
### In Scope
- `ScheduleListImplementation` and `LocalScheduleListImplementation` in the schedulelist library; the debug app's
  toggle; release fixed to View.
- The wrapper (insets, paddings) applied once, outside the implementation branch.
- The `LazyColumn` list with item keys and `animateItem`.
- Headline, HeadlinePadding, BottomAppbarPadding and ClearableCompletedSubHeadline rows; temporary rows for
  Content, GroupHeader and SubGroupHeader; temporary empty rows for Form and FooterForm.
- Hidden while `Absent`, undo replay, toolbar title and background alpha, bottom app bar alpha, rotation and late
  data scroll restore.
- The vertical scrollbar.
- Using the #952 shared sync class for completion and selection, so later rows only call it.
- A table of item-local state lifetimes for the rows that #954 to #967 add.
### Out of Scope
- The schedule row layout (#954), selection mode (#955, #957), drag (#956, #958, #959), swipe (#960), editing
  (#961 to #963), group header layout and sticky headers (#967), forms (#963), link card (#966).
- Baseline comparison against the View list (#954 and #968).
- Switching the default to Compose (#968) and removing the View list (#969).
- A fast scroller (follow-up outside #932).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | The library has `ScheduleListImplementation` (`View`, `Compose`) and `LocalScheduleListImplementation` (default `View`). `ScheduleListContent(...)` shows the implementation it provides; its public parameters do not change. | Body; Parent (Strategy, D8) |
| FR-2 | The two implementations are mutually exclusive: the branch is wrapped in `key(implementation)`, so switching never keeps state of the other one. | Body |
| FR-3 | The debug app provides the implementation from SharedPreferences, set by an intent extra; a changed value is saved and applied with `recreate()`. The release app always uses `View`. | Body; Parent (D8) |
| FR-4 | Wrapper insets and paddings (display cutout start/end, IME, navigation bars when `listBottomScrollPadding` is 0) are applied once, outside the implementation branch. The Compose list uses `listBottomScrollPadding` as its bottom `contentPadding`. | Body |
| FR-5 | Item keys: Content by schedule id; GroupHeader and SubGroupHeader by type, title and index; the other rows by type. Keys never repeat within one list, even for a repeated schedule id (unit test). Each row type is its own `contentType`. | Body |
| FR-6 | Headline: `TitleXlarge`, colour from the theme (point 1 to 3), `horizontal_padding_medium` on both sides, start aligned. HeadlinePadding is 15 dp high; BottomAppbarPadding is `BottomAppbarDefaults.Height` high. | Body; View code |
| FR-7 | ClearableCompletedSubHeadline is the same composable as in the View list: disabled with point1 alpha 0.5 when the count is 0, pressed colour, throttled click, 1 dp divider with alpha 0.5, same paddings. A click calls `onCompletedSchedulesCleanupRequested`. | Body; View code |
| FR-8 | Content is a temporary row that shows only the title. GroupHeader and SubGroupHeader show only their title until #967; Form and FooterForm are empty until #963. | Body; Parent (sub-issues) |
| FR-9 | Every row uses Compose's default `animateItem`. | Body; Parent (D15) |
| FR-10 | The list is not shown while the adaptation is `Absent`. | Body; View code |
| FR-11 | An adaptation whose `replayStamp` is greater than 0 is applied 500 ms late, and after it is applied the first visible index and offset from before the update are restored in the same frame. A newer adaptation during the wait replaces it. The delay is skipped when nothing is shown yet. | Body; View code |
| FR-12 | Toolbar: the title is visible when the list has items and the first visible index is greater than 0; the background alpha is 0 at index 0, the scrolled fraction of the HeadlinePadding row at index 1, and 1 after that. | Body; View code |
| FR-13 | Bottom app bar background alpha is 1 when the list can scroll further down, 0 when it cannot or the list is empty, and unknown (no change) before the first layout. The first known value is set at once; later changes animate over 300 ms from the current value. | Body; View code |
| FR-14 | The first visible index and offset are the same before and after a rotation, also when the data arrives after the list is recreated. | Body |
| FR-15 | A table lists, for each kind of item-local state that #954 to #967 add, whether it uses `remember` or `rememberSaveable`. | Body |
| FR-16 | A custom-drawn vertical scrollbar in `bg_line_1`, shown while scrolling and faded out afterwards, with the thumb size and position computed like the View list's scrollbar. No thumb when the content fits. | Body; Parent (D14) |
| FR-17 | The Compose list uses the #952 `ScheduleListUserInteractionSync`: it feeds the completion and selection syncs from the items and forwards completion and selection updates to their consumers with the same rules as the View list. | Parent (Strategy); #952 |
| FR-18 | New logic that is not a composable lives in `com.nlab.reminder.core.component.schedulelist.content` and is `internal`. The only new public API is `ScheduleListImplementation` and `LocalScheduleListImplementation`. | #952 FR-8, FR-10 |
| FR-19 | No code handles a clock (`SystemClock`, `Clock`, time values): waiting uses coroutine `delay` and animation specs, ordering uses sequences. | User (2026-12-22) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | Unit tests for the new logic run on virtual time (`runTest`). | #952; User |
| NFR-2 | The View list is unchanged and stays the default, so the #948 Maestro baseline still passes. | Parent (Strategy) |
| NFR-3 | No Compose UI tests; device checks use Maestro and adb (D13). | Parent (D13) |

## Acceptance Criteria
- [ ] A debug build switches between the lists with the intent extra and `recreate()`; a release build always shows View.
- [ ] The wrapper modifiers appear once in `ScheduleListContent`, outside `key(implementation)`.
- [ ] A unit test shows that keys do not repeat, including repeated group titles.
- [ ] Headline, paddings and ClearableCompleted rows render with the listed tokens; Content shows the title.
- [ ] Unit tests cover the replay delay, toolbar values, bottom app bar target values, scrollbar geometry and
      scrollbar visibility.
- [ ] Rotation keeps the first visible index and offset (device check).
- [ ] Scrollbar shows while scrolling and fades afterwards (device check).

## Dependencies and Impact
- `ScheduleListContent.kt` (wrapper and branch), `ClearableCompletedSubHeadlineViewHolder.kt` (shared composable),
  new files in `ui/content/compose` and `content`, `MainActivity` plus new debug and release source files in `app`.
- `core:component:schedulelist` gains `androidx-lifecycle-runtime-compose` for `LocalLifecycleOwner`.
- Stacked on #952 (PR #1025): uses `ScheduleListUserInteractionSync` and `SyncableState`.

## Conflicts and Notes
- The View list delays even the first display by 500 ms when the first adaptation already carries a replay stamp
  (for example after a rotation right after an undo). The Compose list skips the delay when nothing is shown yet,
  because there is nothing to revert (intended difference, D6).
- The View list restores only the index after a replay; the Compose list restores the offset too (intended difference).
- The View scrollbar is drawn by the platform; the Compose one replicates RecyclerView's smooth scrollbar formula
  and the platform fade (300 ms delay, 250 ms fade). Exact pixels are checked on the device with #954 (D12).

## Open Questions
None. Decisions were made without stopping (user, 2026-12-22) and are recorded in `plan.md` and the PR comment.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Issue body, #932, View code |
| 2026-12-22 | FR-5 content type and repeated ids, FR-11 offset restore and first display, after a design review (opus) | Review |
