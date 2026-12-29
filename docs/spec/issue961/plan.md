# Plan: Port inline title and note editing (#961)

## Overview
Hoist each Content row's edit state to the list (`ScheduleListEditController`), so the row and the drag mirror read
the same values, and drive focus, saving, note visibility, toolbar Done and focus scroll from it. The rules are plain
functions in `content`; the controller is tested with virtual time.

## Decisions
| # | Topic | Decision |
|---|-------|----------|
| E1 | Edit state | List-level controller, one `ScheduleListRowEdit` per key (title and note `TextFieldValue`, focus, save pending, note visibility), plain `remember`. Created by the real row, read by the mirror, dropped when the row leaves. Replaces the `rememberSaveable` proposal of #953 D9, because leaving while editing saves (E4). |
| E2 | Save | Row focus group `onFocusChanged`; on a loss a job waits 100 ms, then emits or restores the title; a new focus cancels it. Values are read at the confirm point. Tag names are the schedule's (detail editing is #962). Skipped when the key is no longer shown. |
| E3 | External sync | Compared with the last external value seen, not with the field: not editing and changed → replace (note cursor at the end, title at 0); same text → keep selection; editing → keep typed text. |
| E4 | Leaving while editing | The row leaving the composition while focused or with a save pending emits at once if the key is still shown (back, rotation, list hidden); exactly once per edit session. A key that left a shown list (deleted, or completed while completed plans are hidden) is not saved, as the View loses it (its ViewHolder's detach cancels the 100 ms save). The All screen starts the save on the main thread with `launchScheduleEdit`, not through its store (whose actions run on a background thread and are cancelled with the screen); the use case runs the write in the app scope. |
| E5 | Title IME | `singleLine = false`, `ImeAction.Next`, `onNext` focuses the note. An inserted single `\n` (hardware Enter, IMEs that commit it) is dropped and treated as Next. Pasted `\r`/`\n` in the title become spaces (same length, so selection stays valid); an intended difference. |
| E6 | Focus scroll | `BringIntoViewRequester` on the row: on focus, once an opening IME inset has settled (`ime` = `imeAnimationTarget`), and on a size change of a shown row that fits the viewport; never when the keyboard closes. |
| E7 | C4 rule | Fields are read-only only while no row of the list is focused, so a field that takes focus from another row's starts its input at once and the keyboard stays up. `canFocus` is read at request time: false while the row is dragged (live) or while a press guard is on. The guard is set by a DOWN on a row that is not focused when a long-press drag could start, and cleared on UP in the Initial pass, so a tap still focuses. Text or range-selection changes are accepted only from the focused field; composition-only and cursor changes always. |
| E8 | Range selection | Focused field with a non-collapsed selection; read live by the long-press, handle and swipe start checks. The long press goes by the selection at its DOWN, before the field's own long press can select a word or clear the selection. |
| E9 | Keyboard and Done | The legacy text field hides the keyboard on focus loss and keeps it between fields, so no timed hide. Toolbar Done: on at once, off 100 ms after no row is focused. |
| E10 | Note visibility | Typed note not empty or row focused; hiding waits 100 ms, except the first value; kept in the row edit so the mirror matches. |
| E11 | Detail | In the row focus group, not focusable until #962; `detailFocused` stays false. |

## Tasks
1. Rules with tests: title input (Enter, paste), external sync, edit building, value acceptance, range selection,
   press guard.
   - **Verify**: `ScheduleListEditRulesTest`
2. Controller with tests (virtual time): save timing, refocus, blank title, unchanged emit, leaving, not shown, sync
   while editing, toolbar Done, range selection.
   - **Verify**: `ScheduleListEditControllerTest`
3. Row: fields from the row edit, focus group, press guard, Next, note visibility, info button, bring into view;
   mirror reads the same edit.
4. List: controller wiring, `onSimpleEdit`, contract conditions in the start checks, toolbar Done, focus scroll.
   - **Verify**: CI build and unit tests; device checks below.

## Verification
testStrategy: unit+ui

Unit tests in CI. Device (laptop prompt, Compose list): J2, J3, J4 flows; tap, Next, line breaks, paste; save once
and trimmed, blank title; external change while editing; note hide timing; info button and cursor; focus scroll with
the keyboard (C7) and a tall row; scrolled-out editing (M2); keyboard between fields (M3); toolbar Done; range
selection blocks drag and swipe, cursor allows them, mirror text; swipe or selection mode while editing; back and
rotation while editing; the View list unchanged.

## Change History
| Date | Change |
|------|--------|
| 2026-12-22 | Initial plan |
| 2026-12-22 | Review: E4 states the View-parity case of a key that left the list; E6 never scrolls on a closing keyboard; the field reads its own value and the note visibility effect runs only while it changes (performance review) |
| 2026-12-26 | Device check 7e0d13a0: E4 save started on the main thread outside the store; E7 fields writable while a row is focused (keyboard between rows); E8 range selection read at the DOWN |
| 2026-12-26 | Device recheck 42c0d1a5 (J2, J4): a long press on the focused title's text selected a word instead of dragging; E8 now decides by the selection at the DOWN only |
