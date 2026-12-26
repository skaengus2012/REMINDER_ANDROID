# Plan: Port timing and tag editing field (#962)

## Overview
Every Compose Content row with a detail line shows the View list's `ScheduleDetailsEditText` in an `AndroidView`,
read-only and editing alike, fed with the #964 text as View spans in the Compose theme's colours. The field joins the
row's focus group (#961); its tag names go into the save, and its focus blocks swipe and drag.

## Decisions
| # | Topic | Decision |
|---|-------|----------|
| T1 | Field form | Always the View (read-only = editing), so FR-4 holds by construction. A Compose text swapped for the View on focus was rejected: Compose measures tags bold, the View's `TagStyleSpan` bolds only when drawing, so line breaks and height could change at the swap, and the first tap would have to be handed to a View made on the fly. The `AndroidView` has `onReset`, so scrolling reuses the EditText. A content type per detail presence was dropped: a row whose detail line appears while it is edited would change type and could be composed again, losing focus; left to the #968 performance pass. |
| T2 | Text | From the #964 `ScheduleListDetailText` (new `timingLength`), turned into View spans on the main thread only when the text, completion or colours change: overdue `ForegroundColorSpan(red1)` unless completed, the repeat symbol `StyleSpan(BOLD)` and the View's pixel baseline shift, each tag `TagStyleSpan(point1Sub)` and a space. The View formatters stay for the View list. |
| T3 | View hooks | `ScheduleDetailsEditText` gains optional hooks used only by Compose: `bindDetailText(...)`, `focusGate`, `onUserEdit`, and a tag span colour for space-confirm. The View list sets none of them. |
| T4 | External sync | Not edited (no focus, no save pending, nothing typed): prefix and tags are replaced. Edited: only the prefix changes, the typed rest stays (the View's prefix refresh; #961 D6 for tags). A prefix with the same characters changes its spans in place, so a Korean syllable being composed and the cursor survive a completion toggle; a changed prefix moves the cursor to the end (View). |
| T5 | Save | User edits (not binds) push the field's tag names and a copy of its text into the row edit. `confirm` sends the pushed tag names, else the schedule's, and clears both. A blank title restores the title and the detail. |
| T6 | Focus | Row focus = the Compose group has focus OR the detail View has focus (the View's focus listener), so a lag between the two signals costs nothing (the 100 ms confirm absorbs it). The detail View's focus sets the focused field to `Detail`, read by the three start checks. |
| T7 | Gates | In the View: focusable only with tags and while fields are enabled (`scheduleListDetailFocusable`, which reads the detail focus as state, so a detail whose tags went away stops being focusable once the focus leaves, as the View's bind); `requestFocus` and `performLongClick` ask `focusGate` (press guard, dragged row), because a Compose `canFocus` does not stop a View that takes focus by touch. Disabling clears the View's focus after composition. |
| T8 | Keyboard | A View that loses focus does not hide the keyboard, and Compose has no input session of its own to hide then. As `ScheduleListFragment`, the keyboard hides (through `InputMethodManager`) when no row is focused for 100 ms, only after the detail had focus (`scheduleListKeyboardHideStepOf`) and only when no text editor, a View or a Compose field, took focus meanwhile. Toolbar Done keeps clearing focus through Compose (as for the View list hosted in Compose). |
| T9 | Look | A small layout with the View's attributes (BodySmall, no background, Done, raw `TYPE_CLASS_TEXT`), `includeFontPadding = false` (D23), text colour from the row tone, no state saving (spans are not parcelable), no autofill. Cursor and handles from the Activity's View theme, as the View list. |
| T10 | Visibility while editing | The field stays composed while the row is edited and the detail was focused or typed in, even if the tags go away externally. |
| T11 | Reuse | The field keeps the row edit in a holder that `update` sets and `onReset`/`onRelease` clear, so a reused View never writes into another row's edit; `onReset` drops the pending 500 ms adjust. |
| T12 | Mirror | Its own disabled, non-focusable View showing a copy of the typed text, else the built text; only the mirror reads the copy. Typing pushes only the tag names and a typed flag; the copy is taken when the detail loses focus (a focused detail cannot be dragged) or gets a new prefix under typed text. The mirror keeps the field while the row has typed text. |
| T13 | After the save | Clearing the typed state does not rewrite the field: as the View list, typed text stays until the list brings different values (a no-op or refused save leaves it). A theme colour change while typed in leaves typed tags in the old colour until the next full write. |
| T14 | Focused detail scrolled away | The row is not disposed: Compose keeps the focused row composed and the detail's View keeps its focus (device checks of 38cb73f7 and 3eb75a66), so nothing saves and the keyboard stays. The View list's RecyclerView recycles the row, which drops the focus, saves and hides the keyboard. The list now ends the row's editing the same way when a scroll takes the focused detail's row out of the list (`scheduleListDetailScrolledAway`, the field's `leaveDetail`). Only the user's scroll counts (a drag and the fling after it, `scheduleListUserScrollingOf`): the first version counted any scroll, and a row near the bottom, covered by the keyboard while the list brought it up, ended editing (device recheck of 2a4f6cd0). Keeping the row in editing, as D22 does for title and note, stays the alternative. |
| T16 | Touches on the timing prefix | The field turns down a press on its prefix (the View list's rule), and in Compose that press went on to the row, which focused the title or the note (device check 7, 8). The field sits in a frame that takes the presses the field turns down, so a tap or a long press there does nothing, as in the View list; a move still scrolls the list. |
| T17 | Long press while the detail is focused | The drag reads a focused detail at the press's DOWN, as #961 reads a range selection, because a field's own long press can move the focus before the long press is checked (device check 15). |
| T15 | Performance left to #968 | Per-bind span building of the prefix (a new baseline shift span reads a dimension), the theme reads and the empty detail remembered by every row without a detail line, and a content type per detail presence (T1): small per-row costs that #968 measures on a release build first. |

## Tasks
1. Rules with tests (`content`): detail span plan from `ScheduleListDetailText`, external sync decision, saved tag
   names, row focus OR, controller detail focus and confirm.
2. View hooks on `ScheduleDetailsEditText` and `TagStyleSpan` colour.
3. Compose field (`ScheduleListDetailField`), row and item wiring, start checks, keyboard hide, content type.
4. Docs, code review, device prompt.

## Verification
testStrategy: unit+ui

- Unit: the rules and the controller (JVM). CI builds and runs `:core:component:schedulelist:test`.
- Device (laptop prompt): #949 checks C1-C14 on the Compose list, focus title-detail-title with the keyboard staying
  up, Done (IME and toolbar) and no other row taking focus afterwards, keyboard hide after leaving the detail,
  no-tag rows not focusable, swipe/drag blocked while detail is focused, completion toggle while typing Korean,
  rotation, fling reuse, 0 px height between read-only and editing, mirror text.

## Intended differences (to #932)
- Typed detail text is kept when the item changes externally while editing (as #961 for title and note).
- A prefix whose characters stay the same keeps the cursor and composition (spans change in place).
- The detail is measured as the View measures it (tags plain), reversing the #964 note "tag bold affects
  measurement" for this field; its font padding is off (D23), so it is a few pixels shorter than the View list's.

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial plan, decisions reviewed by a separate model | requirements.md |
| 2026-12-22 | Code review: T1 content type dropped, T8 keyboard hide narrowed, T12 mirror copy, T13 | Code review |
| 2026-12-22 | GitHub code and performance reviews: T7 focusable as state, T8 any text editor, T12 copy on focus loss, T14, T15 | Reviews on #1052 |
| 2026-12-26 | Device check fixes: T14 changed, T16, T17 | Device check of 38cb73f7 on #1052 |
| 2026-12-26 | T14 again: end editing on a scroll, not on a hidden View's focus loss | Device check of 3eb75a66 on #1052 |
| 2026-12-26 | T14: only the user's scroll ends editing | Device recheck of 2a4f6cd0 on #1052 |
