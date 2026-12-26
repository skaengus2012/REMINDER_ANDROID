# Requirements Analysis: [Task] Port selection mode transition animation (#957)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/957
- Parent issue: #932 (task list item 11, ★)
- Depends on: #955 (selection mode layout, Draft PR #1031); stacked on #966 (link card, Draft PR #1032)
- Related: #805 (selection mode colors), #803 (selection mode bottom bar icons)
- Labels: none
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body as of 2026-12-22; decisions comments of
  #1031 and #1032; View code on `feature/issue966` (`ContentSelectionAnimDelegate`, `ContentViewHolder`,
  `layout_schedule_adapter_item_content.xml`)

## Background and Problem
#955 placed every selection mode element of the Compose Content row from one fraction (0 normal, 1 selection mode),
but the fraction jumps between 0 and 1. The View row animates the change for 250 ms: the complete button slides
towards the end under a mask and fades out, the selection button slides in from the start, the drag handle slides in
from the end, and the link card narrows or widens while its texts stay at the target width. #932 names this
transition a top priority that must look the same as the View list.

## Goals
Entering and leaving selection mode animates each visible Compose Content row as the View row does, rows drawn for
the first time show the final state, and the motion is the same in RTL.

## Scope
### In Scope
- The 250 ms FastOutSlowIn transition of the selection fraction, per row.
- The mask over the complete button (`view_complete_overlay`).
- Link card width animation with the link texts fixed at the target width (#966 opened the parameter).
- First drawn rows (first composition, scrolled in, rotation) at the final state.
- RTL.
- The drag mirror (#956) showing the same state as its row.
- #805 and #803 as separate commits after the baseline matches (see Open Questions).
### Out of Scope
- The static selection layout and the title width (#955: the title width changes at once).
- Handle drag (#958), drag-to-select (#959), toolbar and bottom app bar transitions (already Compose).
- Other rows moving when a title wraps differently (Compose `animateItem`, D15; noted in #1031).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | A change of selection mode animates the row's selection fraction for 250 ms with FastOutSlowIn; every element moves and fades linearly with the fraction, as the View's `AnimatorSet`. | Body; View (`ContentSelectionAnimDelegate`) |
| FR-2 | A change during the transition starts a new 250 ms transition from the current fraction (the View's `ValueAnimator.ofFloat(current, target)`). | View |
| FR-3 | The complete button moves 39 dp towards the end and fades out; the part past the data start (57 dp) is hidden, as under the View's `view_complete_overlay` (57 to 96 dp, top to the line). | Body; View layout |
| FR-4 | The selection button slides in from outside the row start and the drag handle from outside the row end, fading in. | Body; View |
| FR-5 | Only the link card width animates; the title, note and detail width changes at once. | Body; Parent (spec corrections) |
| FR-6 | During the transition the link title and url keep the width for the target card width, so they are not measured again every frame. | Body; View (`setupFixedLayoutWidthDuringAnimation`) |
| FR-7 | A row drawn for the first time (first composition, scrolled in, recreated) shows the final state without animation; so does a row composed but not shown at the change (prefetched). | Body; View (`isFirstAnimate`, not attached) |
| FR-8 | The transition mirrors in RTL. | Body |
| FR-9 | The drag mirror shows the same selection state as its row, also during a transition. | Parent (D26) |
| FR-10 | Input and accessibility follow selection mode at once, not the fraction (as #955 and the View's `isEnabled`). | #955; View |

## Non-Functional Requirements
| ID | Category | Requirement | Measure |
|----|----------|-------------|---------|
| NFR-1 | Parity | The transition matches the View baseline per D12: at 10x `animator_duration_scale`, start and end frames, travel within ±1 dp, timing within ±1 frame. | Device recording |
| NFR-2 | Performance | The fraction is read only in layout and drawing, so the row does not recompose every frame; debug frame stats are recorded for reference (D25). | Code review; `dumpsys gfxinfo` |
| NFR-3 | Testability | New rules are pure Kotlin with unit tests. | Tests in `core:component:schedulelist` |
| NFR-4 | Visibility | Everything new stays `internal` or `private`. | Code review |
| NFR-5 | Clock | No `SystemClock`, `Clock` or time values in the code; the transition uses the Compose animation API. | Code review |

## Constraints
- No Android SDK in the authoring environment: pure logic runs in a JVM harness; the full build and tests run in CI.
- No Compose UI tests (D13); device checks run from the user's laptop.
- #958 works on the drag code at the same time on `feature/issue955`; this issue does not change the drag code.

## Dependencies
- #955 selection geometry; #966 link card text width parameter; #956 drag mirror.

## Risks
| Risk | Impact | Mitigation |
|------|--------|------------|
| A row composed during the transition (scrolled in) starts in the middle | Looks unlike the View | The fraction state starts at its target; Lazy item reuse resets it |
| The texts in the card are measured every frame | Jank (the reason the View locks them) | The card gets the target width, so its text constraints do not change during the transition |
| Compose FastOutSlowIn and the View interpolator differ slightly | Frame timing | Both are the cubic (0.4, 0, 0.2, 1); compared on the 10x recording |

## Acceptance Criteria
- [ ] Entering and leaving selection mode animates for 250 ms like the View row, in LTR and RTL.
- [ ] The complete button never shows past the data start.
- [ ] Rows scrolled in during or after the transition show the final state.
- [ ] Link texts keep the target width during the transition.
- [ ] The 10x recordings match the View baseline per D12.

## Open Questions
- #805 has no concrete colors, and #803 (merged) already set the selected mark to `point_1` for every list theme by
  the user's decision. #803 is already in the branch. What #805 changes is left to the user; see the plan (D8).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Issue, #932, View code |
| 2026-12-22 | FR-7 covers rows composed but not shown | Code review round 2 |
