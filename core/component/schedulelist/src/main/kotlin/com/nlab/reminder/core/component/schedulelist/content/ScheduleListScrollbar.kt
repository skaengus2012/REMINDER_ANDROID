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
import kotlinx.coroutines.flow.transformLatest
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * A row of a lazy list as the scrollbar sees it. [offset] is the distance of the row's top from the list's top.
 *
 * @author Thalys
 */
internal data class ScrollbarItem(val index: Int, val offset: Int, val size: Int)

/**
 * The scrollbar thumb, in pixels along the track, which starts at the list's top.
 *
 * @author Thalys
 */
internal data class ScrollbarThumb(val offset: Int, val length: Int)

/**
 * Computes the thumb the way the View list's scrollbar does, so the two lists match:
 * - extent, range and offset as RecyclerView's `LinearLayoutManager` computes them with a smooth scrollbar, from the
 *   rows that are visible between the list's top and [contentEnd] (the bottom content padding is left out);
 * - thumb length and position as the platform scrollbar drawable computes them, with a minimum length of twice the
 *   [thickness]. The track ends at [contentEnd].
 *
 * @return null when there is nothing to draw: no visible rows, or all content fits.
 * @author Thalys
 */
internal fun computeScrollbarThumb(
    visibleItems: List<ScrollbarItem>,
    totalItemCount: Int,
    contentEnd: Int,
    thickness: Int,
): ScrollbarThumb? {
    if (totalItemCount <= 0 || contentEnd <= 0) return null
    var first: ScrollbarItem? = null
    var last: ScrollbarItem? = null
    for (item in visibleItems) {
        if (item.offset >= contentEnd || item.offset + item.size <= 0) continue
        if (first == null || item.index < first.index) first = item
        if (last == null || item.index > last.index) last = item
    }
    if (first == null || last == null) return null

    val laidOutArea = last.offset + last.size - first.offset
    val laidOutCount = last.index - first.index + 1
    val averageSize = laidOutArea.toFloat() / laidOutCount
    val extent = min(contentEnd, laidOutArea)
    val range = (averageSize * totalItemCount).toInt()
    if (extent <= 0 || range <= extent) return null

    val scrollOffset = (first.index * averageSize - first.offset).roundToInt()
    val track = contentEnd
    val length = min(track, maxOf((track.toFloat() * extent / range).roundToInt(), thickness * 2))
    val thumbOffset = ((track - length).toFloat() * scrollOffset / (range - extent))
        .roundToInt()
        .coerceIn(0, track - length)
    return ScrollbarThumb(offset = thumbOffset, length = length)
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
 * @receiver the scroll position from [scrollbarScrollPosition] while a scroll is in progress, otherwise
 * [SCROLLBAR_NOT_SCROLLING].
 * @author Thalys
 */
internal fun Flow<Long>.toScrollbarVisibility(
    hideDelay: Duration = 300.milliseconds
): Flow<Boolean> = filter { it != SCROLLBAR_NOT_SCROLLING }
    .distinctUntilChanged()
    .transformLatest {
        emit(true)
        delay(hideDelay)
        emit(false)
    }
    .distinctUntilChanged()
