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

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

/**
 * How far the dragged row is drawn past an edge of the list's content, in the direction the finger travelled, or 0:
 * `ItemTouchHelper.scrollIfNecessary` for a vertical list. Up counts only while the finger travelled up since the
 * drag started, down only while it travelled down.
 *
 * @param drawnTop the row's drawn top in item pixels: its top when the drag started plus the finger's travel. The
 * unscaled position, as `ItemTouchHelper` uses it.
 * @param rowHeight the row's unscaled height.
 * @param travelY the finger's vertical travel since the drag started.
 * @param contentTop the top of the content area (after the content padding before the first item).
 * @param contentBottom the bottom of the content area (before the content padding after the last item).
 * @return negative above the top, positive below the bottom.
 *
 * @author Thalys
 */
internal fun scheduleListAutoScrollOutOfBounds(
    drawnTop: Float,
    rowHeight: Int,
    travelY: Float,
    contentTop: Int,
    contentBottom: Int,
): Int {
    val curY = drawnTop.toInt()
    val topDiff = curY - contentTop
    return when {
        travelY < 0f && topDiff < 0 -> topDiff
        travelY > 0f -> (curY + rowHeight - contentBottom).coerceAtLeast(0)
        else -> 0
    }
}

/**
 * The scroll of one 60 Hz frame for a row [outOfBounds] pixels past an edge:
 * `ItemTouchHelper.Callback.interpolateOutOfBoundsScroll`. The speed is capped by how far the row is out relative to
 * its own height and accelerates with t^5 over the first 2 seconds of scrolling; it is at least 1 pixel.
 *
 * @param rowHeight the dragged row's unscaled height.
 * @param maxScrollPerFrame 20 dp in pixels.
 * @param elapsedMillis how long the list has been scrolling since the row went out of bounds.
 *
 * @author Thalys
 */
internal fun scheduleListAutoScrollPerFrame(
    outOfBounds: Int,
    rowHeight: Int,
    maxScrollPerFrame: Int,
    elapsedMillis: Float,
): Int {
    if (outOfBounds == 0) return 0
    val direction = sign(outOfBounds.toFloat())
    val outOfBoundsRatio = if (rowHeight <= 0) 1f else min(1f, abs(outOfBounds).toFloat() / rowHeight)
    val cappedScroll = (direction * maxScrollPerFrame * dragViewScrollCap(outOfBoundsRatio)).toInt()
    val timeRatio = min(1f, elapsedMillis / DRAG_SCROLL_ACCELERATION_LIMIT_TIME_MILLIS)
    val value = (cappedScroll * dragScrollAcceleration(timeRatio)).toInt()
    return if (value == 0) direction.toInt() else value
}

/**
 * The distance to scroll in a frame that lasted [frameMillis], for a speed of [perFrame] pixels per 60 Hz frame, so
 * every refresh rate scrolls as far in the same time. A frame counts for at most three 60 Hz frames, so a long pause
 * (a dropped frame or a GC) does not jump the list far ahead of the dragged row's moves.
 *
 * @author Thalys
 */
internal fun scheduleListAutoScrollDistance(perFrame: Int, frameMillis: Float): Float =
    perFrame * frameMillis.coerceAtMost(MAX_FRAME_MILLIS) / FRAME_MILLIS_60HZ

/**
 * The View list's `ScrollGuard`: scrolling stops while the mirror's centre is more than [margin] above or below the
 * list.
 *
 * @param mirrorCenterY the centre of the mirror's unscaled frame, in list pixels (0 is the list's top edge).
 * @param listHeight the list's height, content padding included.
 *
 * @author Thalys
 */
internal fun scheduleListScrollGuardBlocked(mirrorCenterY: Float, listHeight: Int, margin: Float): Boolean =
    mirrorCenterY < -margin || mirrorCenterY > listHeight + margin

/** `ItemTouchHelper.sDragViewScrollCapInterpolator`. */
private fun dragViewScrollCap(t: Float): Float {
    val u = t - 1f
    return u * u * u * u * u + 1f
}

/** `ItemTouchHelper.sDragScrollInterpolator`. */
private fun dragScrollAcceleration(t: Float): Float = t * t * t * t * t

private const val DRAG_SCROLL_ACCELERATION_LIMIT_TIME_MILLIS = 2000f
private const val FRAME_MILLIS_60HZ = 1000f / 60f
private const val MAX_FRAME_MILLIS = FRAME_MILLIS_60HZ * 3
