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

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The visible rows of a lazy list as the scrollbar reads them, by position (0 until [count]). [offset] is the
 * distance of the row's top from the list's top. An interface, so the list's own row info is read in place and
 * drawing a frame allocates nothing.
 *
 * @author Thalys
 */
internal interface ScrollbarItems {
    val count: Int
    fun index(position: Int): Int
    fun offset(position: Int): Int
    fun size(position: Int): Int
}

/**
 * What [computeScrollbarThumb] returns when there is nothing to draw.
 *
 * @author Thalys
 */
internal const val NO_SCROLLBAR_THUMB: Long = -1L

/**
 * The thumb's distance from the track's top, in pixels, from a value of [computeScrollbarThumb].
 *
 * @author Thalys
 */
internal fun scrollbarThumbOffset(thumb: Long): Int = (thumb shr 32).toInt()

/**
 * The thumb's length, in pixels, from a value of [computeScrollbarThumb].
 *
 * @author Thalys
 */
internal fun scrollbarThumbLength(thumb: Long): Int = thumb.toInt()

/**
 * Computes the thumb the way the View list's scrollbar does, so the two lists match:
 * - extent, range and offset as RecyclerView's `LinearLayoutManager` computes them with a smooth scrollbar, from the
 *   rows that are visible between the list's top and [contentEnd] (the bottom content padding is left out);
 * - thumb length and position as the platform scrollbar drawable computes them, with a minimum length of twice the
 *   [thickness]. The track starts at the list's top and ends at [contentEnd].
 *
 * @return the thumb's offset and length packed into one value (read them with [scrollbarThumbOffset] and
 * [scrollbarThumbLength]), or [NO_SCROLLBAR_THUMB] when there is nothing to draw: no visible rows, or all content
 * fits.
 * @author Thalys
 */
internal fun computeScrollbarThumb(
    items: ScrollbarItems,
    totalItemCount: Int,
    contentEnd: Int,
    thickness: Int,
): Long {
    if (totalItemCount <= 0 || contentEnd <= 0) return NO_SCROLLBAR_THUMB
    var first = -1
    var last = -1
    for (position in 0 until items.count) {
        val offset = items.offset(position)
        if (offset >= contentEnd || offset + items.size(position) <= 0) continue
        val index = items.index(position)
        if (first == -1 || index < items.index(first)) first = position
        if (last == -1 || index > items.index(last)) last = position
    }
    if (first == -1) return NO_SCROLLBAR_THUMB

    val firstIndex = items.index(first)
    val firstOffset = items.offset(first)
    val laidOutArea = items.offset(last) + items.size(last) - firstOffset
    val laidOutCount = items.index(last) - firstIndex + 1
    val averageSize = laidOutArea.toFloat() / laidOutCount
    val extent = min(contentEnd, laidOutArea)
    val range = (averageSize * totalItemCount).toInt()
    if (extent <= 0 || range <= extent) return NO_SCROLLBAR_THUMB

    val scrollOffset = (firstIndex * averageSize - firstOffset).roundToInt()
    val track = contentEnd
    val length = min(track, maxOf((track.toFloat() * extent / range).roundToInt(), thickness * 2))
    val thumbOffset = ((track - length).toFloat() * scrollOffset / (range - extent))
        .roundToInt()
        .coerceIn(0, track - length)
    return (thumbOffset.toLong() shl 32) or (length.toLong() and 0xFFFFFFFFL)
}

/**
 * The value [toScrollbarVisibility] takes while no scroll is in progress.
 *
 * @author Thalys
 */
internal const val SCROLLBAR_NOT_SCROLLING: Long = Long.MIN_VALUE

/**
 * Packs a scroll position (first visible index and its offset) into one value for [toScrollbarVisibility], so
 * reading it on every frame allocates nothing.
 *
 * @author Thalys
 */
internal fun scrollbarScrollPosition(index: Int, offset: Int): Long =
    (index.toLong() shl 32) or (offset.toLong() and 0xFFFFFFFFL)

/**
 * Whether the scrollbar is shown, as the platform scrollbar of the View list does: it shows when a scroll moves the
 * list, and hides [hideDelay] after the last move, before it fades out. A finger held still during a drag does not
 * keep it shown. A position that changes while no scroll is in progress (rows added above) does not show it.
 *
 * With [initialHideDelay], it also shows as soon as collection starts and hides after that delay, as the View list
 * shows its scrollbar for a moment when its window becomes visible. A scroll in that time shows it as usual.
 *
 * @receiver the scroll position from [scrollbarScrollPosition] while a scroll is in progress, otherwise
 * [SCROLLBAR_NOT_SCROLLING].
 * @author Thalys
 */
internal fun Flow<Long>.toScrollbarVisibility(
    hideDelay: Duration = 300.milliseconds,
    initialHideDelay: Duration? = null,
): Flow<Boolean> {
    val hideDelays = filter { it != SCROLLBAR_NOT_SCROLLING }
        .distinctUntilChanged()
        .map { hideDelay }
    return (if (initialHideDelay == null) hideDelays else hideDelays.onStart { emit(initialHideDelay) })
        .transformLatest { delayBeforeHide ->
            emit(true)
            delay(delayBeforeHide)
            emit(false)
        }
        .distinctUntilChanged()
}
