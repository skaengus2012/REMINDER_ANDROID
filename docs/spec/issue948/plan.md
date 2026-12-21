# Plan: [Task] Set up Maestro baseline infrastructure and core ScheduleList flows (#948)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/948
- Requirements: docs/spec/issue948/requirements.md
- Created: 2026-12-13
- Last Updated: 2026-12-13

## Context/Goals
Give the View schedule list a replayable baseline on one physical device: run setup, gesture scripts, stable ids, an environment record, a parity checklist, and flows for areas A, B and I. Everything is written without a device in this PR (OQ-1); the user runs it on the phone.

## Requirements
FR-1 to FR-8 and NFR-1 to NFR-2 of [requirements.md](requirements.md), with the Gate 1 answers to OQ-1 to OQ-7.

## Architecture/Design
- **Layout** (`maestro/` at the repository root):
  ```
  maestro/
  ├── README.md               # install, device setup, how to run, fixed environment
  ├── id-contract.md          # View resource-id = Compose testTag, launch arguments
  ├── parity-checklist.md     # areas A–Q, item IDs, verification method per item
  ├── flows/
  │   ├── common/             # subflows: launch, open All, add items, show completed
  │   ├── a/ b/ i/            # area flows; a gesture scenario is a folder with setup.yaml, gesture.sh, assert.yaml
  └── scripts/
      ├── env-record.sh       # prints model, OS, size, density, locale, font scale, animation scales, long-press delay
      ├── bounds.sh, bounds.py # element center or edges from `uiautomator dump` by id, text, row text, index
      ├── gesture.sh          # motionevent DOWN/MOVE/pause/UP/CANCEL primitives
      ├── run-scenario.sh     # runner: setup flow -> gesture -> assert flow (OQ-2)
      ├── run-baseline.sh     # runs every flow and scenario, records the environment, prints a summary
      └── test/               # bounds test on a saved hierarchy fixture, gesture dry-run test
  ```
- **App ids**: turn `testTagsAsResourceId` on once in `MainActivity` with `LocalTestTagsAsResourceId` from `core:androidx:compose:ktx`, and apply it with `Modifier.testTagsAsResourceId()` on the `NavDisplay` modifier in `PlaneatApp` (no extra layout node, all builds, OQ-3). A Popup, Dialog or bottom sheet is a separate window, so `PlaneatDropdownMenu`, `PlaneatDialog` and `BasePlaneatBottomSheet` apply the same modifier inside their window, and screens do not set the flag themselves.
- **Compose controls the flows need**: the list itself keeps its View ids. Outside the list, flows need stable selectors that do not depend on the device language, so add `testTag`s to only these controls: the Home "All" category, the schedule list toolbar menu, selection-complete and edit-complete buttons, and the All menu's "Select plans" and completed-visibility items. Edit complete saves a plan from the footer form, and the completed-visibility item shows completed plans, which start hidden after `clearState`. Tag names are `<namespace>:<camelCaseName>` (for example `scheduleList:toolbarMenu`) and are listed in `id-contract.md`.
- **Data**: every flow starts with `launchApp: clearState: true` and `arguments: { scheduleListImpl: ${SCHEDULE_LIST_IMPL} or view }`, opens All, and adds its items through the footer form (OQ-4, OQ-6). Item titles are fixed strings (`A1-1`, …) so flows can find rows by text.
- **Device independence**: flows use ids and the fixed titles only; gesture coordinates come from `bounds.sh` at run time, never from constants (NFR-1).
- **Flows in this PR** (area IDs from the checklist):
  - A1 adding items through the footer form updates the list in order.
  - A2 undo replay: dragging an uncompleted item below a completed one restores the original order (runner + gesture).
  - B1 tapping the complete button marks the item complete, and tapping again reverts it.
  - I1 entering and leaving selection mode from the menu and toolbar.
  - I2 tapping selection buttons selects and deselects items.
  - I3 drag-to-select across rows with a held move (runner + gesture).
- Commits: `Docs #948 - …` for spec and Maestro docs, `Implement #948 - …` (with body) for app tags, scripts and flows.

