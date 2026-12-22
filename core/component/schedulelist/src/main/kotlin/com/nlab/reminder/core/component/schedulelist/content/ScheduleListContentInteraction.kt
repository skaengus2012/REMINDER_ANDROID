/*
 * Copyright (C) 2026 The N's lab Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.nlab.reminder.core.component.schedulelist.content

import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem

/**
 * What is going on around one Content row, as the interaction contract of #932 reads it.
 *
 * Fed by later issues: [selectionMode] (#954), [rowDragging] and [listDragging] (#956), [rowSwiping] and
 * [listSwiping] (#960), [titleHasRangeSelection] and [noteHasRangeSelection] (#961), [detailFocused] (#962),
 * [completionPending] (#965) and [deleteAnimating] (#822). Until then they stay `false`.
 *
 * @property rowDragging this row is being dragged.
 * @property listDragging any row of the list is being dragged (true while [rowDragging] is).
 * @property rowSwiping this row's clamp offset is not 0, an open clamp included.
 * @property listSwiping a swipe follows a finger on any row (the View's swipe action state, #960). An open clamp that
 * no finger holds does not count: a drag start closes it, as in the View.
 * @property titleHasRangeSelection the title has a selected range, not only a cursor.
 * @property noteHasRangeSelection the note has a selected range, not only a cursor.
 *
 * @author Thalys
 */
internal data class ScheduleListContentConditions(
    val selectionMode: Boolean = false,
    val rowDragging: Boolean = false,
    val listDragging: Boolean = false,
    val rowSwiping: Boolean = false,
    val listSwiping: Boolean = false,
    val titleHasRangeSelection: Boolean = false,
    val noteHasRangeSelection: Boolean = false,
    val detailFocused: Boolean = false,
    val completionPending: Boolean = false,
    val deleteAnimating: Boolean = false,
)

/**
 * What a Content row allows, from [ScheduleListContentConditions].
 *
 * @property canStartSwipe a horizontal drag on this row may open its clamp. A swipe on another row is allowed while
 * one is open; #960 closes the open one.
 * @property canStartLongPressDrag a long press on this row may start a drag.
 * @property canStartHandleDrag a touch on this row's drag handle may start a drag.
 * @property fieldsEnabled the title, note and detail fields of this row take input.
 * @property completeButtonEnabled the complete button takes clicks. Its look does not change, as in the View list.
 * @property selectionButtonEnabled the selection button takes presses (#955).
 * @property clampAllowed the clamp may stay open; an open clamp closes when this turns false.
 *
 * @author Thalys
 */
internal data class ScheduleListContentInteraction(
    val canStartSwipe: Boolean,
    val canStartLongPressDrag: Boolean,
    val canStartHandleDrag: Boolean,
    val fieldsEnabled: Boolean,
    val completeButtonEnabled: Boolean,
    val selectionButtonEnabled: Boolean,
    val clampAllowed: Boolean,
)

/**
 * The interaction contract of #932:
 *
 * | Condition | Result |
 * |---|---|
 * | Range selection in title or note, or detail focused | Swipe and drag cannot start |
 * | Only a cursor in title or note | Swipe and drag can start; the fields are disabled once they start |
 * | Selection mode, dragging or swiping | Fields disabled |
 * | Selection mode | Swipe and long-press drag off, handle drag on, open clamp closes, complete button disabled |
 * | Swipe and drag | Mutually exclusive |
 * | Completion toggle waiting to apply, delete animation running (#822) | Swipe cannot start |
 *
 * The selection button takes presses only in selection mode (#955), as the View enables it.
 */
internal fun scheduleListContentInteractionOf(
    conditions: ScheduleListContentConditions
): ScheduleListContentInteraction = with(conditions) {
    val interactable = titleHasRangeSelection.not() && noteHasRangeSelection.not() && detailFocused.not()
    val dragStartable = interactable && listDragging.not() && listSwiping.not()
    ScheduleListContentInteraction(
        canStartSwipe = interactable
            && selectionMode.not()
            && listDragging.not()
            && completionPending.not()
            && deleteAnimating.not(),
        canStartLongPressDrag = dragStartable && selectionMode.not(),
        canStartHandleDrag = dragStartable && selectionMode,
        fieldsEnabled = selectionMode.not() && rowDragging.not() && rowSwiping.not(),
        completeButtonEnabled = selectionMode.not(),
        selectionButtonEnabled = selectionMode,
        clampAllowed = selectionMode.not(),
    )
}

/**
 * Whether a long press on [item] starts a drag (#956): only a schedule row, only while no drag runs or settles, and
 * only when the contract allows it ([ScheduleListContentInteraction.canStartLongPressDrag]: not in selection mode,
 * no swipe, no range selection, the detail not focused).
 *
 * @param conditions the row's conditions; [ScheduleListContentConditions.listDragging] is taken from [reorderIdle].
 */
internal fun scheduleListCanStartLongPressDrag(
    item: ScheduleListItem?,
    reorderIdle: Boolean,
    conditions: ScheduleListContentConditions,
): Boolean = item is ScheduleListItem.Content
    && reorderIdle
    && scheduleListContentInteractionOf(conditions.copy(listDragging = false)).canStartLongPressDrag

/**
 * Whether pressing [item]'s drag handle starts a drag (#958): only a schedule row, only while no drag runs or settles,
 * not when the press stops a scroll (the View's RecyclerView takes such a DOWN, so it never reaches the handle), and
 * only when the contract allows it ([ScheduleListContentInteraction.canStartHandleDrag]: selection mode, no swipe,
 * no range selection, the detail not focused).
 *
 * @param scrollInProgress the list was scrolling when the press arrived.
 * @param conditions the row's conditions; [ScheduleListContentConditions.listDragging] is taken from [reorderIdle].
 */
internal fun scheduleListCanStartHandleDrag(
    item: ScheduleListItem?,
    reorderIdle: Boolean,
    scrollInProgress: Boolean,
    conditions: ScheduleListContentConditions,
): Boolean = item is ScheduleListItem.Content
    && reorderIdle
    && scrollInProgress.not()
    && scheduleListContentInteractionOf(conditions.copy(listDragging = false)).canStartHandleDrag

/**
 * Whether pressing [item]'s selection button starts drag-to-select (#959): only a schedule row, only after the first
 * selection sync (before it the decided selection is not the one the rows show), not while a drag runs (a settling
 * drop does not block it: the order is fixed, as in the View), not when the press stops a scroll (the View's
 * RecyclerView takes such a DOWN), and only when the contract enables the button
 * ([ScheduleListContentInteraction.selectionButtonEnabled]: selection mode).
 *
 * @param dragging a drag of the list follows a finger.
 * @param scrollInProgress the list was scrolling when the press arrived.
 */
internal fun scheduleListCanStartDragSelect(
    item: ScheduleListItem?,
    selectionSynced: Boolean,
    dragging: Boolean,
    scrollInProgress: Boolean,
    conditions: ScheduleListContentConditions,
): Boolean = item is ScheduleListItem.Content
    && selectionSynced
    && dragging.not()
    && scrollInProgress.not()
    && scheduleListContentInteractionOf(conditions).selectionButtonEnabled

/**
 * Whether a dragged row scales down (#958): the View scales a row whose link thumbnail is shown, and shows the
 * thumbnail whenever the link metadata has an image URL (`ContentViewHolder.isScaleOnDraggingNeeded`).
 */
internal fun scheduleListDragScaleNeeded(item: ScheduleListItem.Content): Boolean =
    item.resource.schedule.linkMetadata?.imageUrl != null
