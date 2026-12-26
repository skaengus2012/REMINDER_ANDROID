# Requirements Analysis: [Task] Port swipe clamp actions (#960)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/960
- Parent issue: #932 (task list item 14, decisions D6, D20, D21, D24, interaction contract)
- Depends on: #954, #956 (and #959 for the gesture order, #965 for `completionPending`)
- Related: #822 (no swipe during completion and delete transitions)
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body and comments; decisions comments on PRs
  #1030, #1033, #1035 and #1036; the View code on `epic/issue932` (`ScheduleListItemTouchCallback`,
  `ContentViewHolder`, `ScheduleListFragment`, `layout_schedule_adapter_item_content_clamp.xml`)

## Background and Problem
A horizontal swipe on a View list row reveals Details and Delete behind it (ItemTouchHelper swipe with a clamp). The
Compose list (#953) has no swipe, so those actions cannot be reached there.

## Goals
A swipe on a Compose Content row behaves as the View list's swipe does, apart from the decided differences, and the
#932 interaction contract holds.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | Offset = offset at swipe start + finger travel / 2, between closed and 1.75 times the clamp width (120 dp). No swipe-to-delete (threshold 2, escape velocity x10). | Body; `ScheduleListItemTouchCallback` |
| FR-2 | No ratchet: moving back shrinks, swiping back closes, a tap still closes. | Body; D20 |
| FR-3 | On release: open when at least half of the clamp shows (DecelerateInterpolator 2.5, 250 ms), else close (AccelerateInterpolator, 250 ms after 100 ms). A swipe goes on from the current offset. | Body; View |
| FR-4 | One open row at a time. Closes on a swipe on another row, a user drag scroll start (not a fling or a scroll from code), a DOWN outside the open clamp, selection mode, a drag start, a change of the schedule; reset when the row leaves and re-enters the screen. | Body; `ScheduleListFragment` 395-441 |
| FR-5 | Buttons: Details 60 dp on `dark_gray1`, white BodySmall; Delete 60 dp on `red1`; they slide in; the backgrounds widen only in the over-pull range (pivot 0). Colours from the injected theme. | Body; layout; user 2026-12-22 |
| FR-6 | No dim (D21). Press feedback as the current View list for now (user 2026-12-22: same behaviour as master/epic/issue601); the pressed colour of D24 is a later design change. | D21, D24, user |
| FR-7 | Details sends `OpenDetail(id, Clamp)`, Delete sends `Delete(id)`, each throttled 500 ms. RTL supported. | Body |
| FR-8 | No swipe start while a completion waits to apply or a delete runs (#822). | Body; #822; #965 |
| FR-9 | Swipe and drag are exclusive; swipe off in selection mode; fields disabled while a row is swiped. The pointer ownership table gets the swipe row. | #932 contract |
| FR-10 | New non-composable logic is `internal`, in `...schedulelist.content`, without clock values; tests with `runTest`. | User 2026-12-22; #953 |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | A moving row neither recomposes nor measures (offset read in layer, layout and draw only). | #954 D6 |
| NFR-2 | Unit tests for the rules and the state. | AGENTS.md (TDD) |
| NFR-3 | Device checks with the D13 gesture scripts. | Body; D13 |

## Acceptance Criteria
- [ ] Swiping opens the clamp at the same points as the View, and Details and Delete work.
- [ ] Swiping back closes it; a tap closes it.
- [ ] Each close trigger of FR-4 works.
- [ ] No swipe during a pending completion or a running delete.
- [ ] The View list is unchanged.

## Open Questions
- None; choices are in `plan.md` and the PR decisions comment.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Body, #932, View code, PR decisions comments |
