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
package com.nlab.reminder.core.component.schedulelist.ui.content.compose

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDragSelect
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDragSelectRows
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDragSelectStep
import com.nlab.reminder.core.component.schedulelist.content.moveTo
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragSelectHotspot
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragSelectScrollDistance
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragSelectScrollVelocity
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragSelectStart
import com.nlab.reminder.core.data.model.ScheduleId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * Drag-to-select of the Compose list (#959): a DOWN on a selection button starts it, the range follows the row under
 * the finger ([ScheduleListDragSelect]) and the list scrolls by itself while the finger is in a hotspot at its top or
 * bottom, as the View's `MultiSelectTouchListener` does, on a time base.
 *
 * @param isSelected the latest decided selection of a plan.
 * @param selectionEnabled whether the list is in selection mode now. A step that comes after it ended (an auto scroll
 * frame before the list's end call) ends drag-to-select instead of writing a selection the screen already cleared.
 * @param onSelection applies a selection step (the whole wanted state of the range).
 *
 * @author Thalys
 */
@Stable
internal class ScheduleListDragSelectController(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val isSelected: (ScheduleId) -> Boolean,
    private val selectionEnabled: () -> Boolean,
    private val onSelection: (Map<ScheduleId, Boolean>) -> Unit,
) {
    /** A range follows the finger (from the start until the first pointer is up or another end). */
    var isActive: Boolean by mutableStateOf(false)
        private set

    /**
     * The gesture that started drag-to-select still has pointers down. Longer than [isActive]: the rest of the
     * gesture stays consumed after an end, so no other gesture (a swipe, #960) may start in it.
     */
    var ownsGesture: Boolean by mutableStateOf(false)
        private set

    /** Whether the list was scrolling, read when a press arrives (before the list's scroll handles it). */
    val isListScrolling: Boolean get() = listState.isScrollInProgress

    /** The rows of the shown list. Set by the list after each composition. */
    var rows: ScheduleListDragSelectRows = ScheduleListDragSelectRows(keys = emptyList(), ids = emptyList())

    /** 120 dp in pixels: the smallest hotspot. Set by the list. */
    var minHotspotHeight: Float = 0f

    private var select: ScheduleListDragSelect? = null
    private var press: ScheduleListSelectionPress? = null
    private var job: Job? = null

    /** The layout the last update read, so the layout watch skips the layout an auto scroll step already used. */
    private var updatedLayoutInfo: LazyListLayoutInfo? = null

    /** Where the finger is, in list pixels, once it moved; `null` before its first move. */
    private var pointerPosition: Offset? by mutableStateOf(null)

    /** A DOWN on the selection button of [key]'s row, taken by the list's drag-to-select gesture in the same event. */
    fun reportSelectionPress(key: String, pointerId: PointerId) {
        press = ScheduleListSelectionPress(key = key, pointerId = pointerId)
    }

    /**
     * The key whose selection button the DOWN of [pointerId] pressed, or `null`. Clears the report, so a press that no
     * gesture took (a second finger) cannot start a later one.
     */
    fun takeSelectionPress(pointerId: PointerId): String? {
        val taken = press
        press = null
        return taken?.takeIf { it.pointerId == pointerId }?.key
    }

    /** Starts drag-to-select on [key]'s row; its plan flips at once. False when it cannot start. */
    fun start(key: String): Boolean {
        val step = scheduleListDragSelectStart(startKey = key, rows = rows, isSelected = isSelected) ?: return false
        job?.cancel()
        pointerPosition = null
        updatedLayoutInfo = null
        isActive = true
        ownsGesture = true
        applyStep(step)
        if (isActive.not()) return true
        job = scope.launch {
            launch { autoScroll() }
            // After each measure, so the range follows a new list and the rows under a still finger.
            snapshotFlow { listState.layoutInfo }.collect { layoutInfo ->
                if (layoutInfo !== updatedLayoutInfo) update()
            }
        }
        return true
    }

    /** The finger moved to [position] (list pixels). */
    fun moveTo(position: Offset) {
        if (isActive.not()) return
        pointerPosition = position
        update()
    }

    /**
     * Follows the row under the finger again: after a move, an auto scroll step and every layout (a new list), so the
     * range follows a still finger.
     */
    fun update() {
        val current = select ?: return
        val layoutInfo = listState.layoutInfo
        updatedLayoutInfo = layoutInfo
        val endKey = pointerPosition?.let { layoutInfo.scheduleListItemKeyAt(it.y) }
        applyStep(current.moveTo(endKey = endKey, rows = rows, isSelected = isSelected))
    }

    /** Ends drag-to-select and its auto scroll; the selection made so far stays. */
    fun end() {
        job?.cancel()
        job = null
        updatedLayoutInfo = null
        select = null
        pointerPosition = null
        isActive = false
    }

    /** The gesture that started drag-to-select has no pointer down any more. */
    fun endGesture() {
        end()
        ownsGesture = false
    }

    private fun applyStep(step: ScheduleListDragSelectStep) {
        val next = step.select
        if (next == null || selectionEnabled().not()) {
            end()
            return
        }
        select = next
        onSelection(step.selection)
    }

    private fun velocity(): Int {
        val y = pointerPosition?.y ?: return 0
        val listHeight = listState.layoutInfo.viewportSize.height
        return scheduleListDragSelectScrollVelocity(
            y = y,
            listHeight = listHeight,
            hotspot = scheduleListDragSelectHotspot(listHeight = listHeight, minHeight = minHotspotHeight)
        )
    }

    /**
     * The hotspot auto scroll for the whole drag-to-select. It waits until the finger moved into a hotspot (the View
     * reads the hotspots on moves only, so a tap inside one never scrolls), then scrolls every frame by the speed per
     * 15 ms scaled to the frame's length, and follows the row under the finger after each step. The hotspot is read
     * from the list's current height.
     */
    private suspend fun autoScroll() {
        snapshotFlow { velocity() != 0 }.collectLatest { needed ->
            if (needed.not()) return@collectLatest
            while (true) {
                try {
                    // Above user input, so the stop that a new list's requestScrollToItem sends does not end it.
                    listState.scroll(MutatePriority.PreventUserInput) {
                        awaitScheduleListFrames { frameMillis ->
                            val velocity = velocity()
                            if (velocity == 0) return@awaitScheduleListFrames
                            scrollBy(scheduleListDragSelectScrollDistance(velocity = velocity, frameMillis = frameMillis))
                            update()
                        }
                    }
                } catch (e: CancellationException) {
                    // Another scroll stopped this one; go on unless the auto scroll itself ended. Yield, so a scroll
                    // that keeps the lock cannot make this loop spin.
                    currentCoroutineContext().ensureActive()
                    yield()
                }
            }
        }
    }
}

/** A DOWN on a selection button, matched to the gesture by its pointer. */
private class ScheduleListSelectionPress(val key: String, val pointerId: PointerId)

/**
 * The drag-to-select gesture for the whole list (#959). Like the drag (#956, #958) it reads the `Initial` pass and
 * does not belong to a row, so it goes on while the auto scroll takes the start row away. It must come before
 * [scheduleListDrag] in the modifier chain, so the drag sees what it consumes in the same pass.
 *
 * The selection button reports its DOWN ([ScheduleListDragSelectController.reportSelectionPress]) in the `Main` pass;
 * this gesture takes it in the `Final` pass of the same event, starts and consumes it. From then on every pointer's
 * changes are consumed until all pointers are up, so the list does not scroll by the user, a field gets nothing and
 * no long press starts; also after an end (leaving selection mode, a new list without the start plan). Only the first
 * pointer moves the range; releasing or cancelling it ends drag-to-select.
 *
 * The gesture is not restarted on recomposition, so it keeps the lambdas of the first composition. The controller is
 * remembered for the life of the list; what changes (the items, selection mode) is read through `State` when called.
 *
 * @param canStart whether a press on the selection button of a key starts drag-to-select; `scrollInProgress` tells
 * whether the list was scrolling when the press arrived.
 */
internal fun Modifier.scheduleListDragSelect(
    controller: () -> ScheduleListDragSelectController,
    canStart: (key: String, scrollInProgress: Boolean) -> Boolean,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        // Read before the list's scroll handles the DOWN, which stops a fling.
        val scrollingAtDown = controller().isListScrolling
        // The same DOWN after the rows' Main pass, where a selection button reports its press.
        val downFinal = awaitPointerEvent(PointerEventPass.Final)
        val selectController = controller()
        val key = selectController.takeSelectionPress(down.id) ?: return@awaitEachGesture
        if (canStart(key, scrollingAtDown).not()) return@awaitEachGesture
        if (selectController.start(key).not()) return@awaitEachGesture
        try {
            downFinal.changes.forEach { if (it.id == down.id) it.consume() }
            var followsPointer = true
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (followsPointer) {
                    val change = event.changes.firstOrNull { it.id == down.id }
                    when {
                        selectController.isActive.not() -> followsPointer = false
                        change == null || change.pressed.not() -> {
                            followsPointer = false
                            selectController.end()
                        }
                        change.positionChanged() -> selectController.moveTo(change.position)
                    }
                }
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        } finally {
            // Also when the gesture is restarted while the list stays (a density or view configuration change).
            selectController.endGesture()
        }
    }
}
