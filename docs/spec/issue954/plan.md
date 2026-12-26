# Plan: [Task] Render Content item layout in Compose (#954)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/954
- Requirements: docs/spec/issue954/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
Replace the temporary Content row of #953 with the static Content row, and write the #932 interaction contract as a
pure state model that #955 to #965 feed. Logic that is not a composable is pure Kotlin in `...schedulelist.content`.

## Architecture/Design

### D1. PR stack and CI
Branch `feature/issue954` from `feature/issue953` (#1026, itself on #1025). The PR base is `feature/issue953`, and
the body says it is stacked on #1026. `ci.yml` runs only on `pull_request` (opened, synchronize, reopened) to `master`
or `epic/**`, and a base change does not start it, so the base is `epic/issue932` at the moment of each push that
needs CI, then goes back to `feature/issue953`. The PR stays a Draft.

### D2. Complete button click
Not wired in this issue: the click, its throttle and the local update are #965. The button has `semantics { role =
Checkbox; toggleableState; disabled() when not enabled }` and no click action. The Maestro flow B1 fails on the
Compose list until #965 (not a regression).

### D3. Detail text until #964
- A plain `String`, built in composition from the existing `ScheduleTimingDisplayFormatter` (`.toString()`) and
  `tagDisplayText(tag) + " "` per tag, concatenated as the View does (`content.scheduleListContentDetailText`).
- `remember` keys (compared with `equals`): the schedule's timing and tags, the synced completion `Boolean` (D6), time zone,
  entry time and formatter. The completion flag is the synced one, as the View's `bindCompleted`.
- The list reads the context and time zone once and builds one timing text function keyed by the formatter,
  context, time zone and entry time; rows only call it (no composition locals in lazy items).
- The formatter and a `DateTimeFormatPool` are remembered at list level (formatter keyed by
  `triggerAtFormatPatterns`); its identity cache is released whenever new items are shown, as the View adapter
  does on every `submitList`, so the identity cache cannot grow.
- Colour `content_2` / `content_3`. Missing until #964: overdue red, the bold and shifted repeat symbol, tag bold and
  colour. Line breaks of the detail may differ until then (vertical only).

### D4. Fields
- Title, note and detail are `BasicTextField`s (#950 Field decision) with `readOnly = !rowFocused`, and
  `enabled` and `focusProperties { canFocus }` both `editingAvailable && fieldsEnabled`. `editingAvailable` is `false`
  in this issue, so the row is static: read-only alone would still let a long press select text and show the copy
  toolbar. A dragged row's fields can never take focus (#950 C4 rule). #961 flips the inputs. The look does not
  change, because the colours come from the text style.
- The detail field sits behind a private `ScheduleDetailField(...)` seam: #949 found that the editing field may stay a
  View, and #962 requires no height or baseline change between read-only and editing, so #962 can replace it without
  touching the row layout. #962 and #964 decide how AnnotatedString text and that field fit together.
- Deferred to #961 (no focus here): #950 C7 (ask for the whole row again after the keyboard inset settles) and the
  per-row `bringIntoView`.

### D5. Title placement
The View aligns the title's baseline to an invisible 50 dp `Button` and gives the title a 22 dp minimum height,
centred. Compose (D23): the pure `scheduleListContentTitleBox(...)` gives a box at least 22 dp high, centres text
shorter than that in it, and otherwise centres the first line on the 50 dp complete button (never above the row).
The first line height is measured once per style and density with `rememberTextMeasurer` on a Hangul and Latin probe
(`"가A"`, fallback line spacing), capped by the title's own height. A multi-line title whose first line has no Hangul sits
higher than the button centre by (probe height − its first line height) / 2, because `bodyLarge` has no fixed line
height: about 2 dp at 16 sp and about 4 dp at the largest font scale (estimated from font metrics, not measured).
The same title on one line is centred exactly (the 22 dp branch). Measuring the real first line through `onTextLayout`
was not chosen: it would need a non-snapshot holder written during measure, and whether the callback runs inside the
same measure pass could not be checked here. The device check measures the difference. The 22 dp box exists only in the arithmetic: the
tagged field is as high as its text, so its bounds are shorter than the View `EditText` for one line (vertical
metrics may differ).

### D6. Per-row values
The list collects `userInteractionSync.completionCheckedIds` once into a `State` and remembers one
`isCompletionChecked(item)` function. Each item reads `remember(item, isCompletionChecked) { derivedStateOf {
isCompletionChecked(item) } }.value` once, and the row takes `completionChecked: Boolean`, so a toggle recomposes one
row. Until the collected state equals the last value asked for in a sync, the function returns the item's own
`completionChecked` (the value that the first sync will carry), so no frame shows the empty initial set. Selection mode is one `Boolean` for every row (the whole layout changes on that switch, #955).
Device check: completed rows must not flash unchecked before the first sync.

### D7. Interaction contract (FR-9)
`ScheduleListContentConditions` → `ScheduleListContentInteraction`, pure:

| Input | Meaning | Fed by |
|-------|---------|--------|
| `selectionMode` | multi selection is on | this issue |
| `rowDragging`, `listDragging` | this row is dragged / any row is dragged | #956 |
| `rowSwiping`, `listSwiping` | this row's clamp offset ≠ 0 (open included) / any row's | #960 |
| `titleHasRangeSelection`, `noteHasRangeSelection` | a range, not only a cursor | #961 |
| `detailFocused` | the detail field has focus | #962 |
| `completionPending`, `deleteAnimating` | a completion toggle waits to apply / a delete animation runs | #965, #822 |

| Output | Rule |
|--------|------|
| `interactable` | no range selection in title or note, detail not focused |
| `canStartSwipe` | interactable, not selection mode, no drag in the list, no completion pending, no delete animation (a swipe on another row is allowed; it closes the open one, #960) |
| `canStartLongPressDrag` | interactable, not selection mode, no drag or swipe in the list |
| `canStartHandleDrag` | interactable, selection mode, no drag or swipe in the list |
| `fieldsEnabled` | not selection mode, this row neither dragged nor swiped |
| `completeButtonEnabled` | not selection mode (no visual change, as the View; click gating and `disabled()` only) |
| `clampAllowed` | not selection mode (an open clamp closes when it turns false; #960 also closes it on drag start) |

One unit test per contract row (6) plus edges (handle drag needs selection mode, another row's swipe does not block
swipe, this row's open clamp can be swiped closed). A cursor alone is the default (the model has no cursor input).
Decisions beyond the table: a completion waiting to apply or a delete animation blocks only the swipe, not a drag;
an open clamp at rest counts as swiping, so no drag starts anywhere while a clamp is open (the View's `swipingState`,
to confirm in #960).

### D8. Complete button
`Canvas` (resource shapes with theme attributes cannot be painted in Compose). View geometry: an `ImageButton` of
`schedule_checkbox_touchable_size`, 15 dp padding, `fitXY`; `GradientDrawable` keeps the 1.5 dp stroke inside the
bounds; the dot layer is inset 4.5 dp. The app module overrides the button to 52 dp (22 dp circle, 13 dp dot; the
library says 50 dp), so the sizes are read as dimension resources, not constants (found by the device check on
2026-12-26). Unchecked ring `content_3`; checked ring and dot in the theme point colour. Placed so its end is at
`schedule_data_start` (57 dp), top 0, with start/end so RTL mirrors as the View guideline does. No indication.

### D9. Info button and title end
The title end is `End_toStartOf=button_info` with `goneMarginEnd = 20 dp`; the info button is GONE unless the row is
focused. Pure `scheduleListContentTitleEndPadding(infoVisible)` = 50 dp or 20 dp. The info icon (50 dp, 11.5 dp
padding, tint point colour by theme as `getButtonInfoColor`, label `content_description_info`, no `clickable`) is
written now and shown only when the row is focused, so it is invisible until #961. The View `ImageButton` is clickable
with a ripple; Compose is not (D24).

### D10. Test tags and semantics
Tags are the View ids: `layout_content`, `button_complete`, `edittext_title`, `edittext_note`, `edittext_detail`,
`view_line`. No `mergeDescendants` or `clearAndSetSemantics` on the row, so the fields stay children of
`layout_content`. The device prompt checks with `maestro hierarchy` that `layout_content` and `view_line` exist.

### D11. Divider and row height
`button_selection` (one button size, 52 dp in the app) is always laid out and chained from the top to `view_line`,
so the line's top is `max(button size, lastTextBottom + 15 dp)` and the row is that plus 0.5 dp (minimum 52.5 dp). A GONE note or detail counts
as a point with no margin, so the line is 15 dp below the last shown text. The line starts at 57 dp and runs to the
row's end edge. With `isLineVisible = false` it is not drawn but keeps its space. Pure `scheduleListContentLineTop`.

### D12. Colours
Pure `ScheduleListContentTone` per part (`Content1`, `Content2`, `Content2Hint`, `Content3`) from the synced
completion; the composable maps a tone to `PlaneatTheme.colors`. The hint stays `content_2_hint` when completed (the
View hint is not a state list).

| `AttrIds` (View) | `PlaneatTheme.colors` | Used for | Light / dark equal |
|------------------|-----------------------|----------|--------------------|
| `bg_2` | `bg2` | row background | yes / yes |
| `bg_line_1` | `bgLine1` | divider | yes / yes |
| `content_1` | `content1` | title | yes / yes |
| `content_2` | `content2` | note, detail | yes / yes |
| `content_2_hint` | `content2Hint` | note hint | yes / yes |
| `content_3` | `content3` | completed texts, unchecked ring | yes / yes |
| `point_1`, `point_2`, `point_3` | `point1`, `point2`, `point3` | checked circle, info tint | yes / yes |
| `red1` | `red1` | overdue timing (#964) | yes / yes |
| `point_1_sub` | `point1Sub` | tag text (#964) | yes / yes |

Checked by comparing `themes.xml` (light, night), `colors.xml` and `Color.kt` on 2026-12-22.

### D13. Placement
Pure rules in `content` (`ScheduleListContentRules.kt`, `ScheduleListContentInteraction.kt`), `internal`; Jacoco
excludes `**/ui/**`. The row is `ui/content/compose/ScheduleListContentRow.kt`.

### D14. New inputs
`ScheduleListLazyContent` gains `entryAt`, `triggerAtFormatPatterns` and `multiSelectionEnabled`; the time zone comes
from `LocalTimeZone`. No code reads the current time; `entryAt` comes from the caller.

### D15. List-level behaviour
Undo replay, toolbar and bottom app bar alpha are #953's; this issue only re-checks them on the device with real rows.

### D17. Cost of the fields
Each row has up to three `BasicTextField`s that cannot be edited yet, which compose and measure more than `BasicText`.
They stay (#950 Field decision, and #962 requires no height or baseline change when editing turns on). There is no
benchmark module and no device here, so the device check compares scroll frame times of the View and Compose lists
(`dumpsys gfxinfo`, reference only, D25). If Compose is clearly worse, the cheapest change is a plain `BasicText` for
the detail until #962 decides its editing field.

### D18. Text direction
The View `EditText`s keep the default text direction (FIRST_STRONG): under an RTL layout, Latin and Hangul text stays
left-aligned. The fields and the hint use `TextDirection.Content`, so the paragraph direction comes from the first
strong character instead of the layout (found by the device check on 2026-12-26).

### D16. Verification
Pure tests in a local JVM harness (no Android SDK here) and on CI. Device (laptop prompt): `maestro/scripts/bounds.sh`
on both lists for title only, title + note, title + detail, all three, completed, `isLineVisible = false`; Point1 to
Point3; light and dark; smallest and largest font scale; RTL once; `maestro hierarchy` ids; undo replay, toolbar and
bottom app bar alpha; no unchecked flash of completed rows.

### Intended differences
- Vertical text metrics (D23), including the title's first-line centring and detail line breaks before #964.
- The complete button announces checked / not checked (Checkbox role) where the View announces selected.
- The info button is not clickable and has no ripple (D24).

## Tasks
1. Interaction contract model with tests.
   - **Verify**: harness `ScheduleListContentInteractionTest`
2. Row rules with tests: note and detail visibility, detail text, tones, title top and end padding, line top.
   - **Verify**: harness `ScheduleListContentRulesTest`
3. Row composable, complete button, info icon, detail seam; list wiring (per-row completion, formatter, cache
   release, new inputs); remove the temporary row.
   - **Verify**: CI `assembleDebug`, release unit tests and Jacoco
4. `maestro/id-contract.md` note; device prompt.

## Verification
testStrategy: unit+ui

- Unit: the new tests in `core:component:schedulelist`, also in a local JVM harness built from the same sources.
- UI: on the reference device from the user's laptop (D16); no Compose UI tests (D13 of #932).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft, after a design review (opus) of the decisions | requirements.md |
| 2026-12-22 | Review round 1: fields disabled until #961 (no text selection on a static row), first line capped by the title height, D5 and D7 wording | Code review |
| 2026-12-22 | Review round 2: the title box caps the probe height in the tested rule; D5 note | Code review |
| 2026-12-22 | PR review: D5 direction and size of the multi-line offset; D3 timing text function; D6 completion fallback until the synced value shows; D17 field cost and frame-time check | PR #1027 reviews |
| 2026-12-26 | D8 and D11: sizes from the app's dimension overrides; D18 text direction | Device check on PR #1027 |
