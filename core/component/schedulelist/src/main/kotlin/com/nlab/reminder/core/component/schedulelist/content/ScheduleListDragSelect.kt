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

import com.nlab.reminder.core.data.model.ScheduleId
import kotlin.math.max

/**
 * The rows of the shown list for drag-to-select (#959): every row's key in list order, and its plan's id, or `null`
 * for a row without a plan (a header, a form).
 *
 * @author Thalys
 */
internal class ScheduleListDragSelectRows(
    val keys: List<String>,
    val ids: List<ScheduleId?>,
) {
    init {
        require(keys.size == ids.size) { "Every key needs an id or null." }
    }

    /** The index of each key, built once per list on first use, so every step of a drag-to-select is not a scan. */
    val indexOfKey: Map<String, Int> by lazy(LazyThreadSafetyMode.NONE) {
        val indexes = HashMap<String, Int>(keys.size)
        keys.forEachIndexed { index, key -> indexes[key] = index }
        indexes
    }

    /** The plans in the list, built once per list on first use. */
    val shownIds: Set<ScheduleId> by lazy(LazyThreadSafetyMode.NONE) { ids.filterNotNullTo(HashSet()) }
}

/**
 * A running drag-to-select (#959): every plan between the start row and the end row (the last row under the finger)
 * takes [value]; a plan that leaves the range gets back the value it had when it entered (D19: moving back toward the
 * start shrinks the range, crossing the start clears the other side).
 *
 * @property value what the range sets: the opposite of the start plan's selection when the drag started.
 * @property recorded every plan in the range, with the value it had when it entered the range this time.
 *
 * @author Thalys
 */
internal data class ScheduleListDragSelect(
    val startKey: String,
    val endKey: String,
    val value: Boolean,
    val recorded: Map<ScheduleId, Boolean>,
) {
    /** The plans in the range. */
    val range: Set<ScheduleId> get() = recorded.keys
}

/**
 * One step of drag-to-select.
 *
 * @property select the state after the step, or `null` when drag-to-select ended.
 * @property selection the selection to apply: the whole wanted state of the range (not only what changed), so a sync
 * that changed a plan inside the range is undone, and the value of each plan that just left the range.
 *
 * @author Thalys
 */
internal class ScheduleListDragSelectStep(
    val select: ScheduleListDragSelect?,
    val selection: Map<ScheduleId, Boolean>,
)

/**
 * Starts drag-to-select on the row of [startKey]: its plan takes the opposite of its selection at once, as a tap
 * does (#955). `null` when the row has no plan or is not in [rows].
 *
 * @param isSelected the latest decided selection of a plan.
 */
internal fun scheduleListDragSelectStart(
    startKey: String,
    rows: ScheduleListDragSelectRows,
    isSelected: (ScheduleId) -> Boolean,
): ScheduleListDragSelectStep? {
    val index = rows.indexOfKey[startKey] ?: return null
    val id = rows.ids[index] ?: return null
    val selected = isSelected(id)
    val select = ScheduleListDragSelect(
        startKey = startKey,
        endKey = startKey,
        value = selected.not(),
        recorded = mapOf(id to selected)
    )
    return ScheduleListDragSelectStep(select = select, selection = mapOf(id to select.value))
}

/**
 * The range for the row of [endKey] in [rows], the current list: every plan between the start row and that row, in
 * list order. A `null` [endKey] (no row under the finger) keeps the last end row. While the end row is not in [rows],
 * the range stays as it is. When the start row is not in [rows], drag-to-select ends and nothing changes. A plan that
 * is no longer in [rows] (deleted elsewhere) is dropped from the range and never written back.
 *
 * @param isSelected the latest decided selection of a plan, recorded when it enters the range.
 */
internal fun ScheduleListDragSelect.moveTo(
    endKey: String?,
    rows: ScheduleListDragSelectRows,
    isSelected: (ScheduleId) -> Boolean,
): ScheduleListDragSelectStep {
    val startIndex = rows.indexOfKey[startKey]
        ?: return ScheduleListDragSelectStep(select = null, selection = emptyMap())
    val nextEndKey = endKey ?: this.endKey
    val endIndex = rows.indexOfKey[nextEndKey]
    val shownRecorded = recorded.filterKeys { it in rows.shownIds }
    if (endIndex == null) {
        return ScheduleListDragSelectStep(
            select = copy(recorded = shownRecorded),
            selection = shownRecorded.mapValues { value }
        )
    }
    val rangeIds = (minOf(startIndex, endIndex)..maxOf(startIndex, endIndex)).mapNotNull { rows.ids[it] }
    val nextRecorded = rangeIds.associateWith { id -> recorded[id] ?: isSelected(id) }
    val selection = buildMap {
        shownRecorded.forEach { (id, valueBefore) -> if (id !in nextRecorded) put(id, valueBefore) }
        rangeIds.forEach { id -> put(id, value) }
    }
    return ScheduleListDragSelectStep(
        select = copy(endKey = nextEndKey, recorded = nextRecorded),
        selection = selection
    )
}

/**
 * The height of each auto scroll hotspot at the top and the bottom of the list: a quarter of [listHeight] (content
 * padding included), at least [minHeight] (120 dp), in whole pixels as the View's `hotspotHeight`.
 */
internal fun scheduleListDragSelectHotspot(listHeight: Int, minHeight: Float): Int =
    max(listHeight * HOTSPOT_LIST_RATIO, minHeight).toInt()

/**
 * The auto scroll speed of drag-to-select for a finger at [y] (list pixels, 0 is the list's top edge), in pixels per
 * 15 ms: negative up in the top hotspot (`(hotspot − y) / 2`), positive down in the bottom one (`(y − bottomStart) / 2`),
 * 0 elsewhere, outside the list too. The View's integer maths: the float is truncated, then halved. Both hotspots
 * include their edges, and the top one wins where they overlap on a short list.
 *
 * @param listHeight the list's height, content padding included (the View's `measuredHeight`).
 */
internal fun scheduleListDragSelectScrollVelocity(y: Float, listHeight: Int, hotspot: Int): Int {
    val bottomStart = listHeight - hotspot
    return when {
        y >= 0f && y <= hotspot -> -((hotspot.toFloat() - y).toInt() / 2)
        // The View's expression as written (`MultiSelectTouchListener`), so the float rounds the same as there.
        y >= bottomStart && y <= listHeight -> ((y + listHeight) - (bottomStart + listHeight).toFloat()).toInt() / 2
        else -> 0
    }
}

/**
 * The distance to scroll in a frame that lasted [frameMillis], for a [velocity] in pixels per 15 ms (the View scrolls
 * that far every 15 ms), so every refresh rate scrolls as far in the same time. A frame counts for at most three
 * 60 Hz frames, as the drag's auto scroll (#958), so a long pause does not jump the list.
 */
internal fun scheduleListDragSelectScrollDistance(velocity: Int, frameMillis: Float): Float =
    velocity * frameMillis.coerceAtMost(MAX_FRAME_MILLIS) / SCROLL_STEP_MILLIS

private const val HOTSPOT_LIST_RATIO = 0.25f
private const val SCROLL_STEP_MILLIS = 15f
private const val MAX_FRAME_MILLIS = 1000f / 60f * 3
