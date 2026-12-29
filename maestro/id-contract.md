# Schedule list id contract

The Maestro flows find elements by id. This file lists every id they may use, so the
View list and the Compose list (#953 onward) can be driven by the same flows.

## Rules
- A Compose element that replaces a View element uses the View's `resource-id` name as its
  `testTag` (for example the Compose complete button is tagged `button_complete`).
- Any other Compose test tag is `<namespace>:<camelCaseName>`, where the namespace names the
  screen or component (for example `home:categoryAll`, `scheduleList:toolbarMenu`). The tag is
  written inline in `Modifier.testTag("...")`; there are no tag constants.
- `testTagsAsResourceId` is on for the whole app (all builds). `MainActivity` turns it on once
  with `LocalTestTagsAsResourceId` (`core:androidx:compose:ktx`), and
  `Modifier.testTagsAsResourceId()` applies it at the `PlaneatApp` root. A popup, dialog
  or bottom sheet is a separate window and does not inherit it, so `PlaneatDropdownMenu`,
  `PlaneatDialog` and `BasePlaneatBottomSheet` apply the same modifier inside their window.
  A `ComposeView` inside a View (for example `ComposeViewItemBinding` in the list) has its own
  semantics tree and does not inherit it either, so a tag inside one needs the modifier on its
  content root.
- On the device a View id is reported as `<package>:id/<name>` and a Compose tag as the bare
  tag. Flows match View ids with `"(.*:id/)?<name>"` so the same selector keeps matching
  after an element moves to Compose. `scripts/bounds.sh --id <name>` accepts both forms.
- An id that repeats across item types (`textview_title`, `edittext_title`, `button_info`)
  is told apart by its parent (`childOf`) or the row's text, never by screen position.
- Changing or removing an id listed here needs the flows and this file updated in the same change.

## Compose test tags (outside the list)
| Tag | Element | Set in |
|-----|---------|------------|
| `home:categoryAll` | Home, "All" category card | `feature/home/impl/.../ui/HomeScreen.kt` |
| `scheduleList:toolbarMenu` | Schedule list toolbar, menu (more) button | `core/component/schedulelist/.../ui/toolbar/ScheduleListToolbar.kt` |
| `scheduleList:toolbarSelectionComplete` | Toolbar complete button shown in selection mode | same |
| `scheduleList:toolbarEditComplete` | Toolbar complete button shown while a list field has focus | same |
| `all:menuSelect` | All menu, "Select plans" item (popup) | `feature/all/impl/.../ui/AllScreen.kt` |
| `all:menuCompletedVisibility` | All menu, show or hide completed item (popup) | same |
| `scheduleList:dragMirror` | Compose list: the drag mirror, drawn by the app-level overlay while a plan is dragged (#956) | `core/component/schedulelist/.../ui/content/compose/ScheduleListDragOverlay.kt` |

## Compose test tags in the list
| Tag | Element | Set in |
|-----|---------|------------|
| `container_stickyHeader` | The sticky header (same name as the View container, which holds the View sticky header) | `core/component/schedulelist/.../ui/content/compose/ScheduleListStickyHeaderOverlay.kt` |

Group and sub group header texts carry the View ids `textview_title` and `textview_title_sub`
(`.../ui/content/compose/ScheduleListGroupHeaders.kt`). The sticky header draws the same rows, so a flow tells a
pinned header from a list row by `childOf: container_stickyHeader`.

## View ids in the schedule list
From `core/component/schedulelist/src/main/res/layout/` (guidelines left out).

| Layout | Ids |
|--------|-----|
| `fragment_schedule_list` | `recyclerview_schedule`, `container_stickyHeader` |
| `layout_schedule_adapter_item_compose_view` | `compose_view` |
| `layout_schedule_adapter_item_content` | `layout_clamp`, `layout_content`, `button_complete`, `button_selection`, `view_complete_overlay`, `button_info`, `button_guideTitle`, `edittext_title`, `edittext_note`, `edittext_detail`, `card_link`, `imageview_bg_link_thumbnail`, `textview_title_link`, `textview_link`, `imageview_browser`, `button_dragHandle`, `view_line` |
| `layout_schedule_adapter_item_content_clamp` | `space_pivot`, `view_btn_details_bg`, `button_details`, `view_btn_delete_bg`, `button_delete`, `layout_dim` |
| `layout_schedule_adapter_item_content_mirror` | `layout_content`, `button_complete`, `button_selection`, `view_complete_overlay`, `button_info`, `button_guideTitle`, `edittext_title`, `edittext_note`, `edittext_detail`, `card_link`, `imageview_bg_link_thumbnail`, `textview_title_link`, `textview_link`, `imageview_browser`, `button_dragHandle`, `view_line` |
| `layout_schedule_adapter_item_footer_form` | `layout_form`, `view_bottomPadding` |
| `layout_schedule_adapter_item_form` | `image_completeDeco`, `textview_guideTitle`, `edittext_title`, `edittext_note`, `button_info`, `view_line1`, `view_line2` |
| `layout_schedule_adapter_item_headline` | `textview_title` |
| `layout_schedule_adapter_list_group_header_default` | `textview_title`, `textview_title_sub` |
| `layout_schedule_adapter_list_group_header_sub_default` | `textview_title` |

## Compose list rows
The Compose Content row (#954) tags its elements with the View ids: `layout_content`, `button_complete`,
`edittext_title`, `edittext_note`, `edittext_detail`, `view_line`, and `button_info` while the row is focused (#961).
In selection mode (#955) the row has `button_selection` and `button_dragHandle`, and no `button_complete`; outside
selection mode it has neither of the two. Compose reports a `selected` semantics as `checked` (isChecked) for every
role but a tab, where the View reports `selected` (isSelected), so a flow reads a row button's state through
`flows/common/wait_row_button_state.yaml`, which checks `selected` on the View list and `checked` on the Compose list
(I2 and I3 use it; B1 and A2 read the complete button and still read `selected` until #965 moves them).
The row does not merge its semantics, so the fields stay children of `layout_content` for `childOf`.
A schedule with a link has `card_link` (#966). TalkBack reads the card as one "Open link" element, so its children
are not in a dump: `imageview_bg_link_thumbnail`, `textview_title_link`, `textview_link` and `imageview_browser` are
View-only ids, and the card's texts can only be checked on a screenshot.
While a plan is dragged (#956), the mirror is the same row inside `scheduleList:dragMirror`, with the same tags,
and the row in the list is hidden from accessibility, so a dump shows one copy of each id: the mirror's.

The Compose forms (#963) use the form layout ids: the footer form is `layout_form` with the form's ids inside it
(`image_completeDeco`, `edittext_title`, `edittext_note` while the note shows, `button_info` while the form is
focused, `view_line1` or `view_line2`) and `view_bottomPadding` next to it while focused; an inline form has the same
ids and no root id, as in the View. `textview_guideTitle` has no Compose element.

Notes:
- The content mirror layout only exists while a plan is being dragged.
- `layout_form` is the footer form at the end of the list; its children use the form layout ids.
- Items drawn by `compose_view` live in their own composition inside the RecyclerView, so the
  root `testTagsAsResourceId` does not reach them. Set it inside that content before a flow
  needs one of its tags.

## Ids the baseline flows use
`home:categoryAll`, `scheduleList:toolbarMenu`, `scheduleList:toolbarSelectionComplete`,
`scheduleList:toolbarEditComplete`, `all:menuSelect`, `all:menuCompletedVisibility`,
<<<<<<< HEAD
`recyclerview_schedule`, `layout_form`, `layout_content`, `edittext_title`,
`button_complete`, `button_selection`, `button_dragHandle` (Compose list device checks, #955),
`container_stickyHeader`.
||||||| 72caec70
`recyclerview_schedule`, `layout_form`, `layout_content`, `edittext_title`,
`button_complete`, `button_selection`.
=======
`recyclerview_schedule`, `layout_form`, `layout_content`, `edittext_title`, `edittext_detail`,
`button_complete`, `button_selection`.
>>>>>>> origin/feature/issue951-tag-focus

## Launch arguments
| Argument | Values | Default | Read by |
|----------|--------|---------|---------|
| `scheduleListImpl` | `view`, `compose` | `view` | The debug list toggle from #953 (`ScheduleListImplementationSetting` in `app/src/debug`). The debug app saves the value and keeps it until another value or a data clear; a release build ignores it and always shows the View list. |
| `scheduleListDummy` | `none`, `groupHeaders` | `none` | The debug dummy list from #967 (`ScheduleListDebugDummySetting` in `app/src/debug`). `groupHeaders` adds 8 group headers with 2 sub group headers each and spreads the plans over them, in both lists. Read from the launch intent only, not saved; a release build ignores it. |

`flows/common/launch.yaml` passes `scheduleListImpl` from the `SCHEDULE_LIST_IMPL` env value
(`maestro test -e SCHEDULE_LIST_IMPL=compose`), and passes `view` when it is not given. It always
passes `scheduleListDummy: none`; `flows/d/d1_group_sticky_headers.yaml` relaunches with `groupHeaders`.

## Debug seed receiver
| Component | Action | Extra | Read by |
|-----------|--------|-------|---------|
| `com.nlab.reminder.apps.maestro.MaestroSeedReceiver` (debug only, DUMP permission) | `com.nlab.reminder.debug.action.MAESTRO_SEED` | `fixture`: `tags`, `many` | `scripts/seed.sh` |

The fixtures' plan titles (`H-TAG`, `H-TIME`, `M-01`...) and tag names (`alpha`, `beta`, `gamma`)
are part of this contract: the H and M flows find rows and check text by them.

## View and Compose differences the flows must handle
- The complete button reports its state as `selected` in the View list and as `checked` in the
  Compose list (`toggleable` with `Role.Checkbox`). `feature/issue963` adds
  `flows/common/wait_row_button_state.yaml` for this and B1 uses it. H6's
  `button_complete ... selected: true` check (`flows/h/h6_prefix_refresh/assert.yaml`) has to move
  to that subflow when the two branches meet.

## State the flows rely on
- `launchApp: clearState: true` resets the app, so completed plans start hidden and the list is empty.
- Plan titles are fixed strings per flow (`A1-1`, `B1-2`, ...), and rows are found by them.
