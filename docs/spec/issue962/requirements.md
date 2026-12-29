# Requirements Analysis: [Task] Port timing and tag editing field (#962)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/962
- Parent issue: #932 (task list item 16, decisions D4, D5, D6, D23, D26, interaction contract)
- Depends on: #949 (spike, decision: the field stays View), #961 (row focus group and editing)
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #949 results comment and `docs/spec/issue949/plan.md`
  ("Decision for #962"); the View code on `epic/issue932` (`ScheduleDetailsEditText`, `TagsStyles`,
  `ContentViewHolder`, `layout_schedule_adapter_item_content.xml`); the Compose list on `feature/issue961`

## Background and Problem
The View row edits its detail line (timing prefix and tags) in `ScheduleDetailsEditText`: the prefix cannot be
edited, selected or tapped, a partly deleted tag comes back selected, typing over a tag replaces it (#556), a space
confirms typed tags, and a selection inside a tag grows to the tag after 500 ms. The Compose list (#954, #964) shows
the detail read-only, takes no focus there and saves the schedule's own tag names.

#949 tried the field in Compose on the device and found Korean composition failures (C3, C12), so by its OQ-3 rule the
whole field stays a View (`ScheduleDetailsEditText` in `AndroidView`).

## Goals
Editing the detail of a Compose Content row behaves as the View list's does, inside the row's focus group, and the
#932 contract "detail focused: swipe and drag cannot start" holds.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | The detail field of a Compose Content row is the View list's `ScheduleDetailsEditText` in an `AndroidView`, with every protection #949 checked (prefix not editable, selectable or tappable, partial tag deletion, typing over a tag, space confirms, adjacent tags, 500 ms tag-bounds expansion, haptics). | Body; #949 decision |
| FR-2 | Not focusable when the schedule has no tags (touch, D-pad, TalkBack). | Body; `setInputAvailable` |
| FR-3 | IME action Done; Enter is the Done action (raw input type without multi-line). | Body; layout XML, `ContentViewHolder` |
| FR-4 | Read-only and editing look the same: switching changes row height and baseline by 0 px. | Body |
| FR-5 | While the detail has focus, swipe, long-press drag and handle drag cannot start. | Body; #932 contract |
| FR-6 | The field joins the row's focus group: moving between title, note and detail is not a focus loss; the info button, note and toolbar Done behave as for title and note (#961). | Body; #961 |
| FR-7 | The save 100 ms after the row loses focus sends the field's current tag names (`getCurrentTagTexts`). | `ContentViewHolder` |
| FR-8 | Fields are disabled in selection mode, while the row is dragged or swiped, and in the mirror; a press that could become a long-press drag keeps the field from taking focus (#950 C4). The mirror shows the typed detail. | #932 contract; #961; D26 |
| FR-9 | External values: a changed prefix (completion, `entryAt`, time zone, timing) replaces only the prefix while the row is edited and keeps the typed rest; otherwise prefix and tags are replaced. Colours come from the Compose theme. | `ScheduleDetailsEditText`; #961 D6; D5 |

## Non-Functional Requirements
| ID | Requirement |
|----|-------------|
| NFR-1 | The detail text keeps coming from the #964 background build; no formatting on the main thread. |
| NFR-2 | The View list keeps its behaviour (the shared View class only gains optional hooks). |
| NFR-3 | Rules are plain functions with JVM tests; View behaviour is checked on the device. |

## Out of Scope
- Fixing the View defects #949 found (`##` after a space, Korean over a tag, the second backspace): separate bug issues.
- #951 golden vectors for `getCurrentTagTexts`: #951 is open; the field reuses the View parser, so the vectors apply
  to both lists when they exist.
- Forms (#963), link card (#966).

## Open Questions
None. Decisions are recorded in `plan.md` (autonomous mode, reviewed by a separate model).

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Body, #949, #961, #964, #932 |
