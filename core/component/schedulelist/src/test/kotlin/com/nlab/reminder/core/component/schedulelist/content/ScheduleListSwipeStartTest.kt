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
import com.nlab.reminder.core.kotlin.toNonBlankString
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * When a swipe may start (#960), from the #932 contract and the View's `getSwipeDirs` / `checkSelectForSwipe`, and
 * which clamps drop when a new list arrives.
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

    @Test
    fun `Given a clamped row whose schedule changed, When a new list arrives, Then its clamp drops`() {
        val item = genContentItem()
        val changed = item.copy(
            resource = item.resource.copy(schedule = item.resource.schedule.copy(title = "changed".toNonBlankString()))
        )
        val key = scheduleListItemKeys(listOf(item)).single()

        val keys = scheduleListSwipeKeysToReset(
            candidates = setOf(key),
            swipingKey = null,
            previousItems = listOf(item),
            previousKeys = scheduleListItemKeys(listOf(item)),
            newItems = listOf(changed),
            newKeys = scheduleListItemKeys(listOf(changed))
        )

        assertThat(keys, equalTo(setOf(key)))
    }

    @Test
    fun `Given a clamped row whose schedule is equal, When a new list arrives, Then its clamp stays`() {
        val item = genContentItem()
        // A new selection or line visibility is not a schedule change, as the View's areContentsTheSame.
        val same = item.copy(isLineVisible = item.isLineVisible.not())
        val key = scheduleListItemKeys(listOf(item)).single()

        val keys = scheduleListSwipeKeysToReset(
            candidates = setOf(key),
            swipingKey = null,
            previousItems = listOf(item),
            previousKeys = scheduleListItemKeys(listOf(item)),
            newItems = listOf(same),
            newKeys = scheduleListItemKeys(listOf(same))
        )

        assertThat(keys, equalTo(emptySet()))
    }

    @Test
    fun `Given a clamped row that left the list, When a new list arrives, Then its clamp stays while it fades out`() {
        val item = genContentItem()
        val other = genContentItem()
        val key = scheduleListItemKeys(listOf(item)).single()

        val keys = scheduleListSwipeKeysToReset(
            candidates = setOf(key),
            swipingKey = null,
            previousItems = listOf(item),
            previousKeys = scheduleListItemKeys(listOf(item)),
            newItems = listOf(other),
            newKeys = scheduleListItemKeys(listOf(other))
        )

        assertThat(keys, equalTo(emptySet()))
    }

    @Test
    fun `Given a swiped row that left the list, When a new list arrives, Then its swipe ends`() {
        val item = genContentItem()
        val key = scheduleListItemKeys(listOf(item)).single()

        val keys = scheduleListSwipeKeysToReset(
            candidates = setOf(key),
            swipingKey = key,
            previousItems = listOf(item),
            previousKeys = scheduleListItemKeys(listOf(item)),
            newItems = emptyList(),
            newKeys = scheduleListItemKeys(emptyList())
        )

        assertThat(keys, equalTo(setOf(key)))
    }

    @Test
    fun `Given no clamp and no swipe, When a new list arrives, Then nothing drops`() {
        assertThat(
            scheduleListSwipeKeysToReset(
                candidates = emptySet(),
                swipingKey = null,
                previousItems = listOf(genContentItem()),
                previousKeys = listOf(0L),
                newItems = emptyList(),
                newKeys = emptyList()
            ),
            equalTo(emptySet())
        )
    }
}
