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

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * The swap rule of `ItemTouchHelper` (`moveIfNecessary`, `findSwapTargets`, `chooseDropTarget`) for a vertical list.
 *
 * Rows are 100 px high and laid out from 0: row `i` spans `[i * 100, i * 100 + 100)`.
 *
 * @author Thalys
 */
class ScheduleListDragTargetTest {
    private val rows = List(6) { index -> ScheduleListDragRowBounds(key = "k$index", top = index * 100, size = 100) }

    // The dragged row d over three rows; s1 and s2 are short.
    private val smallRows = listOf(
        ScheduleListDragRowBounds(key = "d", top = 0, size = 100),
        ScheduleListDragRowBounds(key = "s1", top = 100, size = 20),
        ScheduleListDragRowBounds(key = "s2", top = 120, size = 20),
        ScheduleListDragRowBounds(key = "s3", top = 140, size = 260),
    )

    private fun target(
        draggedKey: String = "k2",
        drawnTop: Float,
        rows: List<ScheduleListDragRowBounds> = this.rows,
        fullyVisibleStart: Int = 0,
        fullyVisibleEnd: Int = 600,
        isMovable: (Any) -> Boolean = { true },
    ): Any? = scheduleListDragTargetKey(
        draggedKey = draggedKey,
        drawnTop = drawnTop,
        rows = rows,
        fullyVisibleStart = fullyVisibleStart,
        fullyVisibleEnd = fullyVisibleEnd,
        isMovable = isMovable
    )

    @Test
    fun `Given less than half of its height moved, When target read, Then nothing`() {
        assertThat(target(drawnTop = 249f), nullValue())
        assertThat(target(drawnTop = 151f), nullValue())
    }

    @Test
    fun `Given half of its height moved down, When target read, Then the next row only once the drawn bottom passes its bottom`() {
        assertThat(target(drawnTop = 250f), nullValue())
        assertThat(target(drawnTop = 301f), equalTo("k3"))
    }

    @Test
    fun `Given half of its height moved up, When target read, Then the previous row only once the drawn top passes its top`() {
        assertThat(target(drawnTop = 150f), nullValue())
        assertThat(target(drawnTop = 99f), equalTo("k1"))
    }

    @Test
    fun `Given the drawn row far below, When target read, Then the passed row it still overlaps`() {
        assertThat(target(drawnTop = 401f), equalTo("k4"))
    }

    @Test
    fun `Given the drawn row far above, When target read, Then the passed row it still overlaps`() {
        assertThat(target(drawnTop = -1f), equalTo("k0"))
    }

    @Test
    fun `Given two passed rows that overlap the drawn row, When target read, Then the one whose edge is furthest from the drawn edge`() {
        assertThat(target(draggedKey = "d", drawnTop = 50f, rows = smallRows), equalTo("s1"))
    }

    @Test
    fun `Given two passed rows moving up, When target read, Then the one whose edge is furthest from the drawn edge`() {
        val rowsUp = listOf(
            ScheduleListDragRowBounds(key = "s3", top = 0, size = 260),
            ScheduleListDragRowBounds(key = "s2", top = 260, size = 20),
            ScheduleListDragRowBounds(key = "s1", top = 280, size = 20),
            ScheduleListDragRowBounds(key = "d", top = 300, size = 100),
        )
        // Drawn [250, 350): s1 top 280 and s2 top 260 are below the drawn top; s1 is further from it.
        assertThat(target(draggedKey = "d", drawnTop = 250f, rows = rowsUp), equalTo("s1"))
    }

    @Test
    fun `Given a winner that is not movable, When target read, Then nothing, even with another movable row passed`() {
        assertThat(target(draggedKey = "d", drawnTop = 50f, rows = smallRows, isMovable = { it != "s1" }), nullValue())
    }

    @Test
    fun `Given a winner outside the fully visible range, When target read, Then nothing`() {
        assertThat(target(drawnTop = 401f, fullyVisibleEnd = 450), nullValue())
        assertThat(target(drawnTop = -1f, fullyVisibleStart = 50), nullValue())
    }

    @Test
    fun `Given a winner inside the fully visible range, When target read, Then the winner`() {
        assertThat(target(drawnTop = 301f, fullyVisibleStart = 50, fullyVisibleEnd = 450), equalTo("k3"))
    }

    @Test
    fun `Given no row fully visible, When target read, Then the range is not checked`() {
        val tallRows = listOf(
            ScheduleListDragRowBounds(key = "a", top = -50, size = 400),
            ScheduleListDragRowBounds(key = "b", top = 350, size = 400),
        )
        assertThat(
            target(draggedKey = "a", drawnTop = 400f, rows = tallRows, fullyVisibleStart = 0, fullyVisibleEnd = 600),
            equalTo("b")
        )
    }

    @Test
    fun `Given the dragged row not laid out, When target read, Then nothing`() {
        assertThat(target(draggedKey = "gone", drawnTop = 1000f), nullValue())
    }

    @Test
    fun `Given rows of other heights, When target read, Then the dragged row's own height sets the threshold`() {
        val mixed = listOf(
            ScheduleListDragRowBounds(key = "small", top = 0, size = 40),
            ScheduleListDragRowBounds(key = "tall", top = 40, size = 200),
        )
        assertThat(target(draggedKey = "small", drawnTop = 19f, rows = mixed), nullValue())
        // 20 px is half of the small row, and its drawn bottom (260) passes the tall row's bottom (240).
        assertThat(target(draggedKey = "small", drawnTop = 220f, rows = mixed), equalTo("tall"))
        // Moved enough, but the drawn bottom (100) has not passed the tall row's bottom.
        assertThat(target(draggedKey = "small", drawnTop = 60f, rows = mixed), nullValue())
    }

    @Test
    fun `Given a passed row that the drawn row no longer overlaps, When target read, Then it is no candidate`() {
        val gapRows = listOf(
            ScheduleListDragRowBounds(key = "a", top = 0, size = 100),
            ScheduleListDragRowBounds(key = "b", top = 100, size = 50),
            ScheduleListDragRowBounds(key = "c", top = 400, size = 100),
        )
        // Drawn [300, 400] touches c (touching edges overlap) but does not pass its bottom, and no longer overlaps b.
        assertThat(target(draggedKey = "a", drawnTop = 300f, rows = gapRows), nullValue())
        assertThat(target(draggedKey = "a", drawnTop = 60f, rows = gapRows), equalTo("b"))
    }

    @Test
    fun `Given a row on the far side of the slot that overlaps the drawn row, When target read, Then it is no candidate`() {
        // Rows can overlap while one animates. o ends above the slot's bottom, so moving down does not pass it.
        val downRows = listOf(
            ScheduleListDragRowBounds(key = "o", top = 0, size = 180),
            ScheduleListDragRowBounds(key = "d", top = 100, size = 100),
        )
        assertThat(target(draggedKey = "d", drawnTop = 160f, rows = downRows), nullValue())
        // o starts below the slot's top, so moving up does not pass it.
        val upRows = listOf(
            ScheduleListDragRowBounds(key = "d", top = 100, size = 100),
            ScheduleListDragRowBounds(key = "o", top = 120, size = 180),
        )
        assertThat(target(draggedKey = "d", drawnTop = 40f, rows = upRows), nullValue())
    }
}
