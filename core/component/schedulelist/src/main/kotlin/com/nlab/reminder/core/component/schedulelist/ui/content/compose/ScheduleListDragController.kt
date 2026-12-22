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
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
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
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDisplay
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDragRowBounds
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListReorder
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListReorderEffect
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListReorderStep
import com.nlab.reminder.core.component.schedulelist.content.accelerateDecelerateEasing
import com.nlab.reminder.core.component.schedulelist.content.isScheduleListItemMovable
import com.nlab.reminder.core.component.schedulelist.content.overshootEasing
import com.nlab.reminder.core.component.schedulelist.content.scheduleListAutoScrollOutOfBounds
import com.nlab.reminder.core.component.schedulelist.content.scheduleListAutoScrollStep
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragMirrorOffsetX
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragMirrorOffsetY
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragScale
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragTargetKey
import com.nlab.reminder.core.component.schedulelist.content.scheduleListScrollGuardBlocked
import com.nlab.reminder.core.component.schedulelist.ui.content.ItemPositionUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * The drag of the Compose list (#956): the shown order ([ScheduleListReorder]), where the dragged row is drawn and
 * the drop animation. Positions are snapshot state read in the layout and draw phases, so a finger move does not
 * recompose any row. #958 adds the start from the handle, the thumbnail scale, the edge auto scroll and its guard.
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

    /**
     * The top left of the mirror's unscaled frame in the list's pixels: the finger's sideways travel and the drawn
     * top, moved for a scaled row as the View places its mirror (#958). The mirror is scaled about its centre.
     */
    fun mirrorPosition(): Offset = Offset(x = dragX, y = drawnTopInList()) + mirrorOffset

    /** Whether the list was scrolling, read when a press arrives (before the list's scroll handles it). */
    val isListScrolling: Boolean get() = listState.isScrollInProgress

    /** The width of the dragged row, for the mirror. */
    var draggedWidth: Int by mutableIntStateOf(0)
        private set

    /** The dragged row's offset from its slot while it settles. */
    val recoverOffset = Animatable(0f)

    /** The scale of the dragged row in the list (#958): the thumbnail scale while dragged, back to 1 on the drop. */
    var rowScale: Float by mutableFloatStateOf(1f)
        private set

    /** The scale of the mirror (#958): from 1 to the thumbnail scale when the drag starts. */
    var mirrorScale: Float by mutableFloatStateOf(1f)
        private set

    /** The list's coordinates, for the mirror. Set by the list. */
    var listCoordinates: LayoutCoordinates? = null

    /** Pixel values from the list's density. Set by the list. */
    var metrics: ScheduleListDragMetrics = ScheduleListDragMetrics()

    private var startTop = 0f
    private var downPosition = Offset.Zero
    private var draggedHeight = 0
    private var mirrorOffset = Offset.Zero
    private var handlePress: ScheduleListHandlePress? = null
    private var settleJob: Job? = null
    private var mirrorScaleJob: Job? = null
    private var autoScrollJob: Job? = null

    /** A list from outside. During a drag it ends the drag (#956 FR-9). */
    fun offer(display: ScheduleListDisplay) {
        dispatch(reorder.offer(display))
    }

    /** The key of the row under [position] (list pixels), or `null`. */
    fun keyAt(position: Offset): String? = listState.layoutInfo.scheduleListItemKeyAt(position.y)

    /** A DOWN on the drag handle of [key]'s row (#958), taken by the list's gesture in the same event. */
    fun reportHandlePress(key: String, pointerId: PointerId) {
        handlePress = ScheduleListHandlePress(key = key, pointerId = pointerId)
    }

    /**
     * The key whose handle the DOWN of [pointerId] pressed, or `null`. Clears the report, so a press that no gesture
     * took (a second finger during a drag) cannot start a later one.
     */
    fun takeHandlePress(pointerId: PointerId): String? {
        val press = handlePress
        handlePress = null
        return press?.takeIf { it.pointerId == pointerId }?.key
    }

    /**
     * Starts dragging [key] from a press at [position] (list pixels): a long press or the handle. False when the drag
     * cannot start.
     *
     * @param scaleNeeded the row shrinks while dragged (a link thumbnail, #958).
     */
    fun start(key: String, position: Offset, scaleNeeded: Boolean = false): Boolean {
        val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return false
        val next = reorder.startDrag(key) ?: return false
        settleJob?.cancel()
        reorder = next
        val width = listState.layoutInfo.viewportSize.width
        val scale = if (scaleNeeded) scheduleListDragScale(itemInfo.size, metrics.scaleTargetHeight) else 1f
        startTop = itemInfo.offset.toFloat()
        downPosition = position
        draggedHeight = itemInfo.size
        mirrorOffset = Offset(
            x = scheduleListDragMirrorOffsetX(touchX = position.x, width = width, scale = scale),
            y = scheduleListDragMirrorOffsetY(rowHeight = itemInfo.size, scale = scale, scaleNeeded = scaleNeeded)
        )
        dragX = 0f
        drawnTop = startTop
        draggedWidth = width
        // The hidden row takes its scale at once; the mirror shrinks to it (the View's drag scale animation).
        rowScale = scale
        mirrorScale = 1f
        mirrorShown = true
        mirrorPresenter?.invoke(key)
        if (scale != 1f) {
            mirrorScaleJob = scope.launch {
                animate(initialValue = 1f, targetValue = scale, animationSpec = DragScaleSpec) { value, _ ->
                    mirrorScale = value
                }
            }
        }
        autoScrollJob?.cancel()
        autoScrollJob = scope.launch { autoScroll() }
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
        autoScrollJob?.cancel()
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
        // The auto scroll stops in the same call that ends the drag, so no scroll moves the slot the drop reads.
        if (reorder.isDragging.not()) autoScrollJob?.cancel()
        // A drop and a forced end both leave the drag settling.
        if (reorder.drag?.settling == true && settleJob?.isActive != true) {
            settleJob = scope.launch { settle() }
        }
    }

    /**
     * The drop: the mirror goes, the row is drawn at the drawn top again and slides back to its slot in 250 ms
     * (`ItemTouchHelper`'s recover animation) while a scaled row grows back to 1 (#958), then the pending list (if
     * any) is shown.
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
            coroutineScope {
                val scale = rowScale
                if (scale != 1f) {
                    launch {
                        animate(initialValue = scale, targetValue = 1f, animationSpec = DragScaleSpec) { value, _ ->
                            rowScale = value
                        }
                    }
                }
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
            }
        } else {
            // Not laid out: nothing to animate (the View's NO_POSITION case).
            hideMirror()
        }
        rowScale = 1f
        dispatch(reorder.settle())
    }

    private fun hideMirror() {
        mirrorScaleJob?.cancel()
        mirrorShown = false
        mirrorPresenter?.invoke(null)
    }

    /** How far the drawn row is past an edge in the direction of the finger's travel, or 0 (#958). */
    private fun autoScrollOutOfBounds(): Int {
        val layoutInfo = listState.layoutInfo
        return scheduleListAutoScrollOutOfBounds(
            drawnTop = drawnTop,
            rowHeight = draggedHeight,
            travelY = drawnTop - startTop,
            contentTop = 0,
            contentBottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
        )
    }

    /** The View list's scroll guard: the mirror's centre is more than 24 dp above or below the list (#958). */
    private fun scrollGuardBlocked(): Boolean = scheduleListScrollGuardBlocked(
        mirrorCenterY = mirrorPosition().y + draggedHeight / 2f,
        listHeight = listState.layoutInfo.viewportSize.height,
        margin = metrics.scrollGuardMargin
    )

    /**
     * The edge auto scroll of `ItemTouchHelper` (#958), for the whole drag. It waits until the drawn row is past an
     * edge, then scrolls every frame by [scheduleListAutoScrollStep] until the row is back in bounds. Any frame with
     * the row in bounds restarts the acceleration, as `ItemTouchHelper` does.
     *
<<<<<<< HEAD
     * The elapsed time comes from [awaitScheduleListFrames], so the animation system keeps the clock and the developer
     * animator scale does not change the speed. A long frame adds all of its time to the acceleration, as
     * `ItemTouchHelper` measures real time; only the distance of one frame is capped ([scheduleListAutoScrollDistance]).
     * The guard skips the scroll while the elapsed time goes on, as the View's guard reverts the scroll while
     * `ItemTouchHelper` keeps accelerating.
||||||| 3dc42d6d
     * The elapsed time comes from a linear animation whose value is its played time, so the animation system keeps
     * the clock. A long frame adds all of its time to the acceleration, as `ItemTouchHelper` measures real time; only
     * the distance of one frame is capped ([scheduleListAutoScrollDistance]). It runs with a duration scale of 1: `ItemTouchHelper` measures real time, so the developer animator
     * scale does not change the speed. The guard skips the scroll while the elapsed time goes on, as the View's
     * guard reverts the scroll while `ItemTouchHelper` keeps accelerating.
=======
     * Timing: this code handles no time value itself. It uses an animation as an internal timer: a linear animation
     * whose value is its played time, which the animation system computes from the frame times, so the timer depends
     * on the frame clock indirectly. It runs with a duration scale of 1, because `ItemTouchHelper` measures real time
     * and the developer animator scale must not change the speed. A long frame adds all of its time to the
     * acceleration; only the distance of one frame is capped. The guard skips the
     * scroll while the elapsed time goes on, as the View's guard reverts the scroll while `ItemTouchHelper` keeps
     * accelerating.
>>>>>>> origin/feature/issue958
     */
    private suspend fun autoScroll() {
        var elapsedMillis = 0f
<<<<<<< HEAD
        // Only decides when to start: the frames reset the acceleration themselves, also for a single in-bounds frame.
        snapshotFlow { autoScrollOutOfBounds() != 0 }.collectLatest { needed ->
            if (needed.not()) {
                elapsedMillis = 0f
                return@collectLatest
            }
            while (true) {
                try {
                    // Above user input, so the stop that a move's requestScrollToItem sends does not end it.
                    listState.scroll(MutatePriority.PreventUserInput) {
                        awaitScheduleListFrames { frameMillis ->
                            val outOfBounds = autoScrollOutOfBounds()
                            if (outOfBounds == 0) {
                                elapsedMillis = 0f
                                return@awaitScheduleListFrames
                            }
                            // The guard skips the step only; the acceleration goes on, as in the View.
                            elapsedMillis += frameMillis
                            if (scrollGuardBlocked()) return@awaitScheduleListFrames
                            val perFrame = scheduleListAutoScrollPerFrame(
                                outOfBounds = outOfBounds,
                                rowHeight = draggedHeight,
                                maxScrollPerFrame = metrics.maxAutoScrollPerFrame,
                                elapsedMillis = elapsedMillis
                            )
                            scrollBy(scheduleListAutoScrollDistance(perFrame = perFrame, frameMillis = frameMillis))
||||||| 3dc42d6d
        // Only decides when to start: the frames reset the acceleration themselves, also for a single in-bounds frame.
        snapshotFlow { autoScrollOutOfBounds() != 0 }.collectLatest { needed ->
            if (needed.not()) {
                elapsedMillis = 0f
                return@collectLatest
            }
            withContext(UnscaledMotionDurationScale) {
                while (true) {
                    try {
                        // Above user input, so the stop that a move's requestScrollToItem sends does not end it.
                        listState.scroll(MutatePriority.PreventUserInput) {
                            var playedMillis = 0f
                            animate(
                                initialValue = 0f,
                                targetValue = AUTO_SCROLL_SEGMENT_MILLIS.toFloat(),
                                animationSpec = AutoScrollClockSpec
                            ) { value, _ ->
                                val frameMillis = value - playedMillis
                                playedMillis = value
                                if (frameMillis <= 0f) return@animate
                                val outOfBounds = autoScrollOutOfBounds()
                                if (outOfBounds == 0) {
                                    elapsedMillis = 0f
                                    return@animate
                                }
                                // The guard skips the step only; the acceleration goes on, as in the View.
                                elapsedMillis += frameMillis
                                if (scrollGuardBlocked()) return@animate
                                val perFrame = scheduleListAutoScrollPerFrame(
                                    outOfBounds = outOfBounds,
                                    rowHeight = draggedHeight,
                                    maxScrollPerFrame = metrics.maxAutoScrollPerFrame,
                                    elapsedMillis = elapsedMillis
                                )
                                scrollBy(scheduleListAutoScrollDistance(perFrame = perFrame, frameMillis = frameMillis))
                            }
=======
        withContext(UnscaledMotionDurationScale) {
            while (true) {
                // The scroll lock is taken only while the row is out of bounds, so the scrollbar shows only then.
                snapshotFlow { autoScrollOutOfBounds() != 0 }.first { it }
                try {
                    // Above user input, so the stop that a move's requestScrollToItem sends does not end it.
                    listState.scroll(MutatePriority.PreventUserInput) {
                        var playedMillis = 0f
                        var inBoundsFrames = 0
                        animate(
                            initialValue = 0f,
                            targetValue = AUTO_SCROLL_SEGMENT_MILLIS.toFloat(),
                            animationSpec = AutoScrollClockSpec
                        ) { value, _ ->
                            val frameMillis = value - playedMillis
                            playedMillis = value
                            if (frameMillis <= 0f) return@animate
                            val step = scheduleListAutoScrollStep(
                                outOfBounds = autoScrollOutOfBounds(),
                                guardBlocked = scrollGuardBlocked(),
                                frameMillis = frameMillis,
                                elapsedMillis = elapsedMillis,
                                rowHeight = draggedHeight,
                                maxScrollPerFrame = metrics.maxAutoScrollPerFrame
                            )
                            elapsedMillis = step.elapsedMillis
                            if (step.distance != 0f) scrollBy(step.distance)
                            // Leave the lock only after a few frames in bounds, so a finger trembling at the edge
                            // does not take and release it, restart the timer and flip the scrollbar every frame.
                            inBoundsFrames = if (step.inBounds) inBoundsFrames + 1 else 0
                            if (inBoundsFrames >= AUTO_SCROLL_RELEASE_FRAMES) throw AutoScrollPause
>>>>>>> origin/feature/issue958
                        }
                    }
<<<<<<< HEAD
                } catch (e: CancellationException) {
                    // Another scroll stopped this one; go on unless the auto scroll itself ended. Yield, so a scroll
                    // that keeps the lock cannot make this loop spin.
||||||| 3dc42d6d
=======
                } catch (pause: AutoScrollPause) {
                    // Back in bounds: wait for the next time the row leaves them.
                } catch (e: CancellationException) {
                    // Another scroll stopped this one; go on unless the auto scroll itself ended. Yield, so a
                    // scroll that keeps the lock cannot make this loop spin.
>>>>>>> origin/feature/issue958
                    currentCoroutineContext().ensureActive()
                    yield()
                }
            }
        }
    }
}

/**
 * The pixel values of a drag from the list's density (#958).
 *
 * @property scaleTargetHeight 150 dp: the height a row with a link thumbnail shrinks to.
 * @property maxAutoScrollPerFrame 20 dp, rounded as `getDimensionPixelSize`: the most an auto scroll moves in a
 * 60 Hz frame.
 * @property scrollGuardMargin 24 dp: how far outside the list the mirror's centre may go before scrolling stops.
 */
internal data class ScheduleListDragMetrics(
    val scaleTargetHeight: Float = 0f,
    val maxAutoScrollPerFrame: Int = 0,
    val scrollGuardMargin: Float = 0f,
)

/** A DOWN on a drag handle, matched to the gesture by its pointer. */
private class ScheduleListHandlePress(val key: String, val pointerId: PointerId)

/**
 * The drag gesture for the whole list (#956 D2): reads the `Initial` pass, so it sees the pointer before the rows'
 * text fields and before the list's own scroll (#950), and it does not belong to a row, so the drag goes on when the
 * dragged row leaves the composition.
 *
 * A drag starts from a long press, or at once from a DOWN on a row's drag handle (#958): the handle reports its press
 * ([ScheduleListDragController.reportHandlePress]) in the `Main` pass of that DOWN, and this gesture takes it in the
 * `Final` pass of the same event.
 *
 * Nothing is consumed until the drag starts. After it, every pointer's changes are consumed until all pointers are
 * up, also after the drag was ended by a new list, so the rest of the gesture neither scrolls the list nor reaches a
 * field. Only the first pointer moves the drag. A cancelled pointer arrives as a release and drops the row.
 *
 * Callbacks are read when called, so they may change between compositions without restarting the gesture.
 *
 * @param canStartLongPress whether a long press on the row of a key starts a drag.
 * @param canStartFromHandle whether a press on the handle of a key starts a drag; `scrollInProgress` tells whether the
 * list was scrolling when the press arrived.
 * @param scaleNeeded whether the row of a key shrinks while dragged.
 */
internal fun Modifier.scheduleListDrag(
    controller: () -> ScheduleListDragController,
    canStartLongPress: (key: String) -> Boolean,
    canStartFromHandle: (key: String, scrollInProgress: Boolean) -> Boolean,
    scaleNeeded: (key: String) -> Boolean,
    onStarted: () -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        // Read before the list's scroll handles the DOWN, which stops a fling.
        val scrollingAtDown = controller().isListScrolling
        // The same DOWN after the rows' Main pass, where a handle reports its press.
        val downFinal = awaitPointerEvent(PointerEventPass.Final)
        val dragController = controller()
        val handleKey = dragController.takeHandlePress(down.id)
        val key = if (handleKey != null) {
            if (canStartFromHandle(handleKey, scrollingAtDown).not()) return@awaitEachGesture
            handleKey
        } else {
            val touchSlop = viewConfiguration.touchSlop
            // Not null when the pointer was released or moved beyond the touch slop before the long press.
            val endedBeforeLongPress = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var stillDown = true
                while (stillDown) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    // A change consumed by a detector before this one (drag-to-select, #959) cancels the long press,
                    // so a finger resting after drag-to-select ended cannot start a drag in the same gesture.
                    stillDown = change != null && change.pressed && change.isConsumed.not() &&
                        (change.position - down.position).getDistance() <= touchSlop
                }
            }
            if (endedBeforeLongPress != null) return@awaitEachGesture
            val longPressKey = dragController.keyAt(down.position) ?: return@awaitEachGesture
            if (canStartLongPress(longPressKey).not()) return@awaitEachGesture
            longPressKey
        }
        if (dragController.start(key, down.position, scaleNeeded = scaleNeeded(key)).not()) return@awaitEachGesture
        if (handleKey != null) downFinal.changes.forEach { if (it.id == down.id) it.consume() }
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

private val RecoverEasing = Easing { fraction -> accelerateDecelerateEasing(fraction) }

/** The View's drag scale animation: 250 ms with `OvershootInterpolator` (#958). */
private val DragScaleSpec = tween<Float>(
    durationMillis = 250,
    easing = Easing { fraction -> overshootEasing(fraction) }
)

<<<<<<< HEAD
||||||| 3dc42d6d
/** The auto scroll's clock runs in segments of this length; each segment only adds its played time. */
private const val AUTO_SCROLL_SEGMENT_MILLIS = 60_000

/** A linear animation whose value is its played time in milliseconds: the auto scroll's stopwatch. */
private val AutoScrollClockSpec = tween<Float>(durationMillis = AUTO_SCROLL_SEGMENT_MILLIS, easing = LinearEasing)

/** Real-time animation for the auto scroll, whatever the developer animator scale. */
private object UnscaledMotionDurationScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}
=======
/**
 * The length of one run of the auto scroll's timer animation: 10 minutes, longer than any drag, so a run never ends
 * while the row stays out of bounds (a new run skips its first frame). Its float value stays exact well below 1 ms.
 */
private const val AUTO_SCROLL_SEGMENT_MILLIS = 600_000

/** How many frames in a row the dragged row stays in bounds before the auto scroll leaves the scroll lock. */
private const val AUTO_SCROLL_RELEASE_FRAMES = 3

/** Ends a run of the auto scroll when the row is back in bounds. Not a cancellation: the drag goes on. */
private object AutoScrollPause : RuntimeException() {
    private fun readResolve(): Any = AutoScrollPause
    override fun fillInStackTrace(): Throwable = this
}

/** A linear animation whose value is its played time in milliseconds: the auto scroll's stopwatch. */
private val AutoScrollClockSpec = tween<Float>(durationMillis = AUTO_SCROLL_SEGMENT_MILLIS, easing = LinearEasing)

/** Real-time animation for the auto scroll, whatever the developer animator scale. */
private object UnscaledMotionDurationScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}
>>>>>>> origin/feature/issue958
