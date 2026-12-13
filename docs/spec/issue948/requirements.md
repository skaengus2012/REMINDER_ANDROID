# Requirements Analysis: [Task] Set up Maestro baseline infrastructure and core ScheduleList flows (#948)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/948
- Parent issue: #932 (task list item; not linked as a GitHub sub-issue)
- Labels: Compose
- Created: 2026-12-13
- Last Updated: 2026-12-13
- Analysis Baseline: 2026-12-04T06:06:22Z (issue `updatedAt`; no comments)

## Background and Problem
The schedule list has no UI tests, screenshot tests or Maestro flows. Without a recorded baseline, the Compose list built in #953 onward cannot be shown to behave the same as the current View list (#932 D7, D12).

## Goals
Provide the infrastructure to record and replay the View list's behavior on one physical device, and the first flows for the core areas, so later sub-issues can compare against them.

## Scope
### In Scope
- Everything listed in the issue's Needs: local run setup, gesture scripts, `testTagsAsResourceId` and the id contract, the list-implementation launch argument, the environment record, the parity checklist, and flows for areas A, B and I.
### Out of Scope
- Flows for areas C–H and J–Q, recordings, performance numbers and golden vectors (#951).
- The list-implementation toggle itself (#953); only the launch argument is defined here.
- Shared sync rules (#952).
- Compose UI tests (D13).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | Document how to run Maestro locally on one physical device over adb, with no emulator; flows must not depend on a specific device. | Body (D11, D18) |
| FR-2 | Provide `adb shell input motionevent` gesture scripts for press-and-hold, move, pause and cancel, usable together with the flows. | Body (D13) |
| FR-3 | Enable `testTagsAsResourceId` at the app root. | Body |
| FR-4 | Publish an id contract: View `resource-id` names equal Compose `testTag` names. | Body |
| FR-5 | Define the launch arguments that select the list implementation (consumed once the toggle in #953 exists). | Body, #953 |
| FR-6 | Record the fixed environment: device model, OS, density, font scale, animator scale. | Body (D12) |
| FR-7 | Provide a parity checklist with IDs; each item is marked Maestro / recording / manual / other machine. | Body |
| FR-8 | Provide flows for area A (list update, undo replay), area B (completion toggle) and area I (selection mode, drag-to-select). | Body |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | Flows run against one physical device and stay device-independent (no fixed coordinates or device names in flows). | Body (D11, D18) |
| NFR-2 | Existing builds keep passing (`./gradlew assembleDebug` and the release unit tests in CI). | Repo CI |

## Acceptance Criteria
- [ ] A README explains installing Maestro, connecting one device over adb, and running the flows and gesture scripts.
- [ ] Gesture scripts exist for press-and-hold, move, pause and cancel.
- [ ] `testTagsAsResourceId` is enabled at the app root, and the id contract lists every id the flows use.
- [ ] The launch argument for the list implementation is defined in the contract.
- [ ] An environment-record script prints model, OS, density, font scale and animator scale.
- [ ] The parity checklist lists areas A–Q with IDs and a verification method per item.
- [ ] Flows for areas A, B and I exist.
- [ ] The user has run the flows on the device and they pass. (Needs the phone; see OQ-1.)

## Impact
Confirmed in the code on `epic/issue932` @ `67196cd`:
- App root: `app/src/main/java/com/nlab/reminder/apps/ui/MainActivity.kt` calls `setContent { … PlaneatTheme { PlaneatApp(appState) } }`. No `testTag` or `testTagsAsResourceId` exists anywhere in `app`, `feature` or `core:component:schedulelist`.
- Application id: `com.nlab.reminder`, debug adds `.debug` (`app/build.gradle.kts:26-38`).
- The schedule list appears only in the All screen: `feature/all/impl/.../ui/AllScreen.kt:377` calls `ScheduleListContent(...)`. Selection mode starts from the menu dropdown (`MenuDropdown`, `onSelectionStartClicked`) and ends with the toolbar's complete button; the bottom app bar holds the selected-items actions.
- View ids in `core/component/schedulelist/src/main/res/layout/`:
  - `fragment_schedule_list.xml`: `recyclerview_schedule`
  - `fragment_schedule_list.xml` also has `container_stickyHeader`
  - content item: `layout_clamp`, `layout_content`, `button_complete`, `button_selection`, `view_complete_overlay`, `button_info`, `button_guideTitle`, `edittext_title`, `edittext_note`, `edittext_detail`, `card_link`, `imageview_bg_link_thumbnail`, `textview_title_link`, `textview_link`, `imageview_browser`, `button_dragHandle`, `view_line`; the drag mirror has the same ids except `layout_clamp`
  - clamp: `space_pivot`, `view_btn_details_bg`, `button_details`, `view_btn_delete_bg`, `button_delete`, `layout_dim`
  - forms: `layout_form` and `view_bottomPadding` (footer), `image_completeDeco`, `textview_guideTitle`, `edittext_title`, `edittext_note`, `button_info`, `view_line1`, `view_line2` (form layout)
  - headline and headers: `textview_title`, `textview_title_sub`; Compose-hosted items: `compose_view`
  - Ids repeat across item types (for example `textview_title`), so flows need the parent or index to tell them apart.
- Undo replay: dropping an uncompleted item below a completed one makes `AllReduce` dispatch `ScheduleRestoreRequested`, which bumps `replayStamp` and restores the order (`feature/all/impl/.../AllReduce.kt:63-68, 146-158`). Testing it needs a drag, so area A uses the gesture scripts.
- The app has no debug-only data seeding; `app/src/androidTest/.../InsertDummyDataToDatabaseMacro.kt` is a macro test, not reachable from Maestro.
- Maestro flow files cannot run shell commands, so `adb shell input motionevent` cannot be called from inside a flow; a runner outside Maestro has to sequence flows and gestures (see OQ-2).

## Open Questions
Resolved at Gate 1 (2026-12-13, user approved the recommended answers):
- **OQ-1** This PR delivers every file without a device and references #948 without closing it. The user runs the flows on the phone; fixes from that run land in the same PR or a follow-up before #948 closes.
- **OQ-2** A shell runner per gesture scenario sequences `maestro test` (setup), the gesture script, and `maestro test` (assertion).
- **OQ-3** `testTagsAsResourceId` is enabled in all builds.
- **OQ-4** Each flow clears app state and creates its items through the footer form; no app-side seeding.
- **OQ-5** Files live under `maestro/` at the repository root (`flows/`, `scripts/`, `README.md`, `id-contract.md`, `parity-checklist.md`).
- **OQ-6** The launch argument is `scheduleListImpl` with values `view` / `compose`, passed through `launchApp.arguments`; the app ignores it until #953.
- **OQ-7** The checklist uses areas A–Q as drafted: A list update and undo replay, B completion toggle, C headline and clearable completed, D group and sticky headers, E content item layout, F link card and thumbnail, G inline title and note editing, H timing and tag field, I selection mode and drag-to-select, J drag reorder and mirror, K swipe clamp, L footer and inline form, M focus and IME scroll, N lifecycle, O theme and font scale, P toolbar and bottom app bar alpha and scroll restore, Q performance.

## Conflicts and Notes
No conflicts, since the issue has no comments. "Usable from flows" for the gesture scripts (FR-2) cannot be met literally because flows cannot run shell commands; OQ-2 proposes how to meet its intent.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-13 | Initial draft | Body, parent issue #932 |
| 2026-12-13 | Resolved OQ-1 to OQ-7 with the recommended answers | User (Gate 1) |
| 2026-12-13 | Corrected the View id list in Impact | Review round 1 |
