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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

/**
 * @author Thalys
 */
class ScheduleListScrollbarTest {
    @Test
    fun `Given no items, When thumb computed, Then there is no thumb`() {
        assertThat(thumb(items = emptyList(), totalItemCount = 0), equalTo(null))
    }

    @Test
    fun `Given content fits the space, When thumb computed, Then there is no thumb`() {
        val items = rows(firstIndex = 0, count = 5, size = 100)

        assertThat(thumb(items = items, totalItemCount = 5), equalTo(null))
    }

    @Test
    fun `Given list at the top, When thumb computed, Then thumb starts at 0 with extent over range of the track`() {
        // 10 rows of 100 px laid out from 0, 100 rows in total: extent 1000, range 10000, offset 0.
        val items = rows(firstIndex = 0, count = 10, size = 100)

        assertThat(thumb(items = items, totalItemCount = 100), equalTo(ScrollbarThumb(offset = 0, length = 100)))
    }

    @Test
    fun `Given list scrolled, When thumb computed, Then thumb offset follows the average row size`() {
        // First visible row 45 scrolled by 50 px: offset = 45 * 100 + 50 = 4550, range - extent = 9000.
        val items = rows(firstIndex = 45, count = 11, size = 100, firstOffset = -50)

        assertThat(thumb(items = items, totalItemCount = 100), equalTo(ScrollbarThumb(offset = 455, length = 100)))
    }

    @Test
    fun `Given list at the end, When thumb computed, Then thumb ends at the end of the track`() {
        val items = rows(firstIndex = 90, count = 10, size = 100)

        assertThat(thumb(items = items, totalItemCount = 100), equalTo(ScrollbarThumb(offset = 900, length = 100)))
    }

    @Test
    fun `Given a very long list, When thumb computed, Then thumb is at least twice the thickness`() {
        val items = rows(firstIndex = 0, count = 10, size = 100)

        assertThat(
            thumb(items = items, totalItemCount = 100_000, thickness = 10),
            equalTo(ScrollbarThumb(offset = 0, length = 20))
        )
    }

    @Test
    fun `Given rows behind the bottom padding, When thumb computed, Then they do not count and the track ends at the padding`() {
        // contentEnd 1000 (list 1200 high, 200 px bottom padding). Rows 10 and 11 start at 1000 and 1100.
        val items = rows(firstIndex = 0, count = 12, size = 100)

        assertThat(
            thumb(items = items, totalItemCount = 100, contentEnd = 1000),
            equalTo(ScrollbarThumb(offset = 0, length = 100))
        )
    }

    @Test
    fun `Given a row above the top, When thumb computed, Then it does not count`() {
        val items = listOf(ScrollbarItem(index = 4, offset = -100, size = 100)) +
            rows(firstIndex = 5, count = 10, size = 100)

        assertThat(thumb(items = items, totalItemCount = 100), equalTo(ScrollbarThumb(offset = 50, length = 100)))
    }

    @Test
    fun `Given rows of different sizes, When thumb computed, Then range uses the average size`() {
        // Laid out area 0..1000 over 5 rows: average 200, range 200 * 20 = 4000, extent 1000.
        val items = listOf(
            ScrollbarItem(index = 0, offset = 0, size = 100),
            ScrollbarItem(index = 1, offset = 100, size = 300),
            ScrollbarItem(index = 2, offset = 400, size = 200),
            ScrollbarItem(index = 3, offset = 600, size = 200),
            ScrollbarItem(index = 4, offset = 800, size = 200),
        )

        assertThat(thumb(items = items, totalItemCount = 20), equalTo(ScrollbarThumb(offset = 0, length = 250)))
    }

    @Test
    fun `Given no scroll, When visibility collected, Then scrollbar never shows`() = runTest {
        val positions = MutableStateFlow(SCROLLBAR_NOT_SCROLLING)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { positions.toScrollbarVisibility(hideDelay = HIDE_DELAY).collect(visibilities::add) }

        advanceTimeBy(HIDE_DELAY * 2)
        runCurrent()

        assertThat(visibilities, equalTo(emptyList()))
    }

