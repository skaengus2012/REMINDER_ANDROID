# Requirements Analysis: [Task] Port footer form and inline form (#963)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/963
- Parent issue: #932 (task list item 17, decisions D6, D12, D17, D22, D23, D24, intended differences)
- Depends on: #961 (row focus group, focus scroll, keyboard and toolbar Done)
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); the View code on `feature/issue962`
  (`FormViewHolderDelegate`, `FooterFormViewHolder`, `FormViewHolder`, `FormInputFocus`, `FlowExt`,
  `layout_schedule_adapter_item_form.xml`, `layout_schedule_adapter_item_footer_form.xml`,
  `ScheduleListFragment` focus handling); the Compose list on `feature/issue962`

## Background and Problem
The Compose list draws the footer add form (`ScheduleListItem.FooterForm`, used by the All screen) and the inline
form (`ScheduleListItem.Form`, kept for other screens, D17) as empty space, and its `ScheduleListLazyContent` has no
`onSimpleAdd`. Plans can only be added with the View list.

## Goals
The footer form and the inline form look and add plans as the View list's forms do, and share the #961 focus group
behaviour (minimal focus scroll, keyboard, toolbar Done).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | Static form: a dashed circle (not in accessibility) in the complete button's place, title and note starting at `schedule_data_start`, a bottom line Type1 (from the text start), Type2 (full width) or None. Title `content_1`, note `content_2`, note hint `content_2_hint`. | Body; form layout |
| FR-2 | The info button ("Information", `schedule_checkbox_touchable_size`) shows only while the form has focus; it is not clickable (D24). | Body; `FormViewHolderDelegate` |
| FR-3 | Title: IME Next moves to the note (Enter is Next); note: line breaks allowed. | Body; layout, `init()` |
| FR-4 | Focusing the note fills a blank title with "New plan". | Body; `FormViewHolderDelegate` |
| FR-5 | 100 ms after the form loses focus (focus back in that time cancels): a non-blank title (not trimmed) and the note (`orEmpty`, not trimmed) are sent as `SimpleAdd(headerKey = null, ...)` and both fields are cleared; a blank title sends nothing and leaves the fields. A new bind clears the fields. | Body; `focusLostCompletelyChanges` |
| FR-6 | The note shows with text or while the form has focus; hiding waits 100 ms after the first value. The footer has a 50 dp bottom space while focused, with the same wait. | Body; `registerEditNoteVisibility`, `FooterFormViewHolder` |
| FR-7 | Minimal focus scroll, keyboard hide and toolbar Done are the #961 focus group's. | Body; `ScheduleListFragment` |
| FR-8 | A form being edited keeps editing when scrolled out (D22). | Body; D22 |
| FR-9 | The inline `Form` is verified with a debug dummy list (D17). | Body; D17 |
| FR-10 | `ScheduleListContent`'s `onSimpleAdd` reaches the Compose list. | `ScheduleListContent` |

## Non-Functional Requirements
| ID | Requirement |
|----|-------------|
| NFR-1 | Colours from `PlaneatTheme`; sizes from the same dimension resources as the View layout. |
| NFR-2 | Rules are plain functions and the shared edit controller, with JVM tests; looks and gestures are checked on a device. |
| NFR-3 | The Maestro ids of the form (`layout_form`, `view_bottomPadding`, `edittext_title`, `edittext_note`, `button_info`, `view_line1`, `view_line2`, `image_completeDeco`) are kept as test tags. |

## Out of Scope
- `headerKey` and `newScheduleSource` (both TODO in the View).
- The Content row's touchable size (it uses 50 dp while the app resources give 52 dp); reported to #932.

## Open Questions
None. Decisions are recorded in `plan.md` (autonomous mode, reviewed by a separate model).

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Body, View code, #932 |
