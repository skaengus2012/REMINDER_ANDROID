# Plan: [Task] Add LazyColumn ScheduleList skeleton with debug toggle (#953)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/953
- Requirements: docs/spec/issue953/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
Add the Compose list next to the View list behind `LocalScheduleListImplementation`, with every list-level behaviour
of the View list (FR-10 to FR-14, FR-16, FR-17) and temporary rows, so #954 onward only add row content. Logic that is
not a composable is pure Kotlin in `...schedulelist.content` and tested on virtual time.

## Architecture/Design

### D1. Switch (FR-1 to FR-4)
- `ScheduleListImplementation { View, Compose }` and `LocalScheduleListImplementation =
  staticCompositionLocalOf { View }` (public, `ui/content`). Static, because the value changes only through
  `recreate()`.
- `ScheduleListContent(...)` builds the wrapper modifier once (cutout start/end, `imePadding`, `navigationBarsPadding`
  when `listBottomScrollPadding` is 0) on a `Box`, then `key(implementation) { when (...) }`: the existing
  `AndroidFragment` code moves unchanged into a private `ScheduleListFragmentContent`, and the Compose branch calls
  `ScheduleListLazyContent`.
- App: `ScheduleListImplementationSetting` exists twice with the same signature, in `app/src/debug` and
  `app/src/release`. Debug reads the string extra `scheduleListImpl` (`view` / `compose`, any case; the name the #948 Maestro
  flows already pass, `maestro/id-contract.md`):
  in `onCreate` only when `savedInstanceState == null` (after `recreate()` the old launch intent is still there and
  must not undo a change), and in `onNewIntent` after `setIntent`. A value is saved with `commit()` (the process can be
  killed right after) and `onNewIntent` returns whether it changed, so `MainActivity` calls `recreate()` only then
  (no loop). Release ignores the intent and returns `View`.
- Device command: `adb shell am start -S -n com.nlab.reminder.debug/com.nlab.reminder.apps.ui.MainActivity
  --es scheduleListImpl compose` (`-S` goes through `onCreate`; on a running task the standard launch mode
  delivers no new intent unless `--activity-single-top`). Maestro `launchApp` with `clearState` starts a new process and passes the extra, so every flow
  sets the list it runs on (`-e SCHEDULE_LIST_IMPL=compose`, default `view`).

### D2. Item keys and content types (FR-5)
`scheduleListItemKeys(items): List<String>` and `scheduleListItemContentType(item)` in `content`:
- Content: `Content:<rawId>`; GroupHeader: `GroupHeader:<title>:<n>`; SubGroupHeader:
  `SubGroupHeader:<title.toString()>:<n>`; Form: `Form:<n>`; Headline, HeadlinePadding, ClearableCompletedSubHeadline,
  FooterForm, BottomAppbarPadding: the type name.
- `n` is how many earlier rows had the same type and title, not the list position, so a key stays the same when
  unrelated rows are added or removed (keeps scroll anchoring and `animateItem` correct).
- A repeated schedule id (DiffUtil allows it, `LazyColumn` would crash) gets `#<n>` appended.
- Content type is the row type, so compositions are reused only between rows of the same kind.

### D3. Displayed items (FR-10, FR-11, FR-14)
`Flow<ScheduleListItemsAdaptation>.toScheduleListDisplays(replayDelay = 500 ms)` in `content`:
- Same duplicate filter as the View list (same stamp and equal items).
- `Absent` → hidden. `Exist` → shown; when its `replayStamp > 0` and something is already shown, it is emitted after
  `replayDelay` with `restoreScrollPosition = true`; a newer adaptation cancels the wait (`mapLatest`).
- When the caller shows nothing yet the delay is skipped (intended difference: after a rotation right after an
  undo the View list stays blank for 500 ms; there is nothing to revert). The caller passes `isShown` from its own
  state, so the answer survives a re-collection after returning from the background.
