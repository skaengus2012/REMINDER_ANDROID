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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDisplay
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDragRowBounds
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListReorder
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListReorderEffect
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListReorderStep
import com.nlab.reminder.core.component.schedulelist.content.accelerateDecelerateEasing
import com.nlab.reminder.core.component.schedulelist.content.isScheduleListItemMovable
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragTargetKey
import com.nlab.reminder.core.component.schedulelist.ui.content.ItemPositionUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * The drag of the Compose list (#956): the shown order ([ScheduleListReorder]), where the dragged row is drawn and
 * the drop animation. Positions are snapshot state read in the layout and draw phases, so a finger move does not
 * recompose any row.
 *
 * Coordinates: "item" pixels are those of `LazyListItemInfo.offset`; the list's own coordinates add the content
 * padding before the first item (`-layoutInfo.viewportStartOffset`).
 *
 * @param onShow applies a list from outside (scroll restore, formatter caches); [reorder] already holds it.
 * @param onPositionUpdated emits the local order.
 *
 * @author Thalys
 */
@Stable
internal class ScheduleListDragController(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val onShow: (previous: ScheduleListDisplay, display: ScheduleListDisplay) -> Unit,
    private val onPositionUpdated: (ItemPositionUpdate) -> Unit,
) {
    var reorder: ScheduleListReorder by mutableStateOf(ScheduleListReorder())
        private set

    /** The mirror is drawn (from the long press to the drop). */
    var mirrorShown: Boolean by mutableStateOf(false)
        private set

    /**
     * Shows the mirror of a key in the overlay, or hides it with `null`. Called outside composition, in the same
     * snapshot change as [mirrorShown], so the row and its mirror swap in the same frame.
     */
    var mirrorPresenter: ((key: String?) -> Unit)? = null
        set(value) {
            field = value
            value?.invoke(mirrorKey)
        }

    /** The key whose mirror is drawn, or `null`. */
    val mirrorKey: String? get() = if (mirrorShown) reorder.draggedKey else null

    /** How far the finger moved sideways since the long press. */
    var dragX: Float by mutableFloatStateOf(0f)
        private set

    /** Where the dragged row is drawn, in item pixels: its top at the long press plus the finger's travel. */
    var drawnTop: Float by mutableFloatStateOf(0f)
        private set

    /** [drawnTop] in the list's own pixels (adds the content padding before the first item). */
    fun drawnTopInList(): Float = drawnTop - listState.layoutInfo.viewportStartOffset

    /** The width of the dragged row, for the mirror. */
    var draggedWidth: Int by mutableIntStateOf(0)
        private set

    /** The dragged row's offset from its slot while it settles. */
    val recoverOffset = Animatable(0f)

    /** The list's coordinates, for the mirror. Set by the list. */
    var listCoordinates: LayoutCoordinates? = null

    private var startTop = 0f
    private var downPosition = Offset.Zero
    private var settleJob: Job? = null

    /** A list from outside. During a drag it ends the drag (#956 FR-9). */
    fun offer(display: ScheduleListDisplay) {
        dispatch(reorder.offer(display))
    }

    /** The key of the row under [position] (list pixels), or `null`. */
    fun keyAt(position: Offset): String? {
        val layoutInfo = listState.layoutInfo
        val y = position.y + layoutInfo.viewportStartOffset
        return layoutInfo.visibleItemsInfo
            .firstOrNull { y >= it.offset && y < it.offset + it.size }
            ?.key as? String
    }

    /** Starts dragging [key] from a long press at [position] (list pixels). False when the drag cannot start. */
    fun start(key: String, position: Offset): Boolean {
        val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return false
        val next = reorder.startDrag(key) ?: return false
        settleJob?.cancel()
        reorder = next
        startTop = itemInfo.offset.toFloat()
        downPosition = position
        dragX = 0f
        drawnTop = startTop
        draggedWidth = listState.layoutInfo.viewportSize.width
        mirrorShown = true
        mirrorPresenter?.invoke(key)
        return true
    }

    /** Whether the drag of a gesture still runs; false after a drop or a forced end. */
    val isDragging: Boolean get() = reorder.isDragging

    fun dragTo(position: Offset) {
        if (reorder.isDragging.not()) return
        dragX = position.x - downPosition.x
        drawnTop = startTop + (position.y - downPosition.y)
    }

    fun drop() {
        dispatch(reorder.drop())
    }

    /** The list leaves the composition. */
    fun dispose() {
        settleJob?.cancel()
        hideMirror()
        dispatch(reorder.dispose(), applyShow = false)
    }

    /**
     * Moves the dragged row when the drawn row passed another one (the swap rule of `ItemTouchHelper`). Called after
     * every finger move and every measure.
     */
    fun moveIfNeeded() {
        val key = reorder.takeIf { it.isDragging }?.draggedKey ?: return
        val items = (reorder.display as? ScheduleListDisplay.Shown)?.items ?: return
        val keys = reorder.shownKeys
        val layoutInfo = listState.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        // Most events stay under the move threshold; leave before anything is allocated.
        val slot = visibleItems.firstOrNull { it.key == key } ?: return
        if (abs(drawnTop - slot.offset) < slot.size * MOVE_THRESHOLD) return
        // Wait until the last move is laid out, as ItemTouchHelper waits while a layout is requested.
        if (visibleItems.any { it.key != keys.getOrNull(it.index) }) return
        val targetKey = scheduleListDragTargetKey(
            draggedKey = key,
            drawnTop = drawnTop,
            rows = visibleItems.map { ScheduleListDragRowBounds(key = it.key as String, top = it.offset, size = it.size) },
            fullyVisibleStart = 0,
            fullyVisibleEnd = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding,
            isMovable = { candidate -> items.getOrNull(keys.indexOf(candidate))?.let(::isScheduleListItemMovable) == true }
        ) ?: return
        val next = reorder.move(key = key, targetKey = targetKey) ?: return
        val from = keys.indexOf(key)
        val to = keys.indexOf(targetKey)
        val firstVisibleIndex = listState.firstVisibleItemIndex
        if (firstVisibleIndex in minOf(from, to)..maxOf(from, to)) {
            // LazyColumn keeps the first visible key in place; keep the position by index instead, so no jump.
            listState.requestScrollToItem(index = firstVisibleIndex, scrollOffset = listState.firstVisibleItemScrollOffset)
        }
        reorder = next
    }

    private fun dispatch(step: ScheduleListReorderStep, applyShow: Boolean = true) {
        val previous = reorder.display
        reorder = step.reorder
        step.effects.forEach { effect ->
            when (effect) {
                is ScheduleListReorderEffect.Show -> if (applyShow) onShow(previous, effect.display)
                is ScheduleListReorderEffect.PositionUpdate -> onPositionUpdated(effect.update)
                is ScheduleListReorderEffect.EndDrag -> Unit
            }
        }
        // A drop and a forced end both leave the drag settling.
        if (reorder.drag?.settling == true && settleJob?.isActive != true) {
            settleJob = scope.launch { settle() }
        }
    }

    /**
     * The drop: the mirror goes, the row is drawn at the drawn top again and slides back to its slot in 250 ms
     * (`ItemTouchHelper`'s recover animation), then the pending list (if any) is shown.
     */
    private suspend fun settle() {
        val key = reorder.draggedKey
        val keys = reorder.shownKeys
        // The slot of the last move must be laid out before its top is read.
        val slotTop = snapshotFlow {
            val visibleItems = listState.layoutInfo.visibleItemsInfo
            if (visibleItems.any { it.key != keys.getOrNull(it.index) }) {
                null
            } else {
                visibleItems.firstOrNull { it.key == key }?.offset?.toFloat() ?: Float.NaN
            }
        }.first { it != null }!!
        if (slotTop.isNaN().not()) {
            // The offset first, while the row is still invisible, then the row and the mirror swap in one frame.
            recoverOffset.snapTo(drawnTop - slotTop)
            hideMirror()
            try {
                recoverOffset.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = RECOVER_DURATION_MILLIS, easing = RecoverEasing)
                )
            } catch (e: CancellationException) {
                // Only this job's own cancellation stops the settle; an interrupted animation still settles.
                currentCoroutineContext().ensureActive()
                recoverOffset.snapTo(0f)
            }
        } else {
            // Not laid out: nothing to animate (the View's NO_POSITION case).
            hideMirror()
        }
        dispatch(reorder.settle())
    }

    private fun hideMirror() {
        mirrorShown = false
        mirrorPresenter?.invoke(null)
    }
}