## Tasks
1. Add `testTagsAsResourceId` to the `NavDisplay` modifier in `PlaneatApp`.
   - **Verify**: CI "Build check (debug)" and "Build check (release)" pass.
2. Add `testTag`s to the Home "All" category, the toolbar menu, selection-complete and edit-complete buttons, and the "Select plans" and completed-visibility menu items; enable `testTagsAsResourceId` inside the dropdown popup content.
   - **Verify**: CI build checks pass; the tag strings in code match `id-contract.md`.
3. Write `scripts/bounds.sh` (id, text, row text and index -> center `x y` or edges from a `uiautomator dump` XML; parsing in `bounds.py`) with a fixture-based test in `scripts/test/`.
   - **Verify**: `bash maestro/scripts/test/bounds_test.sh` passes; `bash -n` passes on all scripts.
4. Write `scripts/gesture.sh` with `hold`, `move`, `pause` and `cancel` built on `adb shell input motionevent`, and `scripts/env-record.sh`.
   - **Verify**: `bash -n` passes; `scripts/test/gesture_test.sh` checks the dry-run output for drag, hold, cancel and the down, move and up parts and rejects bad arguments.
5. Write `scripts/run-scenario.sh`, which runs a scenario folder's `setup.yaml`, `gesture.sh`, then `assert.yaml`, and stops on the first failure; and `scripts/run-baseline.sh`, which runs all six and prints a summary.
   - **Verify**: `bash -n` passes; dry-run prints the three steps in order.
6. Write the common subflows and the A1, A2, B1, I1, I2 and I3 flows.
   - **Verify**: every YAML file parses (`python3 -c 'import yaml…'`), and every id and tag used in flows appears in `id-contract.md`.
7. Write `README.md`, `id-contract.md` (View ids, Compose tags, `scheduleListImpl`) and `parity-checklist.md` (A–Q with IDs and Maestro / recording / manual / other-machine marks; full items for A, B, I and placeholder items for the #951 areas).
   - **Verify**: each checklist item has an ID and a method; the README commands match the script names.
8. Run the flows on the phone and record the environment. (User; needs the device.)
   - **Verify**: all six scenarios pass on the device, and the `env-record.sh` output is saved in `maestro/README.md`.

## Verification
testStrategy: unit+ui

- Unit: the `bounds.sh` fixture test and `bash -n` on every script; YAML parse and id cross-check for flows. `app` has no unit test source set, so the Kotlin changes are verified by the CI build checks.
- UI: this environment has no device, so the automated UI QA step is skipped and marked as a manual check. The UI check is task 8: the user runs the six scenarios on the phone (OQ-1).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-13 | Initial draft | requirements.md (Gate 1 approved) |
| 2026-12-13 | Added the edit-complete and completed-visibility tags, scenario folders, `bounds.py`, `run-baseline.sh` and the gesture test | Implementation |
| 2026-12-13 | Added `down`/`move`/`up` gesture parts and a mid-drag check to A2, dump retries in `bounds.sh`, long-press delay and locale in the environment record | Review round 1 |
| 2026-12-18 | Moved the `testTagsAsResourceId` switch into `core:androidx:compose:ktx` (CompositionLocal set in `MainActivity` plus a modifier), applied inside the design system popups | PR #988 review |
| 2026-12-19 | Renamed the modifier to `Modifier.testTagsAsResourceId()`, named like the standard `Modifier.testTag` | PR #988 review |
| 2026-12-19 | Moved `LocalTestTagsAsResourceIdEnabled` and `Modifier.testTagsAsResourceId()` into the `...compose.ui.semantics` package of `core:androidx:compose:ktx` | PR #988 review |
| 2026-12-19 | Renamed the CompositionLocal to `LocalTestTagsAsResourceId` | PR #988 review |
| 2026-12-19 | Tag naming line matches `<namespace>:<camelCaseName>`; B1 checks the un-completion is saved; runners pass `ANDROID_SERIAL` to Maestro; minimum Android 12 | PR #988 review |