    @Test
    fun `Given a scroll moves the list, When visibility collected, Then scrollbar shows and hides after the delay`() = runTest {
        val positions = MutableStateFlow(SCROLLBAR_NOT_SCROLLING)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { positions.toScrollbarVisibility(hideDelay = HIDE_DELAY).collect(visibilities::add) }
        runCurrent()

        positions.value = scrollbarScrollPosition(index = 0, offset = 10)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true)))

        positions.value = SCROLLBAR_NOT_SCROLLING
        advanceTimeBy(HIDE_DELAY - 1.milliseconds)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true)))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true, false)))
    }

    @Test
    fun `Given a finger held still during a drag, When visibility collected, Then scrollbar hides after the delay`() = runTest {
        val positions = MutableStateFlow(SCROLLBAR_NOT_SCROLLING)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { positions.toScrollbarVisibility(hideDelay = HIDE_DELAY).collect(visibilities::add) }
        runCurrent()

        positions.value = scrollbarScrollPosition(index = 2, offset = 0)
        advanceTimeBy(HIDE_DELAY)
        runCurrent()

        assertThat(visibilities, equalTo(listOf(true, false)))
    }

    @Test
    fun `Given the list keeps moving, When visibility collected, Then scrollbar stays shown`() = runTest {
        val positions = MutableStateFlow(SCROLLBAR_NOT_SCROLLING)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { positions.toScrollbarVisibility(hideDelay = HIDE_DELAY).collect(visibilities::add) }
        runCurrent()

        repeat(5) { step ->
            positions.value = scrollbarScrollPosition(index = 0, offset = step * 10)
            advanceTimeBy(HIDE_DELAY / 2)
            runCurrent()
        }

        assertThat(visibilities, equalTo(listOf(true)))
    }

    @Test
    fun `Given a scroll starts where the last one ended, When visibility collected, Then scrollbar waits for a move`() = runTest {
        val position = scrollbarScrollPosition(index = 3, offset = 5)
        val positions = MutableStateFlow(position)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { positions.toScrollbarVisibility(hideDelay = HIDE_DELAY).collect(visibilities::add) }
        advanceTimeBy(HIDE_DELAY)
        runCurrent()

        positions.value = SCROLLBAR_NOT_SCROLLING
        runCurrent()
        positions.value = position
        advanceTimeBy(HIDE_DELAY)
        runCurrent()

        assertThat(visibilities, equalTo(listOf(true, false)))
    }

    @Test
    fun `Given index and offset, When packed, Then each pair gets its own value`() {
        val indexOne = scrollbarScrollPosition(index = 1, offset = 0)
        val offsetOne = scrollbarScrollPosition(index = 0, offset = 1)

        assertThat(indexOne == offsetOne, equalTo(false))
        assertThat(scrollbarScrollPosition(index = 0, offset = -1) == SCROLLBAR_NOT_SCROLLING, equalTo(false))
    }

    @Test
    fun `Given no content space, When thumb computed, Then there is no thumb`() {
        val items = rows(firstIndex = 0, count = 10, size = 100)

        assertThat(thumb(items = items, totalItemCount = 100, contentEnd = 0), equalTo(null))
    }

    @Test
    fun `Given only rows outside the content space, When thumb computed, Then there is no thumb`() {
        val items = listOf(
            ScrollbarItem(index = 0, offset = -100, size = 100),
            ScrollbarItem(index = 11, offset = 1000, size = 100),
        )

        assertThat(thumb(items = items, totalItemCount = 100), equalTo(null))
    }

    @Test
    fun `Given default hide delay, When the list stops moving, Then scrollbar hides after 300 ms`() = runTest {
        val positions = MutableStateFlow(SCROLLBAR_NOT_SCROLLING)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { positions.toScrollbarVisibility().collect(visibilities::add) }
        runCurrent()

        positions.value = scrollbarScrollPosition(index = 0, offset = 1)
        advanceTimeBy(299.milliseconds)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true)))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true, false)))
    }

    @Test
    fun `Given an initial delay, When visibility collected, Then scrollbar shows at once and hides after that delay`() = runTest {
        val positions = MutableStateFlow(SCROLLBAR_NOT_SCROLLING)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch {
            positions.toScrollbarVisibility(hideDelay = HIDE_DELAY, initialHideDelay = INITIAL_HIDE_DELAY)
                .collect(visibilities::add)
        }
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true)))

        advanceTimeBy(INITIAL_HIDE_DELAY - 1.milliseconds)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true)))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true, false)))
    }

    @Test
    fun `Given an initial delay and a scroll in that time, When visibility collected, Then scrollbar hides after the usual delay`() = runTest {
        val positions = MutableStateFlow(SCROLLBAR_NOT_SCROLLING)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch {
            positions.toScrollbarVisibility(hideDelay = HIDE_DELAY, initialHideDelay = INITIAL_HIDE_DELAY)
                .collect(visibilities::add)
        }
        runCurrent()

        positions.value = scrollbarScrollPosition(index = 0, offset = 10)
        runCurrent()
        positions.value = SCROLLBAR_NOT_SCROLLING
        advanceTimeBy(HIDE_DELAY)
        runCurrent()

        assertThat(visibilities, equalTo(listOf(true, false)))
    }

    private fun rows(firstIndex: Int, count: Int, size: Int, firstOffset: Int = 0): List<ScrollbarItem> =
        List(count) { i -> ScrollbarItem(index = firstIndex + i, offset = firstOffset + i * size, size = size) }

    private fun thumb(
        items: List<ScrollbarItem>,
        totalItemCount: Int,
        contentEnd: Int = 1000,
        thickness: Int = 4,
    ): ScrollbarThumb? {
        val thumb = computeScrollbarThumb(
            items = ListScrollbarItems(items),
            totalItemCount = totalItemCount,
            contentEnd = contentEnd,
            thickness = thickness
        )
        return if (thumb == NO_SCROLLBAR_THUMB) null
        else ScrollbarThumb(offset = scrollbarThumbOffset(thumb), length = scrollbarThumbLength(thumb))
    }

    companion object {
        private val HIDE_DELAY = 300.milliseconds
        private val INITIAL_HIDE_DELAY = 1200.milliseconds
    }
}

private data class ScrollbarItem(val index: Int, val offset: Int, val size: Int)

private data class ScrollbarThumb(val offset: Int, val length: Int)

private class ListScrollbarItems(private val items: List<ScrollbarItem>) : ScrollbarItems {
    override val count: Int get() = items.size
    override fun index(position: Int): Int = items[position].index
    override fun offset(position: Int): Int = items[position].offset
    override fun size(position: Int): Int = items[position].size
}
