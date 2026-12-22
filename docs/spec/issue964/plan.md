# Plan: [Task] Precompute timing and tag text with AnnotatedString (#964)

- Requirements: [requirements.md](requirements.md)
- Branch: `feature/issue964` from `feature/issue954` (stacked on PR #1027)

## Context/Goals
Show the detail line (timing and tags) of the Compose Content row with the View's styles, from `AnnotatedString`s
built off the main thread, with colours added only while drawing (D5 of #932).

## Architecture/Design
The decisions were reviewed by a separate Opus reviewer before the code was written.

### D1. PR stack and CI
Same as #1026 and #1027: the PR's base is `feature/issue954`, and while CI must run it is switched to `epic/issue932`
(CI runs only for PRs to `master` and `epic/**`), then switched back.

### D2. Text model (FR-1 to FR-4)
`ScheduleListDetailText` (`content`, `@Immutable data class`): the colour-free `AnnotatedString` plus the ranges that
take a colour (`overdueRange`, `tagRanges`) and `repeatSymbolRange`. A pure builder `scheduleListDetailTextOf` writes the
View layout: `date + " "`, then for a repeat `" " + "↩" + " " + repeat + "  "` (an empty date leaves only the repeat
part), then `#name + " "` per tag. `↩` gets `SpanStyle(fontWeight = Bold, baselineShift = …)`, each `#name` gets
`SpanStyle(fontWeight = Bold)`. `overdueRange` covers the whole timing text when `scheduleTimingOverdue` is true
(date and time: trigger before `entryAt`; date only: before the date of `entryAt`), whatever the completion.

### D3. Colours at render time (FR-2, FR-7, FR-8)
`scheduleListDetailStyledText(detail, completed, overdueColor, tagColor)` adds `red1` over `overdueRange` only when not
completed, and `point1Sub` over every tag range, also when completed (the View's `TagStyleSpan`). The row calls it in
`remember(detail, completed, colours)`. So a completion change, including the local change of #965, and a theme change
need no new build: this is the Compose form of the View formatter's "only completion changed" branch.

### D4. Repeat symbol shift (FR-3)
View: `getDimensionPixelSize(schedule_repeat_symbol_baseline_adjust)` (−0.5 sp → −1 or −2 px), added to
`baselineShift` (negative is up). Compose's `BaselineShift(m)` adds `ceil(ascent × m)`. The shift is read with the same
`getDimensionPixelSize`; the ascent is measured once (`firstBaseline` of "A" in bold `bodySmall`, no font padding), and
`m = (0.5 − shiftPx) / ascentPx`, which lands on `shiftPx` while the measured ascent is close to the paint's (within
about a fifth of it for a 2 px shift; the integer metric differs by less than a pixel).
A constant multiplier was rejected: it gives −1 px where the View gives −2 px on high-density screens.

### D5. Background pipeline (FR-5)
`Flow<ScheduleListDisplay>.withScheduleListDetailTexts(environments, build)` (`content`): merges the displays with the
environment (`entryAt`, time zone, format patterns, locale, resources, shift) and emits the display together with its
`ScheduleListDetailTexts`. It runs before `flowOn(Dispatchers.Default)`, so building is off the main thread, and the
collector writes the display and the texts in the same block, so rows and texts land in the same frame. An
environment-only change emits the same display with new texts. Every display is emitted, also when several arrive
while the collector is busy (`combine` would keep only the latest and could drop an undo replay; code review). Builds
run one at a time, and the
builder (`ScheduleListDetailTextFactory`, with its own `DateTimeFormatPool`, rebuilt on a locale change) is owned by
the pipeline, so the main thread never touches it.

### D6. Cache (FR-6)
`ScheduleListDetailTexts` maps schedule ids of the current list to their text, timing and tags. The operator owns the
previous cache and reuses an entry when the environment is equal and the timing and tags are equal (`==`, which takes
the identity fast path of the data classes; plain identity would almost never hit, because the use case builds a new
tag list on every emission). Only the current schedules are kept, so the cache never grows; a hidden list empties it.
A new collection (after returning from the background) starts from the texts last shown, so it builds only what
changed. `entryAt` and the items reach the list through two flows, so an update of both may build the changed texts
for the old display first; the new display then reuses them.

### D7. Row lookup (NFR-1)
The list reads the cache once and gives each Content row only its own text (`find(id, timing, tags)`), so a reused
text is the same instance and the row is skipped; `next()` returns the same cache when nothing changed (performance
review). A miss would be a bug (texts and items are published together), so the row builds the text at once with a
second factory that only the main thread uses, instead of showing nothing. `find` does not check the environment: after
a new `entryAt` with the same items, rows keep the previous text until the background build arrives, instead of every
visible row building it on the main thread.

### D8. Detail field
`ScheduleDetailField` takes an `AnnotatedString` and its own `BasicTextField(TextFieldValue)`, read-only and disabled
as before, which draws the span styles; only the detail field changes in `ScheduleListContentRow.kt` (#956 edits the
same file). For #962, styles through `visualTransformation` would survive edits.

### D9. Formatting code
`scheduleListDetailTextOf(timing, tags, timeZone, entryAt, formats, shift)` (`content`) chooses what to format for each
timing kind and is tested with fake formats; `ScheduleListDetailTextFactory` (`ui/content/compose`) only supplies the
Android formats (format pattern, date text, `repeatDisplayText`) through `ScheduleListTimingFormats` (code review). The View formatters stay untouched ("new path only"); the
small duplication goes away when the View list is removed at the end of #932. `TriggerAtFormatPatterns` gets a KDoc
note that it is also called off the main thread.

### D10. #804 (FR-9)
No separate design commit: the View already draws tags with `point_1_sub`, which holds the #804 values, and Compose
`point1Sub` matches in both themes (checked in `colors.xml`, `themes.xml` and `Color.kt`).

### Intended differences
- Tag bold affects measurement (#932).

## Tasks
1. Docs: requirements and plan.
2. `ScheduleListDetailText`, builder, overdue rule, colours, shift multiplier, with tests.
3. `ScheduleListDetailTexts` and `withScheduleListDetailTexts`, with runTest tests.
4. Factory, environment, list and row wiring; remove the plain detail text.

## Verification
testStrategy: unit+ui

- Unit: the new tests in `core:component:schedulelist`, also in a local JVM harness built from the same sources; the
  full build and the module tests run on CI.
- UI: on the reference device from the user's laptop (overdue red, repeat symbol height, tag style in both themes).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial plan, after the Opus design review | requirements.md, review |
| 2026-12-22 | D6: a new collection starts from the last texts; D4 tolerance; locale from the configuration | Code review round 1 |
| 2026-12-22 | D5 merge instead of combine; D7 per-row text; D9 pure timing choices | PR code and performance reviews |
