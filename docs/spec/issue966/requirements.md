# Requirements Analysis: [Task] Render link card and thumbnail in Compose (#966)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/966
- Parent issue: #932 (task list item 20)
- Depends on: #954 (Content row, Draft PR #1027); stacked on #955 (selection layout, Draft PR #1031)
- Labels: none
- Created: 2026-12-22
- Last Updated: 2026-12-22
- Analysis Baseline: issue body as of 2026-12-22 (no comments); #932 body as of 2026-12-22; View code on
  `feature/issue955` (`layout_schedule_adapter_item_content.xml`, `RatioLockedHeightImageView`, `ContentViewHolder`,
  `ImageViewLoaders.bindImageAsync`, `NetworkModule.provideImageLoader`)

## Background and Problem
A schedule with a link shows a card under its texts in the View row: an optional thumbnail, the link title and the
url with a browser icon. The Compose row (#954, #955) has no card yet; #955 left the card's width and end rules.

## Goals
The Compose row shows the same link card as the View row, loads the thumbnail with Coil without extra requests or
flicker, keeps the thumbnail height fixed per schedule, and TalkBack reads the card as one "Open link" element.

## Scope
### In Scope
- The card, its thumbnail, link title, url and browser icon, and its place in the row.
- Thumbnail loading with `coil-compose` (placeholder, error, crossfade) and the fixed thumbnail height.
- A debug-only Coil `EventListener` to count requests on the device.
- Accessibility of the card; test tags; the drag mirror showing the same card.
### Out of Scope
- Opening the link on a click (#932 D2: port without click actions).
- Thumbnail scale while dragging (#958) and the card width animation (#957).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | The card shows when the schedule has a link, 10 dp below the last row text, from 57 dp to the link card end (20 dp, 50 dp in selection mode), at most 500 dp wide and kept at the start. | Body; View layout; #955 |
| FR-2 | The card has 8 dp corners, a 0.5 dp `bg_line_1` stroke over its content, a `bg_2_card` background and 8 dp bottom padding. | Body; View layout |
| FR-3 | The link title shows only when the metadata has one: 14 sp bold `content_1`, 5 dp below the thumbnail (or the card top), as wide as the url. | Body; View layout |
| FR-4 | The url shows on one line with an end ellipsis, 12 sp `content_2`, 10 dp from the start and 6 dp before the icon; 0.5 dp below the title (the title keeps a 0.5 dp bottom margin), 8 dp below the thumbnail (or the card top) without a title. | Body; View layout |
| FR-5 | The browser icon is 20 dp, 10 dp from the end, centred on the url, tinted `content_1`; the card grows to hold it. | View layout |
| FR-6 | The thumbnail shows only when the metadata has an image url: full card width, `bg_placeholder_1` behind it, centre crop. While loading and on error it shows `ic_schedule_link_error` tinted `content_2`. A first load fades in over 250 ms. | Body; `ContentViewHolder` |
| FR-7 | The thumbnail height is 35 % of the first measured width, kept per schedule, and does not change after scrolling out and in or after selection mode changes. | Body; `RatioLockedHeightImageView` |
| FR-8 | A row that stays composed never requests the same url again (recomposition, completion or selection changes); a row scrolled back in shows the cached image without a placeholder frame or a fade. | Body |
| FR-9 | TalkBack reads the card as one element labelled "Open link"; the texts, thumbnail and icon are not separate elements. | Body; View label (`contentDescription`). The View leaves its link title and url accessible (`blocksDescendants` blocks input focus only), so this is an intended difference. |
| FR-10 | The card carries the View id `card_link` as its test tag. | `maestro/id-contract.md` |
| FR-11 | The drag mirror shows the same card with the same thumbnail height. | #932 D26; #956 |

## Non-Functional Requirements
| ID | Category | Requirement | Measure |
|----|----------|-------------|---------|
| NFR-1 | Parity | Static card matches the View card (D12; vertical text metrics per D23). | ±1 dp horizontal bounds of `card_link` on the reference device |
| NFR-2 | Testability | Card placement and the fixed height are pure Kotlin with unit tests. | Tests in `core:component:schedulelist` |
| NFR-3 | Extensibility | #957 animates the card width without changing the card rules; #958 edits the row in parallel. | Row change limited to one slot |
| NFR-4 | Visibility | Everything new stays `internal` or `private`. | Code review |
| NFR-5 | Clock | No `SystemClock`, `Clock` or time values. | Code review |
| NFR-6 | Dependencies | `coil-compose` from the version catalog, same Coil 2 version as the View list. | `libs.versions.toml` |

## Constraints
- No Android SDK in the authoring environment: pure logic runs in a JVM harness; the full build and tests run in CI.
- No Compose UI tests (D13); device checks run from the user's laptop.

## Dependencies
- #954 row, #955 link card width and end rules, #956 mirror, the app's Hilt `ImageLoader`.

## Risks
| Risk | Impact | Mitigation |
|------|--------|------------|
| coil-compose 2.7.0 is built against an older Compose | Runtime `NoSuchMethodError` not caught by unit tests | Uses stable public APIs only; the laptop check opens a list with thumbnails |
| A bitmap decoded for a narrower card is too small for a wider one | One disk load with a fade after leaving selection mode or rotating | Same as the View (`ViewSizeResolver`); excluded from the no-flicker check |
| Compose text has no font padding (D23) | Cards a few dp shorter | Compare horizontal bounds; vertical values recorded only |

## Acceptance Criteria
- [ ] The card matches the View card with and without a title and a thumbnail.
- [ ] The thumbnail height stays the same after scrolling out and in and after selection mode changes.
- [ ] The debug log shows no new request while a row stays composed, and a memory cache hit when it scrolls back in.
- [ ] TalkBack reads "Open link" once per card.

## Open Questions
- None blocking. Decisions taken in autonomous mode are listed in `plan.md` and the PR decisions comment.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial draft | Issue, #932, View code, design review |
| 2026-12-22 | FR-9 source corrected: the View's texts stay accessible | Code review on #1032 |
