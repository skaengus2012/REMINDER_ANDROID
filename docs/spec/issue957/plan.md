# Plan: [Task] Port selection mode transition animation (#957)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/957
- Requirements: docs/spec/issue957/requirements.md
- Created: 2026-12-22
- Last Updated: 2026-12-22

## Context/Goals
#955 computes every selection element from one fraction, read only in layout and drawing. This issue animates that
fraction per row, masks the complete button, and fixes the link texts at the target width during the transition.

## Architecture/Design

### D1. PR stack and CI
Branch `feature/issue957` from `feature/issue966` (#1032, on #1031, #1030, #1027, #1026, #1025). The PR base is
`feature/issue966` and the body says it is stacked on #1032. CI runs only for PRs to `master` or `epic/**`, so the base
is `epic/issue932` while CI runs, then goes back. Parent updates come in with a merge commit (conflicts: the
resolve-conflict flow). #958 changes the drag code at the same time, so the drag files are not touched.

### D2. The fraction animation (FR-1, FR-2, FR-7)
An `Animatable` per Content row (`rememberSelectionFraction` in the list), started at
`scheduleListContentSelectionFraction(selectionMode)`; on a change a `LaunchedEffect` keyed by the target animates it
with `tween(250, FastOutSlowInEasing)` when the row is shown in the list, snaps it when the row is composed but not
shown (prefetched, the View's not-attached path; the dragged row counts as shown, since the mirror shows it), snaps
on the effect's first run (a composition paused and resumed across a change was never drawn), and does nothing at the
target
(`scheduleListContentSelectionTransitionOf`). It is read only through the row's `selectionFraction` lambda (layout and
graphics layer), so the row does not recompose every frame.
- First composition: the state starts at its target, so a new row, a row scrolled in (Lazy item reuse resets
  `remember`) and a recreated list show the final state, as the View's `isFirstAnimate` and its not-attached path.
- A change during the transition continues from the current value with a new 250 ms tween; a tween ignores the
  velocity, as `ValueAnimator.ofFloat(current, target)`.
- Compose's `FastOutSlowInEasing` is the cubic (0.4, 0, 0.2, 1), the curve of the View's `FastOutSlowInInterpolator`.
  Compose applies the system animator duration scale, so the D12 10x recording works.
- Where it lives: in the list's `items` block for Content rows of the list copy, passed down as
  `selectionFraction: () -> Float` (a row keeps what it shows in its parameters), so the mirror can read it (D5).
- A prefetched row is an active composition, so without the shown check it would animate off screen and could scroll
  in during the transition; with it, it takes the target at once. A row already scrolling in at the change is shown,
  so it animates, as an attached ViewHolder does.
- The slots are composed from the change itself, not one frame later: #955's `scheduleListContentCompleteShown` and
  `scheduleListContentSelectionShown` read the target mode and the fraction in one derived state, so the row composes
  again only when the fading side has faded out (this replaced #957's own slot rule after the #955 review). Input and
  semantics still follow `selectionMode`, and a slot fading out is hidden from TalkBack (the View's alpha 0 views are
  not focusable either).

### D3. Mask over the complete button (FR-3)
The View's `view_complete_overlay` (`bg_2`, 57 to 96 dp, row top to the line) hides the complete button as it moves
from 5..57 dp to 44..96 dp (the app's 52 dp button, #954); the button is always above the line. So the button's drawing is clipped at the data start:
`scheduleListContentCompleteVisibleWidth(completeStart, buttonSize, dataStart)` = `dataStart − completeStart`,
clamped to 0..buttonSize, from the same rounded start the button is placed at. The clip keeps the start side (the
right side in RTL, from the draw scope's layout direction).

### D4. Link texts at the target width (FR-5, FR-6)
The View locks the link title and url at the width for the target card width while the card animates, then restores
`match_constraint`. So the row always gives the card its target card width (`scheduleListContentLinkCardWidth` with
the target end padding), and the card lays its texts out for that width: their constraints stay the same during the
transition, and Compose skips measuring a child whose constraints did not change and is not dirty.
- The card's parameter becomes `textCardWidth: (() -> Int)?`, the card width the texts are laid out for, since the
  text metrics are the card's. The row width is known only in measure, so the row keeps the target card width in a
  small holder written in its measure just before the card is measured. The lambda changes with the selection mode, so
  the card is measured again on the change frame; a row width change also changes the card's own constraints, except
  mid-transition while the card is capped.
- The View centres the locked texts: `textview_link` has a fixed width between its start (10 dp) and end (6 dp before
  the icon) constraints with the default bias 0.5, and the title follows its start and end. So the text start moves by
  half the difference (entering +15 dp easing to 0, leaving −15 dp, past the card start, easing to 0). The card copies
  it: `scheduleListLinkCardTextStart(cardWidth, textWidth, metrics)`, the offset rounded as ConstraintLayout's direct
  centring (half up when the free space is positive, truncated when negative); equal to the text start when not
  animating, mirrored by `placeRelative` in RTL.
- Intended differences: the View locks at `card width ± 30 dp`, so an interrupted transition locks a wrong width and
  jumps at the end, and at the 500 dp cap it narrows the texts though the card keeps its width. The real target is
  used here. In RTL the View rounds the offset from the left edge and this rounds it from the start, so an odd free
  space can differ by 1 px.
- The thumbnail height is kept from the first measured width (#966, as the View's `RatioLockedHeightImageView`). The
  device check of bcc37c0d found that a row first measured in selection mode (the screen recreated there, e.g. by a
  dark mode switch) kept a height from the narrower card (474 to 444 px), while the View kept its height. So the row
  also gives the card its width outside selection mode (`thumbnailCardWidth`, from the same holder), and the height is
  taken from it in every mode.

### D5. Mirror (FR-9)
The list's `items` block keeps the dragged row's fraction state in one slot (`mutableStateOf<State<Float>?>`), set
while the row is dragged and cleared on dispose only if it still holds the same state; `mirrorContent` reads it, or the
final state without one. The dragged row is pinned, so it stays composed. No drag file changes. The View mirror freezes
the constraints, alphas and translations copied at drag start; following the row is an intended difference under D26.

### D6. Title width and input (FR-5, FR-10)
Unchanged from #955: the title end padding and input follow `selectionMode`.

### D7. RTL (FR-8)
Placement uses `placeRelative` (#955); the mask (D3) mirrors with the layout direction.

### D8. #803 and #805
- #803 (bottom bar icons, selected mark) is merged and in this branch; the Compose list already uses the same
  resources. Nothing to commit; the device prompt checks it.
- #805 (selection mode colors) has no concrete colors, and #803's user decision keeps the selected mark `point_1` for
  every theme. Both are to come after the baseline matches (issue body, D10), which is a device step. Left to the user
  with options in the PR comment.

## Tasks
1. Docs: requirements and plan.
2. Rules with tests (TDD): complete clip, link text start.
3. Row: mask, slot composition, link text card width; card: text start; list: fraction state and mirror slot.
4. Review, CI, decisions comment, device prompt (D12 10x recordings, D25 frame stats).

## Verification
testStrategy: unit+ui
- Unit: rules in `core:component:schedulelist` (JVM harness here, full suite in CI).
- UI: no Compose UI tests (D13); the laptop prompt compares 10x recordings with the View list, checks RTL, scroll-in,
  the mirror and records `dumpsys gfxinfo`.

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-22 | Initial plan | Issue, View code |
| 2026-12-22 | D2 slot composition and prefetch note; D4 text centring and intended differences; D5 one dragged slot instead of a registry | Design review (Opus) |
| 2026-12-22 | D2 snap for rows not shown, TalkBack hides fading slots; D4 rounding as ConstraintLayout | Code review round 1 |
| 2026-12-22 | D2 the dragged row counts as shown; D4 rounding as the direct centring, RTL half pixel note | Code review round 2 |
| 2026-12-22 | D2 first-run snap and fading-side-only reads; D4 lambda wording | GitHub code and performance reviews |
| 2026-12-22 | D2 slot composition from #955's shown rules after merging feature/issue966 | Merge of the #955 review |
| 2026-12-26 | D3 positions with the app's 52 dp button after merging #954's device check fix | Merge of feature/issue966 |
| 2026-12-26 | D4 thumbnail height from the card width outside selection mode | Device check of bcc37c0d |
