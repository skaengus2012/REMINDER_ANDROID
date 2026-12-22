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

/**
 * Where one row of the lazy list is laid out, in viewport pixels.
 *
 * @property top the laid-out top, not the animated one (as `View.getTop()` during an item animation).
 * @property size the unscaled height.
 *
 * @author Thalys
 */
internal data class ScheduleListDragRowBounds(
    val key: String,
    val top: Int,
    val size: Int,
) {
    val bottom: Int get() = top + size
}

/**
 * The row the dragged row moves to, or `null` for no move: the swap rule of `ItemTouchHelper` (`moveIfNecessary`,
 * `findSwapTargets`, `chooseDropTarget`, the View list's `onMove`) for a vertical list.
 *
 * - Nothing moves until the drawn row is half of its own height away from its slot.
 * - Candidates are the other rows that overlap the drawn row (touching edges count), nearest centre first.
 * - Moving down, a candidate counts when its bottom is above the drawn bottom and below the slot bottom; moving up,
 *   when its top is below the drawn top and above the slot top. The one whose edge is furthest from the drawn edge
 *   wins, so the row next to the slot goes first; a tie goes to the nearer centre.
 * - The winner is rejected, not skipped, when it is not movable or lies outside the fully visible rows, as `onMove`
 *   returns false in the View list. When no row is fully visible, the range is not checked.
 *
 * @param draggedKey the dragged row; no move when it is not in [rows].
 * @param drawnTop where the dragged row is drawn: its top when the drag started plus the finger's travel.
 * @param rows the laid-out rows, in list order.
 * @param fullyVisibleStart the first pixel of the viewport after the content padding.
 * @param fullyVisibleEnd the last pixel of the viewport before the content padding (exclusive).
 *
 * @author Thalys
 */
internal fun scheduleListDragTargetKey(
    draggedKey: String,
    drawnTop: Float,
    rows: List<ScheduleListDragRowBounds>,
    fullyVisibleStart: Int,
    fullyVisibleEnd: Int,
    isMovable: (key: String) -> Boolean,
): String? {
    val slot = rows.firstOrNull { it.key == draggedKey } ?: return null
    val dy = drawnTop - slot.top
    if (abs(dy) < slot.size * MOVE_THRESHOLD) return null

    val drawnBottom = drawnTop + slot.size
    val drawnCenter = drawnTop + slot.size / 2f
    val candidates = rows
        .filter { row -> row.key != draggedKey && row.bottom >= drawnTop && row.top <= drawnBottom }
        .sortedBy { row -> abs(drawnCenter - (row.top + row.size / 2f)) }

    var winner: ScheduleListDragRowBounds? = null
    var winnerScore = -1f
    for (candidate in candidates) {
        val score = if (dy > 0) {
            val diff = candidate.bottom - drawnBottom
            if (diff < 0 && candidate.bottom > slot.bottom) abs(diff) else continue
        } else {
            val diff = candidate.top - drawnTop
            if (diff > 0 && candidate.top < slot.top) abs(diff) else continue
        }
        if (score > winnerScore) {
            winnerScore = score
            winner = candidate
        }
    }
    if (winner == null || isMovable(winner.key).not()) return null

    val fullyVisibleIndices = rows.indices.filter { index ->
        rows[index].top >= fullyVisibleStart && rows[index].bottom <= fullyVisibleEnd
    }
    if (fullyVisibleIndices.isNotEmpty()) {
        val winnerIndex = rows.indexOf(winner)
        if (winnerIndex !in fullyVisibleIndices.first()..fullyVisibleIndices.last()) return null
    }
    return winner.key
}

/** `ItemTouchHelper.Callback.getMoveThreshold`. */
private const val MOVE_THRESHOLD = 0.5f
