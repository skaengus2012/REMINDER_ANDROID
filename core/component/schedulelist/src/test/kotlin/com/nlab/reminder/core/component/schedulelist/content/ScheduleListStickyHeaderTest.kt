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

import com.nlab.reminder.core.component.schedulelist.ui.content.FormBottomLine
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class ScheduleListStickyHeaderTest {
    @Test
    fun `Given rows of every kind, When header indices found, Then only group and sub group headers are listed`() {
        val items = listOf(
            ScheduleListItem.Headline(text = "Today"),
            ScheduleListItem.HeadlinePadding,
            ScheduleListItem.GroupHeader(title = "Mon", subTitle = "1"),
            genContentItem(),
            ScheduleListItem.SubGroupHeader(title = "Morning"),
            genContentItem(),
            ScheduleListItem.FooterForm(formBottomLine = FormBottomLine.Type1),
            ScheduleListItem.BottomAppbarPadding,
        )

        assertThat(scheduleListStickyHeaderIndices(items), equalTo(listOf(2, 4)))
    }

    @Test
    fun `Given no header at or before the first visible row, When sticky header found, Then there is none`() {
        assertThat(scheduleListStickyHeaderIndex(headerIndices = listOf(3, 8), firstVisibleIndex = 2), nullValue())
        assertThat(scheduleListStickyHeaderIndex(headerIndices = emptyList(), firstVisibleIndex = 5), nullValue())
    }

    @Test
    fun `Given a negative first visible index, When sticky header found, Then there is none`() {
        assertThat(scheduleListStickyHeaderIndex(headerIndices = listOf(0, 4), firstVisibleIndex = -1), nullValue())
    }

    @Test
    fun `Given the first visible row is a header, When sticky header found, Then it is that header`() {
        assertThat(scheduleListStickyHeaderIndex(headerIndices = listOf(3, 8), firstVisibleIndex = 3), equalTo(3))
        assertThat(scheduleListStickyHeaderIndex(headerIndices = listOf(3, 8), firstVisibleIndex = 8), equalTo(8))
    }

    @Test
    fun `Given the first visible row is under a header, When sticky header found, Then it is the last header above it`() {
        assertThat(scheduleListStickyHeaderIndex(headerIndices = listOf(3, 8, 12), firstVisibleIndex = 7), equalTo(3))
        assertThat(scheduleListStickyHeaderIndex(headerIndices = listOf(3, 8, 12), firstVisibleIndex = 40), equalTo(12))
    }

    @Test
    fun `Given the next header is not visible, When offset computed, Then the sticky header stays at the top`() {
        val offset = scheduleListStickyHeaderOffset(
            stickyIndex = 3,
            headerIndices = listOf(3, 20),
            visibleRows = rows(4 to -10, 5 to 40, 6 to 90),
            stickyHeight = 60
        )

        assertThat(offset, equalTo(0))
    }

    @Test
    fun `Given the sticky header is the last header, When offset computed, Then it stays at the top`() {
        val offset = scheduleListStickyHeaderOffset(
            stickyIndex = 20,
            headerIndices = listOf(3, 20),
            visibleRows = rows(21 to -5, 22 to 30),
            stickyHeight = 60
        )

        assertThat(offset, equalTo(0))
    }

    @Test
    fun `Given the next header is below the sticky header, When offset computed, Then it stays at the top`() {
        val offset = scheduleListStickyHeaderOffset(
            stickyIndex = 3,
            headerIndices = listOf(3, 6),
            visibleRows = rows(4 to -10, 5 to 40, 6 to 90),
            stickyHeight = 60
        )

        assertThat(offset, equalTo(0))
    }

    @Test
    fun `Given the next header top equals the sticky height, When offset computed, Then it stays at the top`() {
        val offset = scheduleListStickyHeaderOffset(
            stickyIndex = 3,
            headerIndices = listOf(3, 5),
            visibleRows = rows(4 to 0, 5 to 60),
            stickyHeight = 60
        )

        assertThat(offset, equalTo(0))
    }

    @Test
    fun `Given the next header overlaps the sticky header, When offset computed, Then the next header pushes it up`() {
        val offset = scheduleListStickyHeaderOffset(
            stickyIndex = 3,
            headerIndices = listOf(3, 5, 9),
            visibleRows = rows(4 to -30, 5 to 25, 6 to 85),
            stickyHeight = 60
        )

        assertThat(offset, equalTo(-35))
    }

    @Test
    fun `Given the next header is at the very top, When offset computed, Then the sticky header is pushed out by its height`() {
        val offset = scheduleListStickyHeaderOffset(
            stickyIndex = 3,
            headerIndices = listOf(3, 4),
            visibleRows = rows(4 to 0, 5 to 60),
            stickyHeight = 60
        )

        assertThat(offset, equalTo(-60))
    }

    @Test
    fun `Given no visible rows, When offset computed, Then the sticky header stays at the top`() {
        val offset = scheduleListStickyHeaderOffset(
            stickyIndex = 3,
            headerIndices = listOf(3, 4),
            visibleRows = emptyList(),
            stickyHeight = 60
        )

        assertThat(offset, equalTo(0))
    }

    private fun rows(vararg indexAndOffset: Pair<Int, Int>): List<ScheduleListVisibleRow> =
        indexAndOffset.map { (index, offset) -> ScheduleListVisibleRow(index = index, offset = offset) }
}
