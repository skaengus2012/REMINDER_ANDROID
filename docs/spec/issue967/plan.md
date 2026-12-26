# Plan: [Task] Port group headers and sticky header (#967)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/967
- Requirements: docs/spec/issue967/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
Draw the header rows and the sticky header in the Compose list from #953, and add a debug dummy list with headers that
both lists show, so the View baseline and the Compose list can be recorded the same way.

## Architecture/Design

### D1. Sticky header placement (FR-4, FR-5)
Pure functions in `content`:
- `scheduleListStickyHeaderIndices(items)`: positions of `StickyHeaderItem` rows, once per item list.
- `scheduleListStickyHeaderIndex(headerIndices, firstVisibleIndex)`: the last header at or before the first visible
  row (binary search), or null. Same rule as `ScheduleListStickyHeaderAdapter.findStickyHeaderForItem`.
- `scheduleListStickyHeaderOffset(stickyIndex, headerIndices, visibleRowCount, indexAt, offsetAt, stickyHeight)`:
  the first header at or after `max(sticky + 1, firstVisible)` among the visible rows; offset
  `min(0, nextTop - height)` when its top is less than or equal to the height, else 0. Same as
  `StickyHeaderHelper.adjustTranslation`. The rows are read through lambdas so a layout pass builds no list, and the
  search starts from the first visible row because the rows can be a frame newer than the pinned index.
- The incremental index tracking of the View adapter is not ported: Compose gets a whole list each time.

### D2. Overlay (FR-4 to FR-7, NFR-3)
- `ScheduleListLazyContent` wraps the `LazyColumn` in a `Box` (the caller's modifier moves to the Box) and adds
  `ScheduleListStickyHeaderOverlay` after it, in its own file.
- The pinned index comes from `derivedStateOf` over `firstVisibleItemIndex`, so the overlay recomposes only when the
  header changes; a new pinned header therefore shows one frame after the first visible row changes. The offset is read
  in the placement block of `Modifier.layout` from `layoutInfo` and the overlay's own height, so scrolling only
  re-places it.
- Drawn above the scrollbar, as the View container covers the RecyclerView's scrollbar.
- Rotation: the list state restores the first visible index, so the first frame pins the right header.

### D3. Blocking (FR-6)
- The overlay has `Modifier.scrollable(listState, Vertical, reverseDirection = true, overscrollEffect = shared)`. A
  pointer modifier makes it the hit target, so rows under it get no taps or long presses, and a drag on it scrolls
  and flings the list like a drag on the list. One `rememberOverscrollEffect()` is passed to the `LazyColumn` too, so
  the stretch is drawn by the list only.
- The View list lets taps through (the header is not clickable); blocking them is an intended difference.
- The overlay keeps its text in the semantics tree, without actions, and has the test tag `container_stickyHeader`
  (the View container's id, id-contract rule).
- Keyboard focus moving behind the header and bringing a focused field below it: TODO for #961.

### D4. Header rows (FR-1 to FR-3)
`ScheduleListGroupHeaders.kt`: `GroupHeaderRow` and `SubGroupHeaderRow` (internal), used by the list rows and the
overlay. Tokens as in the View layouts. `PlaneatTypography` as is (no font padding, #932 D23). A `CharSequence` that
is an `AnnotatedString` is used as is, otherwise its `toString()`. `ScheduleListLazyItem.kt` changes only the two
header branches.

### D5. Debug dummy list (FR-8, FR-9)
- Library, public: `enum class ScheduleListDebugDummy { None, GroupHeaders }` and `LocalScheduleListDebugDummy`
  (static, default `None`). #963 can add `Forms` (#932 D17).
- `ScheduleListContent` maps the adaptation once, before the implementation branch, with
  `remember(adaptation, dummy)`, keeping `replayStamp`; `Absent` and `None` pass through unchanged.
- Pure, `content`: `withDebugGroupHeaders(items)`: always 8 groups, each a GroupHeader (`Group <n>`, subtitle `Dummy
  group <n>`) and 2 SubGroupHeaders (`Sub group <n>-<m>`); the real plan rows are spread over the 16 sub groups in
  order. The headers wrap the rows from the first plan row to the last one; rows above (headline, headline padding,
  clearable completed) and below (footer form, bottom padding) stay where they are. Without plans the headers go before
  the first footer form or bottom padding, or at the end. The plan row before each inserted header gets `isLineVisible =
  false`, like the last row of a real group. Keys stay schedule ids.
- App: `ScheduleListDebugDummySetting` in `app/src/debug` reads the string extra `scheduleListDummy`
  (`groupHeaders`; `none` or anything else is `None`, any case) from the Activity intent in every `onCreate`, so
  rotation and process death keep it and a launcher start turns it off. `onNewIntent` compares the old and new intent
  before `setIntent` and `MainActivity` recreates when it or the implementation changed. The release object returns
  `None`.

### D6. Maestro flow (verification)
`maestro/flows/d/d1_group_sticky_headers.yaml`: launch clean with the View list, add 6 plans through the footer form
(the Compose footer is empty until #963), relaunch keeping the data with `scheduleListImpl` from the env and
`scheduleListDummy: groupHeaders`, then slow swipes with checks of the `container_stickyHeader` text, a rotation and a
tap on the sticky header. `launch.yaml` passes `scheduleListDummy: none`. Parity checklist D1 becomes `flow`;
id-contract gains the launch argument and the overlay tag.

## Tasks
1. Sticky header functions with tests (none before the first row, header is the first row, partly visible row,
   push-up partway, top equal to the height, next header not visible, empty visible list, a pinned index a frame
   older than the rows).
   - **Verify**: harness `ScheduleListStickyHeaderTest`
2. Dummy list with tests (0, 1 and many plans, with and without HeadlinePadding and trailing rows, line flags, keys
   unique).
   - **Verify**: harness `ScheduleListDebugDummyTest`
3. Header rows, overlay, `LazyColumn` Box and shared overscroll.
   - **Verify**: CI `assembleDebug`
4. Dummy local, `ScheduleListContent` mapping, app debug and release settings, `MainActivity`.
   - **Verify**: CI debug and release builds
5. Maestro flow, launch argument, id-contract and parity checklist.
6. Device prompt: View baseline and Compose run with the dummy list, compare per D12.

## Verification
testStrategy: unit+ui

- Unit: the new tests in `core:component:schedulelist`, also run in a local JVM harness (no Android SDK here);
  `./gradlew :core:component:schedulelist:test` and both builds run on GitHub CI.
- UI: on the reference device from the user's laptop: the new flow on View (baseline recording), then on Compose.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft, after a design review (opus) of the decisions | requirements.md |
| 2026-12-22 | Review round 1: next header searched from the first visible row (a pinned index can be a frame old), one offset function with lambdas, Maestro rotation value and screenshots, note that the Compose tap check needs #954 | Code review |
| 2026-12-22 | CI coverage: the offset function is no longer inline (Jacoco could not see inlined lines); dummy list tests for the remaining branches | CI |
| 2026-12-22 | Review (code, performance): D5 insertion place matches the code; the overlay clips at the list top, keeps its touch node across header kinds and moves on a layer | PR review |
| 2026-12-26 | Device runs: D1 moves the list a little when the pinned header is not found (a header row flush with the top, or the end of the list where the next header pushes the pinned header up) | Device check |
