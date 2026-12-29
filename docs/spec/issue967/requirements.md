# Requirements Analysis: [Task] Port group headers and sticky header (#967)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/967
- Parent issue: #932 (task list item 21)
- Depends on: #953 (LazyColumn skeleton, Draft PR #1026, stacked on #952 / PR #1025)
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body and comments as of 2026-12-22

## Background and Problem
The View list draws `GroupHeader` and `SubGroupHeader` rows and keeps the header of the first visible row pinned at the
top (`StickyHeaderHelper` in `core:androidx:recyclerview`). The next header pushes the pinned one up. The All screen
does not create header rows today, but other screens will (#932 D3). The Compose list from #953 shows only a
temporary title for these rows and has no sticky header.

## Goals
The Compose list draws both header rows and the sticky header like the View list, and a debug build can show the same
list with headers in both implementations, so the two can be recorded and compared on the device (#932 D7, D12).

## Scope
### In Scope
- `GroupHeader` and `SubGroupHeader` rows in the Compose list.
- The sticky header in the Compose list: which header, the push-up, blocking taps on rows under it, rotation.
- A debug dummy list with headers for both implementations, chosen by a launch argument.
- A Maestro flow that drives the dummy list for the View baseline and the Compose run.
### Out of Scope
- Sticky header updates while a row is dragged (the View FIXME, #956).
- Bringing a focused text field below the sticky header (#961).
- Any screen that creates header rows.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | GroupHeader: background `bg_2`, `horizontal_padding_medium` start and end, 5 dp top and bottom; title `titleLarge` in `content1` with 2 dp below it; subtitle `bodyLarge` in `content2`. | Body; View layout |
| FR-2 | SubGroupHeader: background `bg_2`, same paddings, title `bodyLarge` in `content2`. | Body; View layout |
| FR-3 | A `CharSequence` title or subtitle is shown as is when it is an `AnnotatedString`, otherwise as plain text. | View code (`bindText`) |
| FR-4 | The sticky header is the last header row at or before the first visible row, also when that row is only partly visible or is the header itself. With no header before it, no sticky header is shown. | Body; View code |
| FR-5 | When the next header row after the sticky one is visible and its top is above the sticky header's bottom, the sticky header moves up by the difference (push-up). Otherwise it sits at the top. | Body; Parent (D3) |
| FR-6 | Taps and long presses on the sticky header do not reach the rows under it, so no row under it is clicked or focused. A vertical drag that starts on it still scrolls and flings the list. | Body |
| FR-7 | After a rotation the same header is pinned at the same place. | Body |
| FR-8 | A debug build can turn on a dummy list with headers through a launch argument; it applies to both implementations in the same way. A release build never does. | Body; Parent (D17) |
| FR-9 | The dummy list keeps the real plan rows, so taps and edits on them act on real plans. | Design review |
| FR-10 | New non-composable logic is `internal` in `...schedulelist.content` and unit tested. | #953 FR-18; User |
| FR-11 | No code handles a clock (`SystemClock`, `Clock`, time values). | User (2026-12-22) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | The View list is unchanged when the dummy list is off. | Parent (Strategy) |
| NFR-2 | No Compose UI tests; the device check uses Maestro, adb and screen recordings (D13). | Parent (D13) |
| NFR-3 | Scrolling does not recompose the sticky header; it recomposes only when the pinned header changes. | Design review |

## Acceptance Criteria
- [ ] Unit tests cover the sticky header choice and push-up, and the dummy list.
- [ ] The Compose list draws both header rows with the listed tokens.
- [ ] A debug build turns the dummy list on with the launch argument, in both implementations.
- [ ] View baseline and Compose run recorded with the dummy list and compared per D12 (device check).
- [ ] A tap on the sticky header does nothing in the Compose list (device check).

## Conflicts and Notes
- In the View list the sticky header is not clickable, so a tap on it reaches the row underneath. The Compose list
  blocks it, as the issue asks (intended difference).
- Header text uses `PlaneatTypography` without font padding, so a header row may be a few dp shorter than in the View
  list; #932 D23 excludes vertical text metrics from the comparison.
- Until #954 the Compose plan rows are temporary title rows, so the push-up is compared where a header meets a header.

## Open Questions
None. Decisions were made without stopping (user, 2026-12-22) and are recorded in `plan.md` and the PR comment.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft, after a design review (opus) | Issue body, #932, View code |
