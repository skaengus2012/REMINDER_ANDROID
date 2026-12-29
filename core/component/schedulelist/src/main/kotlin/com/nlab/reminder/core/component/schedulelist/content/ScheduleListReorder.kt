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

import com.nlab.reminder.core.component.schedulelist.ui.content.ItemPositionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem

/**
 * The drag of one row.
 *
 * @property key the dragged row's key (`scheduleListItemKeys`).
 * @property settling the finger is up (or the drag was ended by a new list) and the drop animation runs.
 * @property moved at least one move happened.
 *
 * @author Thalys
 */
internal data class ScheduleListReorderDrag(
    val key: Any,
    val settling: Boolean,
    val moved: Boolean,
)

/**
 * What the caller does after a [ScheduleListReorder] call, in order.
 *
 * @author Thalys
 */
internal sealed interface ScheduleListReorderEffect {
    /** Apply [display] (a list from outside): restore the scroll position, release formatter caches. */
    data class Show(val display: ScheduleListDisplay) : ScheduleListReorderEffect

    /** Emit [update] to the `onItemPositionUpdated` consumer. */
    data class PositionUpdate(val update: ItemPositionUpdate) : ScheduleListReorderEffect

    /** End the running gesture now and play the drop; call [ScheduleListReorder.settle] when it ends. */
    data object EndDrag : ScheduleListReorderEffect
}

/**
 * @author Thalys
 */
internal data class ScheduleListReorderStep(
    val reorder: ScheduleListReorder,
    val effects: List<ScheduleListReorderEffect> = emptyList(),
)

/**
 * The order of the lazy list while rows are dragged, with the rules of the View list (`ScheduleListDiffer`,
 * `ScheduleListItemTouchCallback.stopDragging`) and #956:
 *
 * | Call | Idle | Dragging | Settling |
 * |---|---|---|---|
 * | [offer] | shows it | keeps it pending, ends the drag, emits the local order | replaces the pending one |
 * | [startDrag] | drags a shown Content row | rejected | rejected |
 * | [move] | rejected | real move onto a movable row, unless it would change the dragged row's key | rejected |
 * | [drop] | - | settles, emits the local order | - |
 * | [settle] | - | - | idle; shows the pending list, or keeps the local order |
 * | [dispose] | - | idle; emits the local order when a row moved | idle; shows the pending list |
 *
 * The local order is emitted once per drag, with or without a move. After the settle the local order stays until
 * the next list, so the list from the repository finds its rows already in place and nothing animates again.
 *
 * @property display what the list shows: the last list from outside, with the local moves.
 * @property pending the latest list that arrived while a drag was ending.
 *
 * @author Thalys
 */
internal data class ScheduleListReorder(
    val display: ScheduleListDisplay = ScheduleListDisplay.Hidden,
    val drag: ScheduleListReorderDrag? = null,
    val pending: ScheduleListDisplay? = null,
) {
    /** The keys of the shown rows (`scheduleListItemKeys`), computed once per shown list. */
    val shownKeys: List<Any> get() = (display as? ScheduleListDisplay.Shown)?.keys.orEmpty()

    val isIdle: Boolean get() = drag == null
    val isDragging: Boolean get() = drag != null && drag.settling.not()
    val draggedKey: Any? get() = drag?.key

    fun offer(newDisplay: ScheduleListDisplay): ScheduleListReorderStep = when {
        drag == null -> ScheduleListReorderStep(
            reorder = copy(display = newDisplay),
            effects = listOf(ScheduleListReorderEffect.Show(newDisplay))
        )
        drag.settling -> ScheduleListReorderStep(reorder = copy(pending = newDisplay))
        else -> ScheduleListReorderStep(
            reorder = copy(drag = drag.copy(settling = true), pending = newDisplay),
            effects = listOf(ScheduleListReorderEffect.EndDrag, positionUpdate())
        )
    }

    /** `null` when [key] cannot start a drag now. */
    fun startDrag(key: Any): ScheduleListReorder? {
        if (drag != null) return null
        val items = shownItems() ?: return null
        val index = shownKeys.indexOf(key)
        if (items.getOrNull(index) !is ScheduleListItem.Content) return null
        return copy(drag = ScheduleListReorderDrag(key = key, settling = false, moved = false))
    }

    /** Moves the dragged row [key] to where [targetKey] is (remove and insert). `null` when rejected. */
    fun move(key: Any, targetKey: Any): ScheduleListReorder? {
        if (drag == null || drag.settling || drag.key != key) return null
        val shown = display as? ScheduleListDisplay.Shown ?: return null
        val items = shown.items
        val from = shownKeys.indexOf(key)
        val to = shownKeys.indexOf(targetKey)
        if (from < 0 || to < 0 || from == to || isScheduleListItemMovable(items[to]).not()) return null
        val movedItems = items.toMutableList().apply { add(to, removeAt(from)) }
        // A schedule shown twice gets its key suffix by position (`scheduleListItemKeys`), so passing its twin would
        // give the dragged row the twin's key and the drag would follow the other row. Such a move is rejected.
        val movedDisplay = ScheduleListDisplay.Shown(
            items = movedItems,
            keys = scheduleListItemKeys(movedItems),
            replayStamp = shown.replayStamp,
            restoreScrollPosition = false
        )
        if (movedDisplay.keys[to] != key) return null
        return copy(display = movedDisplay, drag = drag.copy(moved = true))
    }

    fun drop(): ScheduleListReorderStep =
        if (drag == null || drag.settling) ScheduleListReorderStep(this)
        else ScheduleListReorderStep(reorder = copy(drag = drag.copy(settling = true)), effects = listOf(positionUpdate()))

    fun settle(): ScheduleListReorderStep =
        if (drag == null || drag.settling.not()) ScheduleListReorderStep(this)
        else idleWithPending()

    /** The list leaves the composition. */
    fun dispose(): ScheduleListReorderStep = when {
        drag == null -> ScheduleListReorderStep(this)
        drag.settling -> idleWithPending()
        drag.moved -> ScheduleListReorderStep(reorder = copy(drag = null), effects = listOf(positionUpdate()))
        else -> ScheduleListReorderStep(reorder = copy(drag = null))
    }

    private fun idleWithPending(): ScheduleListReorderStep {
        val next = pending ?: return ScheduleListReorderStep(reorder = copy(drag = null))
        return ScheduleListReorderStep(
            reorder = ScheduleListReorder(display = next),
            effects = listOf(ScheduleListReorderEffect.Show(next))
        )
    }

    private fun positionUpdate(): ScheduleListReorderEffect.PositionUpdate =
        ScheduleListReorderEffect.PositionUpdate(ItemPositionUpdate(snapshot = shownItems().orEmpty()))

    private fun shownItems(): List<ScheduleListItem>? = (display as? ScheduleListDisplay.Shown)?.items
}

/**
 * Whether a dragged row may move onto [item] (the View list's `MovableViewHolder`): schedules, inline forms (D17 of
 * #932) and group headers.
 */
internal fun isScheduleListItemMovable(item: ScheduleListItem): Boolean = when (item) {
    is ScheduleListItem.Content,
    is ScheduleListItem.Form,
    is ScheduleListItem.GroupHeader,
    is ScheduleListItem.SubGroupHeader -> true
    is ScheduleListItem.BottomAppbarPadding,
    is ScheduleListItem.ClearableCompletedSubHeadline,
    is ScheduleListItem.FooterForm,
    is ScheduleListItem.Headline,
    is ScheduleListItem.HeadlinePadding -> false
}
