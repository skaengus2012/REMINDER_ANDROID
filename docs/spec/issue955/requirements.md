# Requirements Analysis: [Task] Port selection mode layout (#955)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/955
- Parent issue: #932 (task list item 9, ★)
- Depends on: #954 (Content row, Draft PR #1027); stacked on #956 (drag, Draft PR #1030)
- Labels: none
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body and comments as of 2026-12-22; View code on
  `feature/issue956` (`layout_schedule_adapter_item_content.xml`, `ContentViewHolder`,
  `ContentSelectionAnimDelegate`, `ScheduleListSelectionHelper`, `MultiSelectTouchListener`)

## Background and Problem
Selection mode changes the Content row: the complete button gives way to a selection button, a drag handle appears at
the end, the title gets narrower at once and the link card narrower over the transition. The Compose row (#954) has
only the non-selection layout; it receives `selectionMode` but uses it only for the interaction contract.

This issue is the static half. The transition animation is #957, the handle drag #958, drag-to-select #959 and the
link card #966.

## Goals
In selection mode the Compose row shows the same layout as the View row, a press on the selection button selects or
deselects the plan at once, and TalkBack can use the selection button and reach the handle.

## Scope
### In Scope
- The selection mode layout of the Content row: selection button, drag handle, complete button hidden, title (and
  note, detail) end, and the end of the link card area for #966.
- Selection state per row, the local toggle and the `SelectionUpdate` and external sync rules of #952.
- First state in selection mode shown without animation.
- Accessibility labels and state; TalkBack double tap on the selection button; no ripple.
- The drag mirror (#956) showing the selection layout, since it is the same row.
### Out of Scope
- The transition animation, the mask over the complete button, and #805 / #803 (#957).
- Starting a drag from the handle (#958) and drag-to-select (#959).
- Drawing the link card (#966).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | In selection mode the row shows a selection button where the complete button was (50 dp target ending at 57 dp, 20 dp mark), vertically centred between the top of the row and the bottom line. | Body; View layout |
| FR-2 | In selection mode the row shows a drag handle as a 50 dp target at the end of the row, vertically centred in the whole row, drawing `ic_drag_handle` (24 dp) tinted `content_3`. | Body; View layout |
| FR-3 | In selection mode the complete button is not shown and takes no input. | View (`alpha 0`, disabled); Maestro I1 |
| FR-4 | The title, note and detail end 50 dp before the row end in selection mode and 20 dp outside it (the XML `goneMarginEnd`, not 0), changing at once. | Body; Parent (spec corrections, intended differences) |
| FR-5 | The link card area ends 50 dp before the row end in selection mode and 20 dp outside it (#966 draws the card; its width animates in #957). | Body; View (`guideline_extraContentEnd`) |
| FR-6 | The selection mark shows the synced selection of its plan: a `content_3` ring when not selected, `ic_schedule_select_on` tinted `point_1` when selected. | View (`checkbox_schedule_select_selector`) |
| FR-7 | A press on the selection button flips that plan's selection at once (on the press, as the View's `ACTION_DOWN`), and `SelectionUpdate` is emitted only when the selection set changes. | Body; Parent (spec corrections); `MultiSelectTouchListener.setIsActive` |
| FR-8 | Selections from the list items apply as #952 decided: the first one at once, later ones after 300 ms. | Body; Parent (spec corrections); #952 |
| FR-9 | When the row is first shown in selection mode (first composition, scrolled in, rotation), the selection layout shows at once, with no animation. | Body |
| FR-10 | The selection button has the label "Select" (`content_description_select`) and its selected state; a TalkBack double tap flips the selection. | Body; Parent (D26) |
| FR-11 | The drag handle has the label "Dragging" (`content_description_drag`) and can be reached by TalkBack. | Body; Parent (D26) |
| FR-12 | Neither the selection button nor the handle shows a ripple. | Body; Parent (D24) |
| FR-13 | The drag mirror shows the same selection layout and selection state as the row. | Parent (D26); #956 |
| FR-14 | The selection button and the handle carry the View ids as test tags (`button_selection`, `button_dragHandle`) and the Maestro flows I1 and I2 pass on the Compose list. | `maestro/id-contract.md`; flows I1, I2 |

## Non-Functional Requirements
| ID | Category | Requirement | Measure |
|----|----------|-------------|---------|
| NFR-1 | Parity | Static selection layout matches the View list (D12). | ±1 dp horizontal bounds on the reference device; vertical within D23 |
| NFR-2 | Testability | Placement and selection rules are pure Kotlin with unit tests. | Tests in `core:component:schedulelist` |
| NFR-3 | Extensibility | #957 can animate one fraction without changing the measure code; #966 has the card's width and end rules and adds it as one more step below the detail. | Code structure, reviewed |
| NFR-4 | Visibility | Everything new stays `internal` or `private`. | Code review |
| NFR-5 | Clock | No `SystemClock`, `Clock` or time values in the code. | Code review |

## Constraints
- No Android SDK in the authoring environment: pure logic is run in a JVM harness; the full build and tests run in CI.
- No Compose UI tests (D13); device checks run from the user's laptop.

## Dependencies
- #952 `ScheduleListUserInteractionSync` (selection rules), #954 row, #956 drag mirror.

## Risks
| Risk | Impact | Mitigation |
|------|--------|------------|
| Press-to-select also fires when a scroll starts on the button | A plan flips while the user meant to scroll | Same as the View (`ACTION_DOWN`); #959 takes over the gesture from the button |
| Compose reports `selected` as `checked` (isChecked) for any role but a tab | Maestro's `selected:` never matches on the Compose list | A shared flow step reads `selected` on the View list and `checked` on the Compose list; I2 uses it |
| #957 animation needs the hidden elements composed | Rework | Geometry is a function of one fraction; slots appear when their alpha is above 0 |

## Acceptance Criteria
- [ ] Selection mode shows the selection button, the handle and the narrower texts; leaving it restores the 20 dp end.
- [ ] A press on the selection button flips the selection at once, and the toolbar count follows.
- [ ] TalkBack reads the selection button and its state, and a double tap flips it; TalkBack reaches the handle.
- [ ] I1 and I2 pass on the Compose list.

## Open Questions
- None blocking. Decisions taken in autonomous mode are listed in `plan.md` and the PR decisions comment.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Issue, #932, View code |
| 2026-12-22 | NFR-3 reworded after the design review (no empty link card slot) | Review |
| 2026-12-22 | Risk on `selected` corrected after code review round 1 | Code review |
