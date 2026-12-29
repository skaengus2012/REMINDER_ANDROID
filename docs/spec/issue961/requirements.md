# Requirements Analysis: [Task] Port inline title and note editing (#961)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/961
- Parent issue: #932 (task list item 15, decisions D6, D22, D24, D26, interaction contract, pointer ownership table)
- Depends on: #954, #950, #956, #960
- Followed by: #962 (detail field), #963 (forms, reuses the row focus group)
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body and comments; #950 results and Field
  decision; the View code on `epic/issue932` (`ContentViewHolder`, `FlowExt`, `ScheduleListFragment` 457-512,
  `layout_schedule_adapter_item_content.xml`); the Compose list on `feature/issue960`

## Background and Problem
A View list row edits its title and note in place: a tap focuses the field, the info button shows, the note field
appears, and the edit is saved 100 ms after the row loses focus. The Compose list (#953-#960) shows the fields
read-only and disabled, so nothing can be edited there.

## Goals
Editing a Compose Content row behaves as the View list's does, apart from the decided differences, and the #932
interaction contract holds with real focus and range selections.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | Title and note are always `BasicTextField` (#950 Field), read-only while the row is not focused. One focus group per row; the detail field is inside it but cannot take focus until #962. The group is reusable by #963. | Body; #950 |
| FR-2 | Fields are enabled per the contract: disabled in selection mode, while the row is dragged or swiped, and in the drag mirror. Disabling a focused field ends editing (and saves). | Body; #932 contract |
| FR-3 | Title: wraps, IME action Next, Enter (soft or hardware) moves to the note. Note: Enter inserts a line break. Pasted line breaks in the title become spaces; in the note they stay. | Body; layout XML; #932 spec corrections |
| FR-4 | Save 100 ms after the row loses focus completely (title to note is not a loss), unless focused again: `SimpleEdit(id, trimmed title, trimmed note or null, tag names)`, even if unchanged. A blank title is not emitted and the latest title from the list comes back. | Body; `ContentViewHolder`, `FlowExt`; D6 |
| FR-5 | The info button (label "Information", the touchable size `schedule_checkbox_touchable_size`, 52 dp in the app, theme point tint, not clickable) shows only while the row is focused; the cursor shows only in the focused field. | Body; D24 |
| FR-6 | External values: the same text keeps value and selection; a changed note puts the cursor at the end; while the row is edited (focused or its save pending) typed text is kept. | Body; D6 |
| FR-7 | The note shows when it has text or the row is focused; hiding waits 100 ms (not on the first value). | Body; `collectWithHiddenDebounce` |
| FR-8 | Focus scrolls the row minimally so it is fully visible, also after the keyboard has opened (#950 C7). | Body; #950 |
| FR-9 | Keyboard: stays up when focus moves between fields or rows and while the edited row is scrolled out; goes down when no field is focused. The toolbar Done button shows while a row is focused and hides 100 ms after. | Body; `ScheduleListFragment`; #950 C6, C10, C11 |
| FR-10 | Editing goes on when the row scrolls out (D22). Leaving the list while editing (system back after the keyboard is down, rotation, list hidden) saves at once. | Body; D22 |
| FR-11 | Contract: a range selection in title or note blocks swipe and drag (long press and handle); a cursor only does not; the mirror shows the typed text. A long press on another row never takes focus from the edited row (#950 C4). | Body; #932; #950 |
| FR-12 | New non-composable logic is `internal`, in `...schedulelist.content`, without clock values; tests with `runTest`. Colours from `PlaneatTheme`. | User 2026-12-22; #953 |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | Typing recomposes only the edited row; other rows are not recomposed by focus or text changes. | #954 D6 |
| NFR-2 | Unit tests for the rules and the controller. | AGENTS.md (TDD) |
| NFR-3 | Device checks (J2-J4, G1, M1-M3, N1 of the parity checklist and the contract rows). | D11, D13 |

## Acceptance Criteria
- [ ] Title and note can be edited; leaving the row saves once, trimmed; a blank title comes back.
- [ ] Next moves from title to note with the keyboard up; the note takes line breaks.
- [ ] Info button, note field and toolbar Done follow the focus as in the View.
- [ ] The focused row ends up fully above the keyboard.
- [ ] Range selection blocks drag and swipe; cursor only does not; the mirror shows typed text.
- [ ] J2, J3 and J4 pass on the Compose list.
- [ ] The View list is unchanged.

## Out of Scope
- Detail (timing and tag) editing (#962), forms (#963), link card (#966).

## Open Questions
- None; choices are in `plan.md` and the PR decisions comment.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Body, #932, #950, View code |
| 2026-12-26 | FR-5: the info button takes the app's touchable size (52 dp), and the fields take their text direction from the content, from the #954 device check | #1027 device check |
