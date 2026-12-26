# Requirements Analysis: [Task] Render Content item layout in Compose (#954)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/954
- Parent issue: #932 (task list item 8)
- Depends on: #953 (skeleton, Draft PR #1026), #950 (text field decision, closed)
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body and comments (pointer ownership table) and
  #950 decision comments as of 2026-12-22

## Background and Problem
The Compose list from #953 shows each schedule (Content) as a temporary title row. The Content row is the core of the
list, and selection mode (#955), drag (#956), swipe (#960), editing (#961, #962), precomputed detail text (#964),
the completion toggle (#965) and the link card (#966) all build on it. This issue draws the static Content row and
writes the interaction contract of #932 as a state model, so those issues only add behaviour.

## Goals
The Compose Content row looks like the View row in its static state (D12), with the same colour tokens, and the
interaction contract exists as tested code that later issues feed.

## Scope
### In Scope
- Complete button (Point1 to Point3 themes, checked and unchecked look), title, note and detail as read-only fields,
  the bottom divider, the row background.
- Visibility rules: note hidden when empty (hint "Add note" when it shows while empty), detail hidden when there is
  no timing and no tags, divider keeps its space when `isLineVisible = false`.
- The interaction contract table of #932 as a pure state model with one unit test per row.
- Text styles from `PlaneatTypography` (D23); no ripple on the complete button; the info button not clickable (D24).
- Accessibility labels, 50 dp touch targets and roles for the row's controls.
- A mapping table from the View's `AttrIds` to `PlaneatTheme.colors` for every colour the row uses.
- Per-row values (completion as a `Boolean` per row), so one change does not recompose every row.
- Test tags that match the View ids, so the Maestro bounds script can compare the two lists.
### Out of Scope
- Selection button, drag handle and the selection mode layout (#955, #957).
- Drag (#956, #958), drag-to-select (#959), swipe clamp (#960).
- Editing: focus, cursor, info button visibility, saving, IME (#961); the timing and tag editing field (#962).
- Detail text styling (overdue red, repeat symbol shift, tag bold and colour) and its background precompute (#964).
- The completion toggle click (#965).
- Link card and thumbnail (#966).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | The complete button is a `schedule_checkbox_touchable_size` touch target (52 dp in the app, which overrides the library's 50 dp) whose end sits at `schedule_data_start` (57 dp) at the top of the row, drawing a circle inside its 15 dp padding (22 dp in the app): unchecked, a 1.5 dp `content_3` ring; checked, a 1.5 dp ring and a dot inset 4.5 dp in the theme point colour (Point1 to Point3). | Body; View layout and drawables; app `dimens.xml` |
| FR-2 | Title (`bodyLarge`), note (`bodyMedium`, 2 dp below the title) and detail (`bodySmall`, 2 dp below the note) start at 57 dp and end `horizontal_padding_medium` (20 dp) before the row end while the info button is gone (50 dp while it shows, #961). The title is at least 22 dp high (`schedule_check_size`) and centres a single line. Start and end mirror in RTL, as the View, while the text keeps the direction of its first strong character (left-aligned Latin and Hangul). | Body; View layout |
| FR-3 | Title, note and detail are `BasicTextField`s (#950 Field decision), read-only and disabled until #961 and #962 turn editing on, so they take no focus and select no text. | #950 decision; Body |
| FR-4 | Text colours: title `content_1`, note and detail `content_2`; all three `content_3` when the schedule is completion-checked in the synced state (the shared `SyncableState`, not the item field alone). The note hint uses `content_2_hint`, also when completed. | View colour state lists |
| FR-5 | The note is shown when it is not empty or the row is focused, and shows the hint "Add note" (`add_note`) when it is empty. Without focus (this issue) an empty note is hidden. | Body; View `registerEditNoteVisibility` |
| FR-6 | The detail line is shown when the schedule has a timing or at least one tag, and shows the timing text followed by the tag texts, as the View list writes them. | Body; View `ScheduleDetailsEditText` |
| FR-7 | A 0.5 dp `bg_line_1` divider starts at 57 dp and runs to the row end, 15 dp below the last shown text and at least one button size from the top (the View's selection button chain), so the row is at least 52.5 dp tall in the app; when `isLineVisible` is false it is not drawn but keeps its space. | Body; View layout |
| FR-8 | The row background is `bg_2`. | View layout |
| FR-9 | The interaction contract of #932 is a pure state model: from the row conditions (selection mode, dragging and swiping of this row and of any row, range selection in title or note, detail focused, completion waiting to apply, delete animation running) it gives whether swipe, long-press drag and handle drag can start, whether the fields are enabled, whether the complete button is enabled and whether a clamp may stay open. One unit test per contract row. | Body; Parent (interaction contract) |
| FR-10 | No ripple on the complete button. The info button (shown only while the row is focused, #961) is not clickable and has the label "Information". | Body; Parent (D24) |
| FR-11 | Accessibility: the complete button has the label `content_description_complete_toggle`, the checkbox role and its checked state, and a 52 dp touch target in the app. | Body |
| FR-12 | A table maps each `AttrIds` colour the View row uses to its `PlaneatTheme.colors` field, and every pair has the same value in light and dark. | Body |
| FR-13 | Each row receives its completion state as a `Boolean`; a change for one schedule recomposes only that row. | Body |
| FR-14 | The row's elements carry the View ids as test tags (`layout_content`, `button_complete`, `edittext_title`, `edittext_note`, `edittext_detail`, `view_line`), per `maestro/id-contract.md`. | Maestro id contract |
| FR-15 | New logic that is not a composable lives in `...schedulelist.content` and is `internal`; no new public API. | #952 FR-10, #953 FR-18 |
| FR-16 | No code reads the current time (`SystemClock`, `Clock.System`, `currentTimeMillis`); `entryAt` comes from the caller. | User (2026-12-22) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | Static screens match the View baseline per D12 (±1 dp bounds horizontally, same colour tokens); vertical text metrics may differ (D23). Undo replay and toolbar / bottom app bar alpha still match with real rows. | Body; Parent (D12, D23) |
| NFR-2 | The View list is unchanged and stays the default. | Parent (Strategy) |
| NFR-3 | No Compose UI tests; device checks use Maestro and adb (D13). | Parent (D13) |

## Acceptance Criteria
- [ ] Unit tests: one per contract row, visibility rules, detail text, colour tones, title placement.
- [ ] CI builds debug and release and runs the unit tests.
- [ ] On the device, the bounds of `button_complete`, `edittext_title`, `edittext_note`, `edittext_detail` and
      `view_line` match the View list horizontally within ±1 dp for each field combination, in light and dark, and
      the colours match the tokens (device prompt).

## Dependencies and Impact
- New files in `ui/content/compose` (row composable) and `content` (pure rules); `ScheduleListLazyContent` and
  `ScheduleListContent` pass `entryAt`, `triggerAtFormatPatterns` and `multiSelectionEnabled` to the Compose list.
- `maestro/id-contract.md` notes that the Compose row uses the same ids.

## Conflicts and Notes
- The issue lists the detail line, but its styling and background precompute are #964. Until then the detail line
  is plain text in `content_2` / `content_3` (overdue red, repeat symbol shift and tag style are missing). The
  device check compares bounds and the base colours only.
- The View title's first baseline follows an invisible 50 dp `Button`; with D23 the Compose title centres its first
  line on the complete button instead.
- The View complete button announces "selected"; the Compose one announces checked or not checked (Checkbox role).
  The note hint only shows while the row is focused, so it never shows before #961.
- Until #961, TalkBack reads the Compose fields as disabled and uiautomator reports `edittext_*` with
  `enabled=false`; the View keeps its fields enabled at rest. Flows that focus `edittext_title` (J2, J3) cannot pass on
  the Compose list before #961.
- #950 left C7 (the note line behind the keyboard) to #954/#961. This issue has no focus, so it goes to #961.
- #949 found that the detail editing field may stay a View, while #964 plans AnnotatedString text. The read-only
  detail field is behind a seam so #962 and #964 can settle this without changing the row layout.

## Open Questions
None. Decisions were made without stopping (user, 2026-12-22) and are recorded in `plan.md` and the PR comment.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Issue body, #932, #950, View code |
| 2026-12-22 | FR-2 title end and minimum height, RTL; FR-4 synced completion and hint; FR-7 minimum 50.5 dp; FR-16 wording; notes on accessibility, C7 and the detail field, after a design review (opus) | Review |
| 2026-12-22 | FR-3 disabled until #961, note on TalkBack and Maestro | Code review |
| 2026-12-26 | FR-1, FR-7, FR-11: sizes from the app's dimension overrides (52 dp button, 22 dp circle, 52.5 dp minimum row); text direction from the text in RTL (FR-2) | Device check on PR #1027 |
