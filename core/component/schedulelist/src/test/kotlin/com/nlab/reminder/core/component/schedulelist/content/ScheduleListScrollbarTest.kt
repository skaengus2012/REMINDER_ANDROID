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
    fun `Given not scrolling, When visibility collected, Then scrollbar is hidden after the hide delay`() = runTest {
        val scrolling = MutableStateFlow(false)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { scrolling.toScrollbarVisibility(hideDelay = HIDE_DELAY).collect(visibilities::add) }

        advanceTimeBy(HIDE_DELAY)
        runCurrent()

        assertThat(visibilities, equalTo(listOf(false)))
    }

    @Test
    fun `Given scrolling starts, When visibility collected, Then scrollbar shows at once and hides after the delay`() = runTest {
        val scrolling = MutableStateFlow(false)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { scrolling.toScrollbarVisibility(hideDelay = HIDE_DELAY).collect(visibilities::add) }
        runCurrent()

        scrolling.value = true
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true)))

        scrolling.value = false
        advanceTimeBy(HIDE_DELAY - 1.milliseconds)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true)))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true, false)))
    }

    @Test
    fun `Given scrolling stopped, When scrolling starts again within the delay, Then scrollbar stays shown`() = runTest {
        val scrolling = MutableStateFlow(true)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { scrolling.toScrollbarVisibility(hideDelay = HIDE_DELAY).collect(visibilities::add) }
        runCurrent()

        scrolling.value = false
        advanceTimeBy(HIDE_DELAY / 2)
        runCurrent()
        scrolling.value = true
        advanceTimeBy(HIDE_DELAY * 2)
        runCurrent()

        assertThat(visibilities, equalTo(listOf(true)))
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
    fun `Given default hide delay, When scrolling stops, Then scrollbar hides after 300 ms`() = runTest {
        val scrolling = MutableStateFlow(true)
        val visibilities = mutableListOf<Boolean>()
        backgroundScope.launch { scrolling.toScrollbarVisibility().collect(visibilities::add) }
        runCurrent()

        scrolling.value = false
        advanceTimeBy(299.milliseconds)
        runCurrent()
        assertThat(visibilities, equalTo(listOf(true)))

        advanceTimeBy(1.milliseconds)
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
    ): ScrollbarThumb? = computeScrollbarThumb(
        visibleItems = items,
        totalItemCount = totalItemCount,
        contentEnd = contentEnd,
        thickness = thickness
    )

    companion object {
        private val HIDE_DELAY = 300.milliseconds
    }
}