- The composable collects it only while STARTED (as `flowWithLifecycle` does in the View list). For a restore it reads
  `firstVisibleItemIndex` and offset, applies the items and calls `requestScrollToItem(index, offset)` in the same
  frame, so the list neither jumps for a frame nor starts a scroll (which would flash the scrollbar). The View list
  keeps only the index; keeping the offset too is an intended difference.
- `rememberLazyListState()` sits inside `key(implementation)` but above the hidden branch, and the `LazyColumn` is not
  composed while hidden: measuring it with 0 items would reset the restored index to 0.
- #956 adds the wait for a running drag before items are applied (the View list's `stopDragging`); a TODO marks the place.

### D4. Toolbar values (FR-12)
Pure functions: `titleVisible = itemCount > 0 && firstVisibleIndex > 0`; `backgroundAlpha = 0` at index 0,
`offset / size` of the HeadlinePadding row at index 1 (clamped to 0..1), `1` after that. The composable writes them
to `ScheduleListToolbarState` while STARTED.

### D5. Bottom app bar alpha (FR-13)
- Target, pure: hidden or viewport not measured or no visible rows → `null` (no change); no items → `0`; otherwise
  `1` when `canScrollForward`, else `0`. Computed from the rows the list shows (not an adaptation still waiting in the
  replay delay).
- Driver, pure and suspend: the first non-null target is set at once; a later different target is animated from the
  current value, a newer target cancels the running animation. The driver restarts on every STARTED, so the value
  snaps after returning from the background, as in the View list.
- The animation is Compose `animate(...)` with `tween(300)` and the curve of `AccelerateDecelerateInterpolator`
  (`cos((t + 1)π) / 2 + 0.5`), the default of the View list's `ValueAnimator`. It runs on the frame clock.

### D6. Scrollbar (FR-16)
- `drawWithContent` on the `LazyColumn`; reading the layout info there invalidates only drawing.
- Geometry, pure (`content`), as RecyclerView's smooth scrollbar and the platform scrollbar drawable: only rows that
  cross `[0, viewportHeight − bottomContentPadding)` count; `extent = min(space, lastEnd − firstStart)`;
  `range = laidOutArea / laidOutCount × itemCount`; `offset = round(firstIndex × average + (0 − firstStart))`;
  track = list height − bottom content padding; thumb length `max(round(track × extent / range), 2 × thickness)`;
  thumb offset `round((track − length) × offset / (range − extent))`, clamped; no thumb when `range ≤ extent`.
- 4 dp thick, square, `bgLine1`, at the end edge (left in RTL).
- Visibility, pure flow: shown while `isScrollInProgress`; after it stops, hidden after `delay(300 ms)`; the
  composable fades out over 250 ms (linear) and shows at once. These are the platform defaults.
- Not replicated: a possible short show when the View list first appears (`initialAwakenScrollBars`); checked on the
  device and listed.

### D7. Shared sync (FR-17)
- `ScheduleListUserInteractionSync` is remembered in the Compose branch with a `rememberCoroutineScope()` scope, so it
  survives Absent → Exist.
- The completion and selection sets come from the newest adaptation's items (as the View list), through a pure
  `scheduleListUserInteractionOf(items)` that the Fragment uses too (moved out of the Fragment, no behaviour change);
  fed while STARTED.
- `forwardCompletionUpdates(consumers)` and `forwardSelectionUpdates(started = lifecycle STARTED, consumers)` as in
  the Fragment; the consumers come from `rememberUpdatedState` through `snapshotFlow`.

### D8. Rows (FR-6 to FR-9)
- Headline: `titleXlarge`, colour point1/2/3 by theme, `horizontal_padding_medium` start and end.
- HeadlinePadding: `Spacer(15.dp)`; BottomAppbarPadding: `Spacer(BottomAppbarDefaults.Height)`.
- ClearableCompletedSubHeadline: the composable moves from the ViewHolder file to `ClearableCompletedScheduleItem.kt`
  (internal) and both lists call it.
