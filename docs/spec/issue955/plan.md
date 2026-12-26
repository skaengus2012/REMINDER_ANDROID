# Plan: [Task] Port selection mode layout (#955)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/955
- Requirements: docs/spec/issue955/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
Give the Compose Content row its selection mode layout and the selection toggle. Placement rules are pure Kotlin in
`...schedulelist.content`, tested on the JVM; the row composable in `ui/content/compose` only reads them.

## Architecture/Design

### D1. PR stack and CI
Branch `feature/issue955` from `feature/issue956` (#1030, on #1027, #1026, #1025). The PR base is
`feature/issue956` and the body says it is stacked on #1030. CI runs only for PRs to `master` or `epic/**`, so the
base is `epic/issue932` while CI runs, then goes back. Parent updates come in with a merge commit (conflicts: the
resolve-conflict flow). The PR stays a Draft.

### D2. One selection fraction drives the geometry
`scheduleListContentSelectionGeometryOf(fraction, buttonSize, dataStart, completeShift, …)` returns, for a fraction
from 0 (normal) to 1 (selection mode):
| Element | fraction 0 | fraction 1 | View source |
|---|---|---|---|
| Complete button start | `dataStart − button` (7 dp) | + `completeShift` (39 dp) | `translationX = completionSelectedStart − bodyStart` |
| Complete button alpha | 1 | 0 | `alpha` |
| Selection button start | `−button` (end at the row start) | `dataStart − button` (7 dp) | `translationX = bodyStart` |
| Selection button alpha | 0 | 1 | `alpha` |
| Handle start (from the row end) | `0` (just past the end) | `button` (50 dp inside) | `translationX = −button` |
| Handle alpha | 0 | 1 | `alpha` |
| Link card end padding | 20 dp | 50 dp | `guideline_extraContentEnd.guideEnd` |
Values move linearly with the fraction, so #957 animates one value (250 ms FastOutSlowIn) and the measure code stays.
In #955 the fraction is `1` in selection mode and `0` outside, so the first state, a scrolled-in row and a rotation all
show the final layout at once (FR-9).

- The row takes `selectionFraction: () -> Float` and reads it only in measure, placement and `graphicsLayer`, so an
  animated fraction (#957) does not recompose rows every frame.
- A slot is composed while its alpha is above 0 or the mode moves towards it (`derivedStateOf` on the target mode and
  the fraction; performance review): a transition (#957) then composes or drops the slots in the pass that changes
  the mode, not in extra passes when the fraction leaves 0 or reaches 1. Alphas are read through scalar functions in
  `graphicsLayer`, and the whole geometry only in placement. In #955 the complete button is composed only outside
  selection mode, the selection button and handle only in it. So nothing hidden is hit-tested or read by TalkBack
  (FR-3), and Maestro I1's `assertNotVisible … enabled: true` holds.
- Input and semantics follow `selectionMode` (the target), not the alpha: the View enables the selection button and
  handle at once, so they work during the entry transition and are disabled during the exit.
- For #957: the fraction is kept per row (an `Animatable` created at its target, so a row drawn for the first time
  shows the final state, like the View's `isFirstAnimate`), hoisted by key so the mirror reads the same value (D26).
  A list-wide fraction would show scrolled-in rows halfway.
- For #957: the View's `view_complete_overlay` only hides the part of the moving complete button past `dataStart`;
  a clip of the complete button's drawing at `dataStart` (mirrored in RTL) does the same with no extra node.
- The row clips its content (`clipToBounds`, as the View's ConstraintLayout clips its children), so slots placed
  outside the row during #957 are not drawn outside it, also in the drag mirror.

Sizes in this plan say 50 dp, the library's `schedule_checkbox_touchable_size`; the app overrides it to 52 dp (22 dp
mark), and the row reads the resource, so every 50 dp below is that size.

### D3. Title end (FR-4)
`scheduleListContentTitleEndPadding(infoVisible, selectionMode, …)`: the info button while it shows (50 dp), else
50 dp in selection mode (the View sets `goneEndMargin` to the selection width), else the XML `goneMarginEnd` 20 dp
(the View's 0 after leaving selection mode is the latent bug #932 lists). It reads the boolean, not the fraction,
because the title width changes at once (#932 spec correction). Note and detail share the title width, as in XML.

Positions are computed in pixels from the rounded button and data start sizes the row already uses, so fraction 0
and 1 land exactly where #954 placed the complete button and the texts.

### D4. Vertical placement
- Selection button: centred between the row top and the line top: `(lineTop − button) / 2`, never above 0 (the line
  is never above 50 dp, so it is 0 for a one-line row).
- Handle: centred in the whole row height (the View constrains it to the parent top and bottom).
Pure functions, tested.

### D5. Link card for #966 (FR-5)
Only the rules now: the link card end padding in D2 and `scheduleListContentLinkCardWidth` (from 57 dp to that end,
at most 500 dp, at the start), with tests. No empty slot in the measure code: nothing could emit or test it, and #966
decides the card's content, thumbnail height and drag scaling. The measure code keeps a running `bottom` below the
title, note and detail, so #966 adds the card as one more step (10 dp gap) and the line still follows the last bottom.

### D6. Selection state per row (FR-6, FR-8)
`ScheduleListLazyContent` reads `userInteractionSync.selectedIds` once and each row reads its own Boolean through
`derivedStateOf`, as completion does (#954 D6). Before the first selection sync a row shows its item's `selected`, so a
selected row never flashes unselected. The value is a row parameter, so the mirror shows it too (FR-13).

### D7. The press (FR-7, FR-10, FR-12)
- Pointer: `awaitEachGesture { awaitFirstDown() }` (unconsumed downs only, `Main` pass) on the selection button
  flips the selection on the press, as the View's `ACTION_DOWN` (the drag-to-select listener selects the first index
  at once). Nothing is consumed (consuming a down would not stop the list from scrolling anyway), so a vertical drag
  from the button still scrolls the list until #959. #959 claims the gesture by consuming the down in the `Initial`
  pass from the list, so the button then does not fire.
- No flip on a touch while the list is scrolling (`isScrollInProgress`): the View's `RecyclerView` takes a down that
  stops a fling, so such a tap never reached the button. The accessibility click is no touch and always flips, so the
  row takes two callbacks: the touch press (#959 replaces it) and the accessibility click.
- Flip: the row calls the list's `onSelectionPress(item)`; the list calls the new
  `ScheduleListUserInteractionSync.toggleSelected(id)`, which reads the latest decided value (not the collected state,
  which lags), so two quick presses do not set the same value twice. Shown at once, `SelectionUpdate` only when the set
  changes (#952). Ignored before the first selection sync, when the decided value is still empty. #959 replaces only
  this callback.
- Contract: `selectionButtonEnabled` (selection mode) in `ScheduleListContentInteraction`.
- Accessibility: `contentDescription` = `content_description_select`, `role = Button` (the View's `ImageButton`),
  `selected`, and an `onClick` semantics action that flips it, so a TalkBack double tap works (the View ignores it,
  because only touches reach its listener). Compose reports `selected` as `isChecked` with a "Selected" state
  description for any role but `Tab` (a selected tab would also lose its click action), so the Maestro flows cannot
  read `selected:` on the Compose list. `flows/common/wait_row_button_state.yaml` checks `selected` on the View list and
  `checked` on the Compose list; I2 uses it now, B1, A2 and I3 move with #965 and #959.
- No `clickable`, so there is no ripple and no second flip from a click.
- Testtag, label, role, `selected` and the action are on one node, with the mark drawn in `drawBehind`, so Maestro's
  `childOf layout_content` and the `selected` / `checked` check of `wait_row_button_state.yaml` find one element.
- The mirror is inert to pointers (#956), but not to semantics actions: it has no `onClick` and is marked disabled.

### D8. Handle (FR-2, FR-11)
`ic_drag_handle` (designsystem), 13 dp padding in a 50 dp target, `content_3` tint, label `content_description_drag`,
test tag `button_dragHandle`, disabled outside selection mode and in the mirror (the View's `isEnabled`).
No action in #955: #958 starts the drag on its press, and TalkBack's double tap and hold
passes that press through. TalkBack reaches and reads it now.

### D9. Selection mark drawing (FR-6)
Not selected: the same 20 dp `content_3` ring as the unchecked complete button (shared drawing). Selected:
`ic_schedule_select_on` drawn with `FillBounds` in the 20 dp box, tinted `point1` for every theme (the drawable's
`?point_1` tint).

### D10. Test tags and docs
`button_selection`, `button_dragHandle` (View ids). `maestro/id-contract.md` lists them under the Compose row.

## Tasks
1. Pure rules (`ScheduleListContentSelection.kt` + tests): geometry by fraction, title end padding with selection
   mode, vertical centres, link card width; `selectionButtonEnabled`; `toggleSelected` in the sync.
2. Row: slots for the selection button and handle; complete button by alpha; layout from the rules; `clipToBounds`.
3. List: selection state per row, the flip callback, the item parameters.
4. Docs: `maestro/id-contract.md`.

## Verification
testStrategy: unit+ui

- Unit: the new tests in `core:component:schedulelist`, also run in a local JVM harness built from the same sources.
- UI: on the reference device from the user's laptop (Maestro I1, I2; bounds against the View list; TalkBack reads
  "selected" once; a row whose title wraps to more lines in selection mode; a tap during a fling; no unselected flash
  after a rotation in selection mode); no Compose UI tests.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | requirements.md |
| 2026-12-22 | Design review (opus): fraction as a lambda read in layout and draw, input follows the mode, per-row fraction and clip mask noted for #957, `clipToBounds` (D2); only the link card rules, no empty slot (D5); unconsumed downs only, no flip while scrolling, toggle from the sync snapshot, ignored before the first sync, `selectionButtonEnabled`, mirror without the action (D7) | Review |
| 2026-12-22 | Code review round 1 (opus, not ready): `selected` is reported as checked, so I2 reads `checked` on Compose through a shared flow step (D7); positions in pixels from the rounded sizes (D2); handle disabled outside selection mode and in the mirror (D8); KDoc and test fixes | Code review |
| 2026-12-22 | Code review round 2 (opus, ready): D7 wording, Maestro version note, comment on the press and the action | Code review |
| 2026-12-22 | PR reviews (code, performance): first sync in the snapshot, accessibility click outside the fling rule (D7); slots from the target mode and the fraction, scalar alphas (D2); cached ring stroke and mark filter | PR review |
| 2026-12-26 | Device check: the app overrides `schedule_checkbox_touchable_size` to 52 dp, so the selection button (22 dp mark), handle, selection mode text end and geometry read the row resources from #954 instead of 50 dp; Compose Maestro I1/I2 need the footer form of #963 | Device check |
