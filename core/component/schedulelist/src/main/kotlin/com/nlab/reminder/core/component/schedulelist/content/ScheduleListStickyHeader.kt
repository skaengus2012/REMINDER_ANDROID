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
import com.nlab.reminder.core.component.schedulelist.ui.content.StickyHeaderItem

/**
 * A row the list shows: its index in the list and the top of the row, measured from the top of the list.
 *
 * @author Thalys
 */
internal data class ScheduleListVisibleRow(val index: Int, val offset: Int)

/**
 * The positions of the rows that can stick to the top of the list (group and sub group headers), in order.
 * Computed once for each list of rows.
 *
 * @author Thalys
 */
internal fun scheduleListStickyHeaderIndices(items: List<ScheduleListItem>): List<Int> =
    items.indices.filter { index -> items[index] is StickyHeaderItem }

/**
 * The header that sticks to the top: the last header at or before the first visible row, even when that row is only
 * partly visible or is the header itself. Null when no header comes before it.
 * Same rule as the View list (`ScheduleListStickyHeaderAdapter.findStickyHeaderForItem`).
 *
 * @param headerIndices from [scheduleListStickyHeaderIndices]
 * @author Thalys
 */
internal fun scheduleListStickyHeaderIndex(headerIndices: List<Int>, firstVisibleIndex: Int): Int? {
    if (firstVisibleIndex < 0) return null
    val found = headerIndices.binarySearch(firstVisibleIndex)
    val position = if (found >= 0) found else -found - 2
    return headerIndices.getOrNull(position)
}

/**
 * How far the sticky header moves up, as 0 or a negative value. The next header after the sticky one pushes it up
 * once that header's top is above the sticky header's bottom; until then the sticky header sits at the top.
 * Same rule as the View list (`StickyHeaderHelper`).
 *
 * @param stickyIndex from [scheduleListStickyHeaderIndex]
 * @param headerIndices from [scheduleListStickyHeaderIndices]
 * @param visibleRows the rows the list shows, in order
 * @param stickyHeight the measured height of the sticky header
 * @author Thalys
 */
internal fun scheduleListStickyHeaderOffset(
    stickyIndex: Int,
    headerIndices: List<Int>,
    visibleRows: List<ScheduleListVisibleRow>,
    stickyHeight: Int,
): Int = scheduleListStickyHeaderOffset(
    stickyIndex = stickyIndex,
    headerIndices = headerIndices,
    visibleRowCount = visibleRows.size,
    indexAt = { visibleRows[it].index },
    offsetAt = { visibleRows[it].offset },
    stickyHeight = stickyHeight
)

/**
 * [scheduleListStickyHeaderOffset] that reads the visible rows through [indexAt] and [offsetAt], so the caller does
 * not build a list on every layout pass.
 *
 * @author Thalys
 */
internal inline fun scheduleListStickyHeaderOffset(
    stickyIndex: Int,
    headerIndices: List<Int>,
    visibleRowCount: Int,
    indexAt: (Int) -> Int,
    offsetAt: (Int) -> Int,
    stickyHeight: Int,
): Int {
    val stickyPosition = headerIndices.binarySearch(stickyIndex)
    if (stickyPosition < 0) return 0
    // The sticky header is the last one at or before the first visible row, so the next one is the first header
    // that can be visible below it.
    val nextHeaderIndex = headerIndices.getOrNull(stickyPosition + 1) ?: return 0
    for (row in 0 until visibleRowCount) {
        if (indexAt(row) != nextHeaderIndex) continue
        val nextHeaderTop = offsetAt(row)
        return if (stickyHeight < nextHeaderTop) 0 else minOf(0, nextHeaderTop - stickyHeight)
    }
    return 0
}