/**
 * Long-press drag for the whole list (#956 D2): reads the `Initial` pass, so it sees the pointer before the rows'
 * text fields and before the list's own scroll (#950), and it does not belong to a row, so the drag goes on when the
 * dragged row leaves the composition.
 *
 * Nothing is consumed until the long press. After it, every pointer's changes are consumed until all pointers are
 * up, also after the drag was ended by a new list, so the rest of the gesture neither scrolls the list nor reaches a
 * field. Only the first pointer moves the drag. A cancelled pointer arrives as a release and drops the row.
 *
 * Callbacks are read when called, so they may change between compositions without restarting the gesture.
 */
internal fun Modifier.scheduleListLongPressDrag(
    controller: () -> ScheduleListDragController,
    canStart: (key: String) -> Boolean,
    onStarted: () -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val touchSlop = viewConfiguration.touchSlop
        // Not null when the pointer was released or moved beyond the touch slop before the long press.
        val endedBeforeLongPress = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var stillDown = true
            while (stillDown) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                stillDown = change != null && change.pressed &&
                    (change.position - down.position).getDistance() <= touchSlop
            }
        }
        if (endedBeforeLongPress != null) return@awaitEachGesture

        val dragController = controller()
        val key = dragController.keyAt(down.position) ?: return@awaitEachGesture
        if (canStart(key).not() || dragController.start(key, down.position).not()) return@awaitEachGesture
        onStarted()

        var followsPointer = true
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (followsPointer) {
                    val change = event.changes.firstOrNull { it.id == down.id }
                    when {
                        dragController.isDragging.not() -> followsPointer = false
                        change == null || change.pressed.not() -> {
                            followsPointer = false
                            dragController.drop()
                        }
                        else -> {
                            dragController.dragTo(change.position)
                            dragController.moveIfNeeded()
                        }
                    }
                }
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        } finally {
            // The gesture can be restarted while the list stays (a density or view configuration change); drop
            // then, so the list does not stay in a drag. drop() does not suspend.
            if (followsPointer && dragController.isDragging && dragController.reorder.draggedKey == key) {
                dragController.drop()
            }
        }
    }
}

private const val RECOVER_DURATION_MILLIS = 250

/** The same threshold as `scheduleListDragTargetKey` (`ItemTouchHelper.Callback.getMoveThreshold`). */
private const val MOVE_THRESHOLD = 0.5f

private val RecoverEasing = Easing { fraction -> accelerateDecelerateEasing(fraction) }
