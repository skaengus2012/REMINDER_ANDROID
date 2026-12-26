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
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Drag-to-select (#959): the start, the range with its revert (D19), the hotspot and its auto scroll.
 *
 * @author Thalys
 */
class ScheduleListDragSelectTest {
    /** Rows `h` (a header) and `p1` to `p6` (plans with ids 1 to 6). */
    private val rows = ScheduleListDragSelectRows(
        keys = listOf("h", "p1", "p2", "p3", "p4", "p5", "p6"),
        ids = listOf(null, id(1), id(2), id(3), id(4), id(5), id(6)),
    )

    private class Selection(initial: Set<ScheduleId> = emptySet()) {
        val ids = initial.toMutableSet()
        fun isSelected(id: ScheduleId): Boolean = id in ids
        fun apply(changes: Map<ScheduleId, Boolean>) {
            changes.forEach { (id, selected) -> if (selected) ids += id else ids -= id }
        }
    }

    private fun Selection.start(key: String, rows: ScheduleListDragSelectRows = this@ScheduleListDragSelectTest.rows) =
        scheduleListDragSelectStart(startKey = key, rows = rows, isSelected = ::isSelected)!!
            .also { apply(it.selection) }
            .select!!

    private fun Selection.move(
        select: ScheduleListDragSelect,
        endKey: String?,
        rows: ScheduleListDragSelectRows = this@ScheduleListDragSelectTest.rows,
    ): ScheduleListDragSelect? = select.moveTo(endKey = endKey, rows = rows, isSelected = ::isSelected)
        .also { apply(it.selection) }
        .select

    @Test
    fun `Given an unselected plan, When drag-to-select starts on it, Then it selects and the plan is selected at once`() {
        val selection = Selection()
        val select = selection.start("p2")

        assertThat(select.value, equalTo(true))
        assertThat(selection.ids, equalTo(setOf(id(2))))
    }

    @Test
    fun `Given a selected plan, When drag-to-select starts on it, Then it deselects and the plan is deselected at once`() {
        val selection = Selection(setOf(id(2), id(3)))
        val select = selection.start("p2")

        assertThat(select.value, equalTo(false))
        assertThat(selection.ids, equalTo(setOf(id(3))))
    }

    @Test
    fun `Given a row without a plan or a key not in the list, When drag-to-select starts, Then it does not start`() {
        assertThat(scheduleListDragSelectStart(startKey = "h", rows = rows, isSelected = { false }), nullValue())
        assertThat(scheduleListDragSelectStart(startKey = "x", rows = rows, isSelected = { false }), nullValue())
    }

    @Test
    fun `Given a selecting drag, When the finger moves down, Then every plan between start and finger is selected`() {
        val selection = Selection()
        val select = selection.move(selection.start("p2"), endKey = "p4")!!

        assertThat(selection.ids, equalTo(setOf(id(2), id(3), id(4))))
        assertThat(select.range, equalTo(setOf(id(2), id(3), id(4))))
    }

    @Test
    fun `Given a selecting drag, When the finger moves back toward the start, Then the range shrinks`() {
        val selection = Selection()
        var select = selection.move(selection.start("p2"), endKey = "p5")!!
        select = selection.move(select, endKey = "p3")!!

        assertThat(selection.ids, equalTo(setOf(id(2), id(3))))
        assertThat(select.range, equalTo(setOf(id(2), id(3))))
    }

    @Test
    fun `Given a selecting drag down, When the finger crosses the start upward, Then the lower side is cleared`() {
        val selection = Selection()
        var select = selection.move(selection.start("p3"), endKey = "p5")!!
        select = selection.move(select, endKey = "p1")!!

        assertThat(selection.ids, equalTo(setOf(id(1), id(2), id(3))))
        assertThat(select.range, equalTo(setOf(id(1), id(2), id(3))))
    }

    @Test
    fun `Given the finger back on the start row, When moved, Then only the start plan keeps the start value`() {
        val selection = Selection()
        var select = selection.move(selection.start("p3"), endKey = "p6")!!
        select = selection.move(select, endKey = "p3")!!

        assertThat(selection.ids, equalTo(setOf(id(3))))
    }

    @Test
    fun `Given plans selected before a selecting drag, When the range leaves them, Then they stay selected`() {
        val selection = Selection(setOf(id(4)))
        var select = selection.move(selection.start("p2"), endKey = "p5")!!
        assertThat(selection.ids, equalTo(setOf(id(2), id(3), id(4), id(5))))

        select = selection.move(select, endKey = "p2")!!
        assertThat(selection.ids, equalTo(setOf(id(2), id(4))))
    }

    @Test
    fun `Given a deselecting drag, When the range shrinks, Then plans that left get their selection back`() {
        val selection = Selection(setOf(id(2), id(3), id(4), id(6)))
        var select = selection.move(selection.start("p2"), endKey = "p5")!!
        assertThat(selection.ids, equalTo(setOf(id(6))))

        select = selection.move(select, endKey = "p3")!!
        assertThat(selection.ids, equalTo(setOf(id(4), id(6))))
    }

    @Test
    fun `Given a drag that started below a header, When the finger moves over the header, Then the header is skipped`() {
        val selection = Selection()
        val select = selection.move(selection.start("p2"), endKey = "h")!!

        assertThat(selection.ids, equalTo(setOf(id(1), id(2))))
        assertThat(select.endKey, equalTo("h"))
    }

    @Test
    fun `Given no row under the finger, When moved, Then the last end row stays`() {
        val selection = Selection()
        var select = selection.move(selection.start("p2"), endKey = "p4")!!
        select = selection.move(select, endKey = null)!!

        assertThat(select.endKey, equalTo("p4"))
        assertThat(selection.ids, equalTo(setOf(id(2), id(3), id(4))))
    }

    @Test
    fun `Given a range, When a sync changed plans inside it, Then the next update puts the whole range back`() {
        val selection = Selection()
        val select = selection.move(selection.start("p2"), endKey = "p4")!!
        // A sync that was pending before the drag applies and drops the selection.
        selection.ids.clear()

        selection.move(select, endKey = "p4")
        assertThat(selection.ids, equalTo(setOf(id(2), id(3), id(4))))
    }

    @Test
    fun `Given a plan that left the range, When a sync changed it, Then it is not touched again`() {
        val selection = Selection()
        var select = selection.move(selection.start("p2"), endKey = "p4")!!
        select = selection.move(select, endKey = "p3")!!
        selection.ids += id(4)

        selection.move(select, endKey = "p3")
        assertThat(selection.ids, equalTo(setOf(id(2), id(3), id(4))))
    }

    @Test
    fun `Given a plan that left and was synced, When it enters again and leaves, Then it gets the synced value back`() {
        val selection = Selection()
        var select = selection.move(selection.start("p2"), endKey = "p4")!!
        select = selection.move(select, endKey = "p3")!!
        selection.ids += id(4)
        select = selection.move(select, endKey = "p4")!!
        assertThat(selection.ids, equalTo(setOf(id(2), id(3), id(4))))

        selection.move(select, endKey = "p3")
        assertThat(selection.ids, equalTo(setOf(id(2), id(3), id(4))))
    }

    @Test
    fun `Given a new list in another order, When moved, Then the range follows the new order`() {
        val selection = Selection()
        val select = selection.move(selection.start("p2"), endKey = "p4")!!
        val reordered = ScheduleListDragSelectRows(
            keys = listOf("p1", "p2", "p5", "p4", "p3", "p6"),
            ids = listOf(id(1), id(2), id(5), id(4), id(3), id(6)),
        )

        selection.move(select, endKey = "p4", rows = reordered)
        assertThat(selection.ids, equalTo(setOf(id(2), id(4), id(5))))
    }

    @Test
    fun `Given the end row removed from the list, When moved, Then the applied range stays`() {
        val selection = Selection()
        val select = selection.move(selection.start("p2"), endKey = "p4")!!
        val without4 = ScheduleListDragSelectRows(
            keys = listOf("h", "p1", "p2", "p3", "p5", "p6"),
            ids = listOf(null, id(1), id(2), id(3), id(5), id(6)),
        )

        val step = select.moveTo(endKey = null, rows = without4, isSelected = selection::isSelected)
        assertThat(step.select!!.endKey, equalTo("p4"))
        assertThat(step.select!!.recorded.keys, equalTo(setOf(id(2), id(3))))
        assertThat(step.selection, equalTo(mapOf(id(2) to true, id(3) to true)))
    }

    @Test
    fun `Given a plan of the range deleted from the list, When moved, Then it is dropped and never written back`() {
        val selection = Selection(setOf(id(3)))
        val select = selection.move(selection.start("p2"), endKey = "p4")!!
        val without3 = ScheduleListDragSelectRows(
            keys = listOf("h", "p1", "p2", "p4", "p5", "p6"),
            ids = listOf(null, id(1), id(2), id(4), id(5), id(6)),
        )

        var step = select.moveTo(endKey = "p2", rows = without3, isSelected = selection::isSelected)
        assertThat(step.selection, equalTo(mapOf(id(2) to true, id(4) to false)))
        assertThat(step.select!!.range, equalTo(setOf(id(2))))

        step = select.moveTo(endKey = "p9", rows = without3, isSelected = selection::isSelected)
        assertThat(step.selection, equalTo(mapOf(id(2) to true, id(4) to true)))
        assertThat(step.select!!.range, equalTo(setOf(id(2), id(4))))
    }

    @Test
    fun `Given the start row removed from the list, When moved, Then drag-to-select ends and nothing changes`() {
        val selection = Selection()
        val select = selection.move(selection.start("p2"), endKey = "p4")!!
        val without2 = ScheduleListDragSelectRows(
            keys = listOf("h", "p1", "p3", "p4"),
            ids = listOf(null, id(1), id(3), id(4)),
        )

        val step = select.moveTo(endKey = "p4", rows = without2, isSelected = selection::isSelected)
        assertThat(step.select, nullValue())
        assertThat(step.selection, equalTo(emptyMap()))
    }

    @Test
    fun `Given rows, When looked up, Then keys map to their index and plans to a set`() {
        assertThat(rows.indexOfKey, equalTo(rows.keys.withIndex().associate { it.value to it.index }))
        assertThat(rows.shownIds, equalTo(setOf(id(1), id(2), id(3), id(4), id(5), id(6))))
    }

    @Test
    fun `Given list heights, When the hotspot is read, Then it is a quarter of the height but at least the minimum`() {
        assertThat(scheduleListDragSelectHotspot(listHeight = 2000, minHeight = 300f), equalTo(500))
        assertThat(scheduleListDragSelectHotspot(listHeight = 1000, minHeight = 300f), equalTo(300))
        assertThat(scheduleListDragSelectHotspot(listHeight = 1001, minHeight = 250f), equalTo(250))
        assertThat(scheduleListDragSelectHotspot(listHeight = 1002, minHeight = 0f), equalTo(250))
    }

    private fun velocity(y: Float, listHeight: Int = 2000, hotspot: Int = 500): Int =
        scheduleListDragSelectScrollVelocity(y = y, listHeight = listHeight, hotspot = hotspot)

    @Test
    fun `Given the finger in the top hotspot, When velocity read, Then it scrolls up by half the depth into it`() {
        assertThat(velocity(y = 0f), equalTo(-250))
        assertThat(velocity(y = 100f), equalTo(-200))
        // (500 - 100.6).toInt() = 399, / 2 = 199.
        assertThat(velocity(y = 100.6f), equalTo(-199))
        assertThat(velocity(y = 499f), equalTo(0))
        assertThat(velocity(y = 500f), equalTo(0))
    }

    @Test
    fun `Given the finger in the bottom hotspot, When velocity read, Then it scrolls down by half the depth into it`() {
        assertThat(velocity(y = 1500f), equalTo(0))
        assertThat(velocity(y = 1501f), equalTo(0))
        assertThat(velocity(y = 1600f), equalTo(50))
        assertThat(velocity(y = 1600.9f), equalTo(50))
        assertThat(velocity(y = 2000f), equalTo(250))
    }

    @Test
    fun `Given the finger between the hotspots or outside the list, When velocity read, Then it does not scroll`() {
        assertThat(velocity(y = 1000f), equalTo(0))
        assertThat(velocity(y = -1f), equalTo(0))
        assertThat(velocity(y = 2001f), equalTo(0))
    }

    @Test
    fun `Given hotspots that overlap on a short list, When velocity read, Then the top one wins`() {
        // Bands [0, 300] and [100, 400].
        assertThat(velocity(y = 200f, listHeight = 400, hotspot = 300), equalTo(-50))
        assertThat(velocity(y = 350f, listHeight = 400, hotspot = 300), equalTo(125))
    }

    @Test
    fun `Given a velocity per 15 ms, When a frame lasted some time, Then the distance is scaled to the frame`() {
        assertEquals(100f, scheduleListDragSelectScrollDistance(velocity = 100, frameMillis = 15f), 0.001f)
        assertEquals(-50f, scheduleListDragSelectScrollDistance(velocity = -100, frameMillis = 7.5f), 0.001f)
        assertEquals(0f, scheduleListDragSelectScrollDistance(velocity = 0, frameMillis = 16f), 0.001f)
    }

    @Test
    fun `Given a long frame, When the distance is read, Then it counts for at most three 60 Hz frames`() {
        assertEquals(
            30f * (1000f / 60f * 3) / 15f,
            scheduleListDragSelectScrollDistance(velocity = 30, frameMillis = 500f),
            0.001f
        )
    }

    private companion object {
        fun id(raw: Long) = ScheduleId(rawId = raw)
    }
}
