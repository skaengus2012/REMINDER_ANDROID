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
 * The thumbnail scale of a dragged row and where its mirror is drawn (#958), as `ScheduleListItemTouchCallback`.
 *
 * @author Thalys
 */
class ScheduleListDragScaleTest {
    @Test
    fun `Given a row taller than the target, When dragged, Then it scales to the target height`() {
        assertEquals(0.5, scheduleListDragScale(rowHeight = 600, targetHeight = 300f).toDouble(), EPS)
    }

    @Test
    fun `Given a row not taller than the target, When dragged, Then it keeps its size`() {
        assertThat(scheduleListDragScale(rowHeight = 300, targetHeight = 300f), equalTo(1f))
        assertThat(scheduleListDragScale(rowHeight = 120, targetHeight = 300f), equalTo(1f))
    }

    @Test
    fun `Given a row with no height, When dragged, Then it keeps its size`() {
        assertThat(scheduleListDragScale(rowHeight = 0, targetHeight = 300f), equalTo(1f))
    }

    @Test
    fun `Given a row without thumbnail, When dragged, Then the mirror is not offset`() {
        assertThat(scheduleListDragMirrorOffsetY(rowHeight = 400, scale = 0.5f, scaleNeeded = false), equalTo(0f))
    }

    @Test
    fun `Given a scaled thumbnail row, When dragged, Then the mirror is the scaled original's top minus a quarter height`() {
        // The View reads getLocationInWindow of the original scaled about its centre (+ h/2 * (1 - s)), minus h/4.
        assertEquals(
            100.0 - 100.0,
            scheduleListDragMirrorOffsetY(rowHeight = 400, scale = 0.5f, scaleNeeded = true).toDouble(),
            EPS
        )
        assertEquals(
            225.0 - 150.0,
            scheduleListDragMirrorOffsetY(rowHeight = 600, scale = 0.25f, scaleNeeded = true).toDouble(),
            EPS
        )
    }

    @Test
    fun `Given an unscaled thumbnail row, When dragged, Then the mirror is a quarter height higher`() {
        assertEquals(
            -50.0,
            scheduleListDragMirrorOffsetY(rowHeight = 200, scale = 1f, scaleNeeded = true).toDouble(),
            EPS
        )
    }

    @Test
    fun `Given no scale, When dragged, Then the mirror follows the finger's travel only`() {
        assertThat(scheduleListDragMirrorOffsetX(touchX = 10f, width = 1000, scale = 1f), equalTo(0f))
        assertThat(scheduleListDragMirrorOffsetX(touchX = 500f, width = 1000, scale = 1f), equalTo(0f))
        assertThat(scheduleListDragMirrorOffsetX(touchX = 990f, width = 1000, scale = 1f), equalTo(0f))
    }

    @Test
    fun `Given a scaled mirror and a touch in the middle, When dragged, Then the scaled mirror is centred on the touch`() {
        val offset = scheduleListDragMirrorOffsetX(touchX = 400f, width = 1000, scale = 0.5f)
        // The frame is scaled about its centre: visible centre = offset + width / 2.
        assertEquals(400.0, (offset + 500f).toDouble(), EPS)
    }

    @Test
    fun `Given a scaled mirror and a touch near the start, When dragged, Then the scaled mirror starts at the list start`() {
        val offset = scheduleListDragMirrorOffsetX(touchX = 100f, width = 1000, scale = 0.5f)
        // Visible left = offset + width * (1 - s) / 2.
        assertEquals(0.0, (offset + 250f).toDouble(), EPS)
    }

    @Test
    fun `Given a scaled mirror and a touch near the end, When dragged, Then the scaled mirror ends at the list end`() {
        val offset = scheduleListDragMirrorOffsetX(touchX = 900f, width = 1000, scale = 0.5f)
        // Visible right = offset + width - width * (1 - s) / 2.
        assertEquals(1000.0, (offset + 1000f - 250f).toDouble(), EPS)
    }

    @Test
    fun `Given the overshoot easing, When evaluated, Then it starts at 0, passes 1 and ends at 1`() {
        assertEquals(0.0, overshootEasing(0f).toDouble(), EPS)
        assertEquals(1.0, overshootEasing(1f).toDouble(), EPS)
        // OvershootInterpolator(2f): (t - 1)^2 * (3 (t - 1) + 2) + 1; at 0.5 -> 0.25 * 0.5 + 1.
        assertEquals(1.125, overshootEasing(0.5f).toDouble(), EPS)
        assertEquals(0.5625 * (-0.25) + 1.0, overshootEasing(0.25f).toDouble(), EPS)
    }

    private companion object {
        const val EPS = 1e-4
    }
}
