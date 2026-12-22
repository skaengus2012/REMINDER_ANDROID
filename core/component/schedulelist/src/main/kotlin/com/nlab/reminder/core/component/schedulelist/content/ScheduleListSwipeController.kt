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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The two clamp animations of the View list. */
internal enum class ScheduleListSwipeAnimation {
    /** To the open width: `DecelerateInterpolator(2.5)`, 250 ms. */
    Open,

    /** To 0: `AccelerateInterpolator()`, 250 ms after a 100 ms delay. */
    Close,
}

/**
 * The swipe clamps of one list (#960): the offset of every row whose clamp is not closed, the swipe that follows a
 * finger, and the rows whose delete button was pressed (#822).
 *
 * Offsets are snapshot state read per key, so a row reads only its own offset, in layout and drawing. Rows that are
 * closed have no entry. Animations run in [scope] through [animate], which calls `onValue` with each value and returns
 * when it ends; cancelling its job stops it at once (`Job.cancel`), which a new animation or a swipe start does.
 * Call every function on the thread of [scope]'s dispatcher (the main thread for a UI scope).
 *
 * Mirrors `ScheduleListItemTouchCallback`:
 * - a swipe start stops any animation on its row and goes on from its offset; every other row closes;
 * - a release opens or closes ([scheduleListSwipeSettleTarget]); an animation of the same kind already running on the
 *   row is not started again;
 * - [onDown] closes every clamp unless the DOWN lands on the uncovered clamp of the row that was swiped last;
 * - [closeAll] closes every clamp (a user scroll, selection mode, a drag start), [reset] drops one at once (the row
 *   left the composition or its schedule changed).
 *
 * @author Thalys
 */
internal class ScheduleListSwipeController(
    private val scope: CoroutineScope,
    private val animate: suspend (
        from: Float,
        to: Float,
        animation: ScheduleListSwipeAnimation,
        onValue: (Float) -> Unit
    ) -> Unit,
) {
    private val clamps = mutableStateMapOf<String, Clamp>()
    private val deleting = linkedSetOf<String>()

    /** The row whose swipe follows a finger, or `null`. */
    var swipingKey: String? = null
        private set

    /**
     * The row swiped last, whose uncovered clamp a DOWN may press (the View's `curSwipingViewHolder`); `null` after a
     * close of every clamp.
     */
    var lastSwipedKey: String? = null
        private set

    private var pivot = 0f

    /** Whether a swipe follows a finger; a drag cannot start meanwhile (#932 contract). */
    val ownsGesture: Boolean get() = swipingKey != null

    /** The rows whose delete button was pressed and that have not left the composition or changed since. */
    val deletingKeys: Set<String> get() = deleting

    /** The rows with a clamp (open, opening or closing) or a pressed delete; checked when a new list arrives. */
    val clampedOrDeletingKeys: Set<String> get() = clamps.keys + deleting

    /**
     * Whether the gesture that is down stopped a scroll with its DOWN. The list's own drag then starts at once, and
     * that start does not close the clamps: the View's RecyclerView goes from settling, not from idle, to dragging.
     */
    var downStoppedScroll: Boolean = false

    /** The offset of [key]'s row; 0 when it is closed. Snapshot state. */
    fun offsetOf(key: String): Float = clamps[key]?.offset ?: 0f

    /**
     * The first DOWN of a gesture on the row of [key] (`null`: no row there). Closes every clamp unless the DOWN is
     * [inClampArea] of the row swiped last, as the View's `removeSwipeClampWith`. A DOWN where no row is changes
     * nothing, as in the View.
     */
    fun onDown(key: String?, inClampArea: Boolean) {
        if (key == null) return
        if (key == lastSwipedKey && inClampArea) return
        closeAll()
    }

    /** A finger starts swiping [key]'s row. */
    fun start(key: String) {
        // The View closes every clamp when it checks a swipe, then cancels the close of the swiped row.
        clamps.keys.filter { it != key }.forEach(::close)
        val clamp = clamps.getOrPut(key) { Clamp() }
        clamp.stopAnimation()
        pivot = clamp.offset
        swipingKey = key
        lastSwipedKey = key
    }

    /** The finger swiping [key] is at [dragX] from its DOWN. Ignored when the swipe ended (for example a close). */
    fun swipeTo(key: String, dragX: Float, clampWidth: Float, isRtl: Boolean) {
        if (swipingKey != key) return
        val clamp = clamps.getOrPut(key) { Clamp() }
        clamp.offset = scheduleListSwipeOffset(pivot = pivot, dragX = dragX, clampWidth = clampWidth, isRtl = isRtl)
    }

    /** The finger swiping [key] is up or cancelled: the row opens or closes. */
    fun release(key: String, clampWidth: Float, isRtl: Boolean) {
        if (swipingKey != key) return
        swipingKey = null
        val clamp = clamps[key] ?: return
        val target = scheduleListSwipeSettleTarget(offset = clamp.offset, clampWidth = clampWidth, isRtl = isRtl)
        if (target == 0f) close(key) else animateTo(key, target, ScheduleListSwipeAnimation.Open)
    }

    /** Closes every clamp, a swipe that follows a finger included (it stops following). */
    fun closeAll() {
        swipingKey = null
        lastSwipedKey = null
        clamps.keys.toList().forEach(::close)
    }

    /** Drops [key]'s clamp at once, without an animation, and forgets a pressed delete of it. */
    fun reset(key: String) {
        deleting -= key
        if (swipingKey == key) swipingKey = null
        if (lastSwipedKey == key) lastSwipedKey = null
        clamps.remove(key)?.stopAnimation()
    }

    /** The delete button of [key]'s row was pressed (#822). */
    fun markDeleting(key: String) {
        deleting += key
    }

    /** Stops every animation, for a list that leaves the composition. */
    fun dispose() {
        clamps.values.forEach { it.stopAnimation() }
        clamps.clear()
        deleting.clear()
        swipingKey = null
        lastSwipedKey = null
    }

    private fun close(key: String) {
        animateTo(key, 0f, ScheduleListSwipeAnimation.Close)
    }

    private fun animateTo(key: String, target: Float, animation: ScheduleListSwipeAnimation) {
        val clamp = clamps[key] ?: return
        if (clamp.animation == animation && clamp.job?.isActive == true) return
        clamp.stopAnimation()
        if (clamp.offset == target) {
            if (target == 0f) clamps.remove(key)
            return
        }
        clamp.animation = animation
        // Undispatched, so the first value is set in the call that starts it, as a ValueAnimator's start.
        clamp.job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            animate(clamp.offset, target, animation) { value -> clamp.offset = value }
            clamp.offset = target
            clamp.animation = null
            clamp.job = null
            if (target == 0f && clamps[key] === clamp) clamps.remove(key)
        }
    }

    private class Clamp {
        var offset by mutableFloatStateOf(0f)
        var animation: ScheduleListSwipeAnimation? = null
        var job: Job? = null

        fun stopAnimation() {
            job?.cancel()
            job = null
            animation = null
        }
    }
}
