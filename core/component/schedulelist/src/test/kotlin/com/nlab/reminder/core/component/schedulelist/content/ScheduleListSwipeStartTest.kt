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
 * When a swipe may start (#960): the #932 contract and the View's `getSwipeDirs` / `checkSelectForSwipe`.
 *
 * @author Thalys
 */
class ScheduleListSwipeStartTest {
    private fun canStart(
        item: ScheduleListItem? = genContentItem(),
        reorderIdle: Boolean = true,
        dragSelectOwnsGesture: Boolean = false,
        scrollingAtDown: Boolean = false,
        conditions: ScheduleListContentConditions = ScheduleListContentConditions(),
    ): Boolean = scheduleListCanStartSwipe(
        item = item,
        reorderIdle = reorderIdle,
        dragSelectOwnsGesture = dragSelectOwnsGesture,
        scrollingAtDown = scrollingAtDown,
        conditions = conditions
    )

    @Test
    fun `Given an idle schedule row, When swiped, Then the swipe starts`() {
        assertThat(canStart(), equalTo(true))
    }

    @Test
    fun `Given a row that is not a schedule, When swiped, Then nothing starts`() {
        assertThat(canStart(item = ScheduleListItem.HeadlinePadding), equalTo(false))
        assertThat(canStart(item = null), equalTo(false))
    }

    @Test
    fun `Given a drag that runs or settles, When swiped, Then nothing starts`() {
        assertThat(canStart(reorderIdle = false), equalTo(false))
    }

    @Test
    fun `Given drag-to-select owning the gesture, When swiped, Then nothing starts`() {
        assertThat(canStart(dragSelectOwnsGesture = true), equalTo(false))
    }

    @Test
    fun `Given a DOWN that stopped a scroll, When swiped, Then nothing starts`() {
        assertThat(canStart(scrollingAtDown = true), equalTo(false))
    }

    @Test
    fun `Given selection mode, When swiped, Then nothing starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(selectionMode = true)), equalTo(false))
    }

    @Test
    fun `Given a completion waiting to apply or a delete running, When swiped, Then nothing starts (822)`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(completionPending = true)), equalTo(false))
        assertThat(canStart(conditions = ScheduleListContentConditions(deleteAnimating = true)), equalTo(false))
    }

    @Test
    fun `Given a range selection or a focused detail, When swiped, Then nothing starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(titleHasRangeSelection = true)), equalTo(false))
        assertThat(canStart(conditions = ScheduleListContentConditions(noteHasRangeSelection = true)), equalTo(false))
        assertThat(canStart(conditions = ScheduleListContentConditions(detailFocused = true)), equalTo(false))
    }

    @Test
    fun `Given a list drag in the conditions, When swiped, Then the reorder state decides instead`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(listDragging = true)), equalTo(true))
    }
}