- Content: temporary title row (`bodyLarge`, `content1`, horizontal medium padding, 12 dp vertical). Group headers:
  title only. Forms: empty (zero height).
- Every row: `Modifier.animateItem()`.

### D9. Item-local state lifetimes (FR-15)
`LazyColumn` gives each key its own saveable state, so `rememberSaveable` inside a row comes back after scrolling
away and after a rotation; `remember` does not.

| State | Issue | Proposal | Reason |
|-------|-------|----------|--------|
| ClearableCompleted pressed colour | #953 | `remember` (interaction source) | Lasts only while pressed |
| Selection mode transition progress | #957 | `remember` | Derived from `multiSelectionEnabled`; restarts from the current mode |
| Swipe offset and open clamp | #960 | `remember` | The View list closes clamps on re-attach; a saved open clamp would come back unexpectedly |
| Drag state and mirror | #956, #958 | list-level `remember` | A drag cannot survive a configuration change |
| Drag-to-select range | #959 | list-level `remember` | Same as drag |
| Title, note and detail text while editing | #961, #962 | `rememberSaveable` keyed by the row key | Typed text should survive scrolling away (D22) and rotation; decide finally in #961 |
| Focus | #961 | not saved | Focus cannot be saved; editing ends on rotation as in the View list |
| Inline and footer form input | #963 | `rememberSaveable` | Same as editing; note that `Form:<n>` follows the n-th form, so #963 should key a form by the header above it |
| Link thumbnail load state | #966 | `remember` | Reloaded from the cache |

## Tasks
1. Keys and content types with tests (unique keys, repeated titles, repeated ids, CharSequence titles, stable keys
   when an unrelated row is added).
   - **Verify**: harness `ScheduleListItemKeysTest`
2. Display flow with tests (hidden, shown, first display without delay, replay delay and restore flag, newer
   adaptation cancels the wait, duplicates filtered).
   - **Verify**: harness `ScheduleListDisplaysTest`
3. Toolbar values, bottom app bar target, driver and easing with tests.
   - **Verify**: harness `ScheduleListToolbarValuesTest`, `ScheduleListBottomAppbarAlphaTest`
4. Scrollbar geometry and visibility with tests.
   - **Verify**: harness `ScheduleListScrollbarTest`
5. `scheduleListUserInteractionOf` with tests; Fragment uses it.
   - **Verify**: harness `ScheduleListUserInteractionOfTest`
6. Composables: switch, wrapper, `ScheduleListLazyContent`, rows, scrollbar modifier, shared ClearableCompleted;
   `lifecycle-runtime-compose` dependency.
   - **Verify**: CI `assembleDebug`, `jacocoTestReportRelease`
7. App: debug and release `ScheduleListImplementationSetting`, `MainActivity` wiring.
   - **Verify**: CI debug and release builds
8. Device prompt: toggle, rotation, replay, toolbar, bottom app bar, scrollbar, #948 baseline still passes on View.

## Verification
testStrategy: unit+ui

- Unit: the new tests in `core:component:schedulelist`. No Android SDK here, so they also run in a local JVM harness
  built from the same sources; `./gradlew :core:component:schedulelist:test` and both builds run on GitHub CI.
- UI: on the reference device, from the user's laptop: the #948 baseline with the View list (default), then the
  Compose list checks above (no Compose UI tests, D13).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft, after a design review (opus) of the decisions | requirements.md |
| 2026-12-22 | Review round 1: `isShown` from the caller, duplicate check on `Dispatchers.Default`, scrollbar alpha driven by an `Animatable` so scrolling does not recompose, toolbar item count from the shown items | Code review |
| 2026-12-22 | Extra renamed to `scheduleListImpl`, the name in the Maestro launch contract | Self check |
| 2026-12-22 | Review round 2: no restore when the same rows come again; `isShown` documented as best effort | Code review |
