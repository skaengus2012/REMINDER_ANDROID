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
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The swipe clamp rules (#960), as `ScheduleListItemTouchCallback` and `SwipeableViewHolderDelegate` apply them.
 *
 * @author Thalys
 */
class ScheduleListSwipeRulesTest {
    @Test
    fun `Given a closed row, When the finger moves left, Then the offset is half the travel`() {
        assertThat(scheduleListSwipeOffset(pivot = 0f, dragX = -100f, clampWidth = 300f, isRtl = false), equalTo(-50f))
    }

    @Test
    fun `Given an open row, When the finger moves on, Then the offset goes on from the pivot`() {
        assertThat(scheduleListSwipeOffset(pivot = -300f, dragX = -100f, clampWidth = 300f, isRtl = false), equalTo(-350f))
    }

    @Test
    fun `Given a left-to-right row, When pulled far, Then the offset stops at 1_75 times the clamp`() {
        assertThat(scheduleListSwipeOffset(pivot = 0f, dragX = -5000f, clampWidth = 300f, isRtl = false), equalTo(-525f))
    }

    @Test
    fun `Given a left-to-right row, When the finger moves right, Then the offset does not pass closed`() {
        assertThat(scheduleListSwipeOffset(pivot = 0f, dragX = 200f, clampWidth = 300f, isRtl = false), equalTo(0f))
    }

    @Test
    fun `Given an open row, When the finger moves back, Then the offset shrinks (no ratchet, D20)`() {
        assertThat(scheduleListSwipeOffset(pivot = -300f, dragX = 200f, clampWidth = 300f, isRtl = false), equalTo(-200f))
        assertThat(scheduleListSwipeOffset(pivot = -300f, dragX = 800f, clampWidth = 300f, isRtl = false), equalTo(0f))
    }

    @Test
    fun `Given a right-to-left row, When the finger moves right, Then the offset is positive and clamped`() {
        assertThat(scheduleListSwipeOffset(pivot = 0f, dragX = 100f, clampWidth = 300f, isRtl = true), equalTo(50f))
        assertThat(scheduleListSwipeOffset(pivot = 0f, dragX = 5000f, clampWidth = 300f, isRtl = true), equalTo(525f))
        assertThat(scheduleListSwipeOffset(pivot = 0f, dragX = -100f, clampWidth = 300f, isRtl = true), equalTo(0f))
    }

    @Test
    fun `Given half of the clamp or more, When released, Then it opens to the clamp width`() {
        assertThat(scheduleListSwipeSettleTarget(offset = -150f, clampWidth = 300f, isRtl = false), equalTo(-300f))
        assertThat(scheduleListSwipeSettleTarget(offset = -500f, clampWidth = 300f, isRtl = false), equalTo(-300f))
        assertThat(scheduleListSwipeSettleTarget(offset = 150f, clampWidth = 300f, isRtl = true), equalTo(300f))
    }

    @Test
    fun `Given less than half of the clamp, When released, Then it closes`() {
        assertThat(scheduleListSwipeSettleTarget(offset = -149f, clampWidth = 300f, isRtl = false), equalTo(0f))
        assertThat(scheduleListSwipeSettleTarget(offset = 0f, clampWidth = 300f, isRtl = false), equalTo(0f))
    }

    @Test
    fun `Given no clamp width, When released, Then it closes`() {
        assertThat(scheduleListSwipeSettleTarget(offset = -10f, clampWidth = 0f, isRtl = false), equalTo(0f))
    }

    @Test
    fun `Given travel within the slop on both axes, When checked, Then nothing is decided`() {
        assertThat(scheduleListSwipeAxisOf(dx = 7f, dy = -7f, touchSlop = 8f), equalTo(ScheduleListSwipeAxis.Undecided))
    }

    @Test
    fun `Given more horizontal travel past the slop, When checked, Then a swipe may start`() {
        assertThat(scheduleListSwipeAxisOf(dx = -8f, dy = 3f, touchSlop = 8f), equalTo(ScheduleListSwipeAxis.Horizontal))
        assertThat(scheduleListSwipeAxisOf(dx = 20f, dy = 19f, touchSlop = 8f), equalTo(ScheduleListSwipeAxis.Horizontal))
    }

    @Test
    fun `Given vertical or diagonal travel past the slop, When checked, Then the list scrolls`() {
        assertThat(scheduleListSwipeAxisOf(dx = 3f, dy = 8f, touchSlop = 8f), equalTo(ScheduleListSwipeAxis.Vertical))
        assertThat(scheduleListSwipeAxisOf(dx = 10f, dy = -10f, touchSlop = 8f), equalTo(ScheduleListSwipeAxis.Vertical))
    }

    @Test
    fun `Given a left-to-right open row, When touched on the uncovered clamp, Then it is in the clamp area`() {
        assertThat(scheduleListSwipeInClampArea(offset = -300f, rowWidth = 1000, touchX = 701f, isRtl = false), equalTo(true))
        assertThat(scheduleListSwipeInClampArea(offset = -300f, rowWidth = 1000, touchX = 700f, isRtl = false), equalTo(false))
    }

    @Test
    fun `Given a right-to-left open row, When touched on the uncovered clamp, Then it is in the clamp area`() {
        assertThat(scheduleListSwipeInClampArea(offset = 300f, rowWidth = 1000, touchX = 299f, isRtl = true), equalTo(true))
        assertThat(scheduleListSwipeInClampArea(offset = 300f, rowWidth = 1000, touchX = 300f, isRtl = true), equalTo(false))
    }

    @Test
    fun `Given a closed row, When touched anywhere, Then it is not in the clamp area`() {
        assertThat(scheduleListSwipeInClampArea(offset = 0f, rowWidth = 1000, touchX = 999f, isRtl = false), equalTo(false))
    }

    @Test
    fun `Given a closed row, When laid out, Then both buttons wait at the end edge`() {
        assertThat(
            scheduleListSwipeButtonsGeometry(offset = 0f, rowWidth = 1000f, buttonWidth = 150f),
            equalTo(ScheduleListSwipeButtonsGeometry(detailsStart = 1000f, deleteStart = 1000f, backgroundWidth = 150f))
        )
    }

    @Test
    fun `Given a half open row, When laid out, Then details slides twice as far as delete`() {
        // p = 0.5: details at W - 2bp, delete at W - bp.
        assertThat(
            scheduleListSwipeButtonsGeometry(offset = -150f, rowWidth = 1000f, buttonWidth = 150f),
            equalTo(ScheduleListSwipeButtonsGeometry(detailsStart = 850f, deleteStart = 925f, backgroundWidth = 150f))
        )
    }

    @Test
    fun `Given an open row, When laid out, Then the buttons fill the clamp`() {
        assertThat(
            scheduleListSwipeButtonsGeometry(offset = 300f, rowWidth = 1000f, buttonWidth = 150f),
            equalTo(ScheduleListSwipeButtonsGeometry(detailsStart = 700f, deleteStart = 850f, backgroundWidth = 150f))
        )
    }

    @Test
    fun `Given an over-pulled row, When laid out, Then the backgrounds widen and keep filling the gap`() {
        // p = 1.5: backgrounds 1.5 b wide from W - 3b and W - 1.5b (pivotX 0).
        val geometry = scheduleListSwipeButtonsGeometry(offset = -450f, rowWidth = 1000f, buttonWidth = 150f)
        assertEquals(550.0, geometry.detailsStart.toDouble(), EPS)
        assertEquals(775.0, geometry.deleteStart.toDouble(), EPS)
        assertEquals(225.0, geometry.backgroundWidth.toDouble(), EPS)
        assertEquals(geometry.deleteStart.toDouble(), (geometry.detailsStart + geometry.backgroundWidth).toDouble(), EPS)
    }

    @Test
    fun `Given the open easing, When sampled, Then it is DecelerateInterpolator 2_5`() {
        assertEquals(0.0, scheduleListSwipeOpenEasing(0f).toDouble(), EPS)
        assertEquals(1.0 - Math.pow(0.5, 5.0), scheduleListSwipeOpenEasing(0.5f).toDouble(), EPS)
        assertEquals(1.0, scheduleListSwipeOpenEasing(1f).toDouble(), EPS)
    }

    @Test
    fun `Given the close easing, When sampled, Then it is AccelerateInterpolator`() {
        assertEquals(0.0, scheduleListSwipeCloseEasing(0f).toDouble(), EPS)
        assertEquals(0.25, scheduleListSwipeCloseEasing(0.5f).toDouble(), EPS)
        assertEquals(1.0, scheduleListSwipeCloseEasing(1f).toDouble(), EPS)
    }

    @Test
    fun `Given a pressed delete on a shown row, When checked, Then only rows are blocked while it is shown`() {
        val shown = listOf("a", "b", "c")
        assertThat(scheduleListSwipeDeleteRunning("b", deletingKeys = setOf("b"), shownKeys = shown), equalTo(true))
        assertThat(scheduleListSwipeDeleteRunning("a", deletingKeys = setOf("b"), shownKeys = shown), equalTo(false))
    }

    @Test
    fun `Given a deleted row that left the list, When checked, Then every row is blocked until it fades out`() {
        assertThat(scheduleListSwipeDeleteRunning("a", deletingKeys = setOf("b"), shownKeys = listOf("a", "c")), equalTo(true))
    }

    @Test
    fun `Given no pressed delete, When checked, Then nothing is blocked`() {
        assertThat(scheduleListSwipeDeleteRunning("a", deletingKeys = emptySet(), shownKeys = listOf("a")), equalTo(false))
    }

    private companion object {
        const val EPS = 1e-4
    }
}
