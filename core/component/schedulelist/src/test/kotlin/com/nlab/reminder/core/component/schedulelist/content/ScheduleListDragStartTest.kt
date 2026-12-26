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
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * The contract rows of #932 that decide whether a long press starts a drag.
 *
 * @author Thalys
 */
class ScheduleListDragStartTest {
    private fun canStart(
        item: ScheduleListItem? = genContentItem(),
        reorderIdle: Boolean = true,
        conditions: ScheduleListContentConditions = ScheduleListContentConditions(),
    ): Boolean = scheduleListCanStartLongPressDrag(item = item, reorderIdle = reorderIdle, conditions = conditions)

    @Test
    fun `Given an idle list and a schedule row, When long pressed, Then a drag starts`() {
        assertThat(canStart(), equalTo(true))
    }

    @Test
    fun `Given selection mode, When long pressed, Then no drag starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(selectionMode = true)), equalTo(false))
    }

    @Test
    fun `Given a drag running or settling, When long pressed, Then no drag starts`() {
        assertThat(canStart(reorderIdle = false), equalTo(false))
    }

    @Test
    fun `Given a swipe in the list, When long pressed, Then no drag starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(listSwiping = true)), equalTo(false))
    }

    @Test
    fun `Given a range selection or the detail focused, When long pressed, Then no drag starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(titleHasRangeSelection = true)), equalTo(false))
        assertThat(canStart(conditions = ScheduleListContentConditions(noteHasRangeSelection = true)), equalTo(false))
        assertThat(canStart(conditions = ScheduleListContentConditions(detailFocused = true)), equalTo(false))
    }

    @Test
    fun `Given a completion waiting to apply, When long pressed, Then a drag still starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(completionPending = true)), equalTo(true))
    }

    @Test
    fun `Given a row that is not a schedule or no row, When long pressed, Then no drag starts`() {
        assertThat(canStart(item = ScheduleListItem.SubGroupHeader(title = "S")), equalTo(false))
        assertThat(canStart(item = null), equalTo(false))
    }
}
