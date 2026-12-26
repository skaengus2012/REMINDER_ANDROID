# Plan: Port footer form and inline form (#963)

## Overview
Forms become a Compose row (`ScheduleListFormRow`) whose state (`ScheduleListFormEdit`) is kept by the list's
`ScheduleListEditController` next to the Content rows' edits, so forms share `focusedKey`, the toolbar Done button,
the focus scroll and the keyboard handling of #961. The controller adds a plan 100 ms after a form loses focus.

## Decisions
| # | Topic | Decision |
|---|-------|----------|
| F1 | State | The list's edit controller keeps one `ScheduleListFormEdit` per form key (`attachForm`/`detachForm`), its own class (no SimpleEdit logic). Save jobs are keyed by the edit object; the focus scroll looks up a common target (height + `BringIntoViewRequester`) for rows and forms. Rejected: state remembered in the row with its own focus report (the Done button and keyboard would need a second focus source). |
| F2 | Save | As the View: 100 ms after the form's focus is lost, title not trimmed (blank: nothing, the text stays), note `orEmpty`, fields cleared, then `onSimpleAdd`. A form that leaves the composition while edited (back, leaving the screen, the list hidden) adds at once if its key is still shown (as #961 for edits). On a configuration change (rotation) it adds nothing and the text is dropped, as the View (RecyclerView keeps no child state), so half-typed text never becomes a plan. |
| F3 | Default title | On the note's focus gain a blank (also whitespace-only) title becomes "New plan" with the cursor at 0 (`setText`). A late value from the title that just lost focus cannot overwrite it (only the focused field edits). |
| F4 | Input | The Content row's title rule (`scheduleListTitleInputOf`: Enter = Next, pasted breaks become spaces) and keyboard options; the note is multi-line. |
| F5 | Visibility | Note: text or focused, hiding waits 100 ms after the first value (the View's `collectWithHiddenDebounce`, whose first value for a form is always "hidden"). Info only while focused; the text end inset is the info size with it and `horizontal_padding_medium` without. Footer bottom space 50 dp with the same wait. |
| F6 | Look | Sizes from the dimension resources the View layout uses (`schedule_checkbox_touchable_size` is 52 dp in the app's resources, so the circle is 22 dp in a 52 dp box). Dashed circle drawn in Compose (stroke `schedule_check_external_dither`, dash 2 dp, gap 1 dp, `content3Hint`), no semantics. Title first line centred on the touchable box as the Content row; note 2 dp below; line 0.5 dp `bgLine1` 15 dp below the last text; None has no line and no 15 dp; height at least the touchable size. No background, as the View. |
| F7 | Field states | Never disabled (View forms stay editable in selection mode and during a drag) and never dragged; no press guard. Read-only while the form is not focused, the same field path as the Content row (#950/#961 device-checked: a tap focuses, then the keyboard opens). The inline form is a move target and gets `animateItem` like other rows. |
| F8 | Item changes | A new item value for the same key clears the fields when not editing, as the View's `bind`; while editing they stay (#932 D6). Inline form keys are positional (`Form:N`); adding a form above a focused one would move the state (documented limit; `newScheduleSource` is unused). |
| F9 | API | `ScheduleListLazyContent(onSimpleAdd)` through `rememberUpdatedState`; the public `ScheduleListContent` signature does not change. |
| F10 | Debug dummy list | `ScheduleListFormDebugActivity` in `app/src/debug` (exported only there): an in-memory list of Content rows with inline forms Type1, Type2, None and a footer form, adds and edits applied in memory and logged, reorder applied, a toolbar with Done. The list implementation is read from the same `scheduleListImpl` extra without saving it, so MainActivity's choice is unchanged. |
| F11 | Focus scroll | Height and requester on the whole item, so the footer's bottom space is brought above the keyboard (the View scrolls after layout). |
| F13 | Writes outlive the screen | The leave-time add (F2) and the #961 leave-time save are asked for as the screen closes, while the All screen's store and the screen's scopes are cleared in the same pass. `AddScheduleListResourceUseCase` (new) and `EditScheduleListResourceUseCase` run their write in the app scope (`@AppScope`, started undispatched so writes keep their order), as `EnsuredDeleteScheduleUseCase` does, so the write finishes after the caller is cancelled. Rejected: a separate issue (leaves a known silent loss in the feature that promises "leaving saves"). Reviewed by a separate model; the device check stays. Since #961's device check (2924e728) the screen also calls the save outside the store, on the main thread (`launchScheduleEdit`); the add follows it (`launchScheduleAdd`, `ScheduleAdditionSubmitted` removed), because the store's background thread could hold the add until the store was cleared. |
| F12 | Tags | View ids as test tags: footer `layout_form` (form part) and `view_bottomPadding`; form `image_completeDeco`, `edittext_title`, `edittext_note` (while shown), `button_info` (while focused), `view_line1`/`view_line2`. Semantics are not merged. |

## Tasks
1. Rules with tests (`content`): `scheduleListSimpleAddOf`, the default title, the form height, the controller's
   form focus, save, detach and item changes.
2. Controller: forms next to rows, focus-scroll target, `onAdd`, configuration-change check.
3. Compose: `ScheduleListFormRow`, item and list wiring, `onSimpleAdd`.
4. Debug dummy list Activity.
5. Docs (id contract), code and performance review, device prompt.

## Verification
testStrategy: unit+ui

- Unit: rules and controller (JVM). CI builds and runs `:core:component:schedulelist:test`.
- Device (laptop prompt): A1 (`flows/a/a1_add_items.yaml`) on Compose; static comparison View vs Compose of the
  footer and the three inline forms in the debug list (±1 dp, colours); New plan; blank title; Next; note line
  breaks; info; bottom space; focus scroll above the keyboard; Done; focus between a Content row and a form;
  scroll out while editing; rotation; leaving the screen while typing.

## Intended differences (to #932)
- Typed form text is kept when the item changes while editing (the View cleared it and the focus).
- A form left while edited (back, leaving the screen) adds the plan; the View dropped it. Rotation still drops it.
- Pasted line breaks in a form title become spaces (as #961 for the Content title).

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial plan, decisions reviewed by a separate model | requirements.md |
| 2026-12-23 | GitHub reviews: note and footer space shown at once, entry-based focus clear on detach, F13 app-scope writes | PR #1053 reviews |
| 2026-12-26 | Merged feature/issue962 19a737e1; the form's add leaves the store like #961's edit (F13) | #961 device check |
