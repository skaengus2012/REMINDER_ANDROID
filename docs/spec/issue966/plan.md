# Plan: [Task] Render link card and thumbnail in Compose (#966)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/966
- Requirements: docs/spec/issue966/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
Draw the link card in the Compose Content row. Placement and the fixed thumbnail height are pure Kotlin in
`...schedulelist.content`, tested on the JVM; the composables in `ui/content/compose` only read them.

## Architecture/Design

### D1. PR stack and CI
Branch `feature/issue966` from `feature/issue955` (#1031, on #1030, #1027, #1026, #1025). The PR base is
`feature/issue955` and the body says it is stacked on #1031. CI runs only for PRs to `master` or `epic/**`, so the base
is `epic/issue932` while CI runs, then goes back. Parent updates come in with a merge commit (conflicts: the
resolve-conflict flow). #958 works on the same parent at the same time, so the row changes stay to one slot.

### D2. Card layout (FR-2 to FR-6)
`ScheduleListLinkCard` is one custom `Layout`: `clip(RoundedCornerShape(8dp))`, `background(bg2Card)`,
`border(0.5dp, bgLine1)` (the MaterialCardView stroke is drawn over the content, which is not inset). Placement comes
from `scheduleListLinkCardPlacementOf(...)` in pixels, each dp rounded on its own as the View's dimensions are:
| Element | x | y |
|---|---|---|
| Thumbnail (image url only) | 0, full width | 0, fixed height (D4) |
| Link title (title only) | 10 dp, text width | thumbnail bottom (or 0) + 5 dp |
| Url | 10 dp, text width | title bottom + 0.5 dp + 0.5 dp, or thumbnail bottom (or 0) + 8 dp |
| Browser icon (20 dp) | width − 10 dp − 20 dp | centred on the url, half a pixel rounded down as ConstraintLayout |
| Card height | | max(url bottom, icon bottom) + 8 dp |
Title and url are a ConstraintLayout chain, so the title's bottom margin and the url's top margin add up (1 dp). The
text width (card width − 46 dp by default) is an optional parameter of the card, because the View locks the texts to the target width during the
selection transition (`ContentSelectionAnimDelegate`); #957 can pass that width. Title: `titleSmall` bold `content1`,
no line limit; url: `bodySmall` `content2`, one line, end ellipsis; icon `ic_open_browser` tinted `content1`.

### D3. Row slot (FR-1)
`ScheduleListContentRow` gets an optional `linkCard` slot. Its width is `scheduleListContentLinkCardWidth` (#955) with
the link card end padding from the selection geometry, fixed for the measure; its top is the running bottom + 10 dp,
and the line follows its bottom (+15 dp). The fraction is read in measure only when a card exists, since the card width
animates (#957; the View lays out every frame too).

### D4. Fixed thumbnail height (FR-7, FR-11)
`ScheduleListLinkThumbnailHeights`, a plain `HashMap<ScheduleId, Int>` remembered in `ScheduleListLazyContent` and
passed down. The thumbnail's layout asks `heightOf(id, width)`: the stored height, or `(width × 0.35).toInt()` stored
on the first measure with a width above 0 (the View's `RatioLockedHeightImageView`). Kept by schedule id, so the
mirror, which draws the same item, gets the same height, and the item content signature does not change. Not
saveable: a recreated Activity measures again, as the View's new ViewHolders do. Not snapshot state: writing state in
measure would invalidate it, and a stored value never changes. Prefetch and pausable composition run on the main
thread, so a `HashMap` is enough. Ids no longer shown are dropped when a new list is shown.

### D5. Thumbnail loading (FR-6, FR-8)
`coil-compose` 2.7.0 (`coil-kt-compose` in the catalog, same version as the View's `coil`). `AsyncImage` with
`remember(url) { ImageRequest…crossfade(250) }`, `ContentScale.Crop`, and the placeholder and error as
`ic_schedule_link_error` in a small painter that tints it `content2` (AsyncImage's own `colorFilter` would tint the
image too). The painter forwards its intrinsic size and alpha, since the crossfade fades it through alpha. The default
image loader is the app's Hilt loader (`ImageLoaderFactory`).
- The same request instance while the row stays composed: `AsyncImagePainter` restarts only for a different request,
  and the size is resolved once, so selection mode does not reload.
- Scrolled back in: the memory cache is read on `Main.immediate` during the first measure and the crossfade is
  skipped for memory cache results, so there is no placeholder frame.
- Known (same as View): an image decoded for a narrower card is too small for a wider one and loads once from disk.

Verification aid: `NetworkModule` takes an optional `EventListener.Factory` (`@BindsOptionalOf`); the debug app
provides one that logs start, success with its data source, error and cancel with Timber (`PlaneatImage` tag).

### D6. Accessibility and tags (FR-9, FR-10)
`clearAndSetSemantics { testTag = "card_link"; contentDescription = open_link }`: one element, no role and no click
(#932 D2). Its children have no tags in a dump; `maestro/id-contract.md` lists them as View-only.

### D7. Mirror
The mirror is the same row, so it shows the same card; its thumbnail request is a memory cache hit. The scale while
dragging is #958 (`imageUrl != null`).

## Tasks
1. Docs: requirements and plan.
2. Card placement rules and the fixed height holder with tests (TDD).
3. Card composable, thumbnail, row slot, list plumbing, catalog dependency.
4. Debug Coil EventListener; id-contract.
5. Review, CI, decisions comment, device prompt.

## Verification
testStrategy: unit+ui
- Unit: placement rules and height holder in `core:component:schedulelist` (JVM harness here, full suite in CI).
- UI: no Compose UI tests (D13); the laptop prompt checks parity, the fixed height, the request log, flicker and
  TalkBack on the device.

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial plan after the design review | Design review (Opus) |
| 2026-12-22 | D2: the card takes the text width as an optional parameter; the icon centre rounds half up | Code review round 1 |
