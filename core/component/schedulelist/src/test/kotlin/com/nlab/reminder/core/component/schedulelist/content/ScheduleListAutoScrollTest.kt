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
 * The edge auto scroll and the scroll guard of a drag (#958): `ItemTouchHelper.scrollIfNecessary`,
 * `ItemTouchHelper.Callback.interpolateOutOfBoundsScroll` and the View list's `ScrollGuard`.
 *
 * @author Thalys
 */
class ScheduleListAutoScrollTest {
    private fun outOfBounds(
        drawnTop: Float,
        rowHeight: Int = 100,
        travelY: Float,
        contentTop: Int = 0,
        contentBottom: Int = 1000,
    ): Int = scheduleListAutoScrollOutOfBounds(
        drawnTop = drawnTop,
        rowHeight = rowHeight,
        travelY = travelY,
        contentTop = contentTop,
        contentBottom = contentBottom
    )

    @Test
    fun `Given the drawn row above the top while moving up, When checked, Then it is out of bounds by the overlap`() {
        // ItemTouchHelper truncates the drawn top to an int first.
        assertThat(outOfBounds(drawnTop = -30.7f, travelY = -200f), equalTo(-30))
        assertThat(outOfBounds(drawnTop = 70f, travelY = -200f, contentTop = 100), equalTo(-30))
    }

    @Test
    fun `Given the drawn row below the bottom while moving down, When checked, Then it is out of bounds by the overlap`() {
        assertThat(outOfBounds(drawnTop = 950f, travelY = 300f), equalTo(50))
    }

    @Test
    fun `Given the drawn row past an edge against the travel, When checked, Then it is not out of bounds`() {
        assertThat(outOfBounds(drawnTop = -30f, travelY = 10f), equalTo(0))
        assertThat(outOfBounds(drawnTop = 950f, travelY = -10f), equalTo(0))
        assertThat(outOfBounds(drawnTop = 950f, travelY = 0f), equalTo(0))
        assertThat(outOfBounds(drawnTop = -30f, travelY = 0f), equalTo(0))
    }

    @Test
    fun `Given the drawn row inside the list, When checked, Then it is not out of bounds`() {
        assertThat(outOfBounds(drawnTop = 0f, travelY = -10f), equalTo(0))
        assertThat(outOfBounds(drawnTop = 900f, travelY = 10f), equalTo(0))
    }

    @Test
    fun `Given scrolling just started, When a frame scrolls, Then it moves by one pixel toward the edge`() {
        assertThat(perFrame(outOfBounds = 100, elapsedMillis = 0f), equalTo(1))
        assertThat(perFrame(outOfBounds = -100, elapsedMillis = 0f), equalTo(-1))
    }

    @Test
    fun `Given 2 seconds of scrolling and a row fully out, When a frame scrolls, Then it moves by the maximum`() {
        assertThat(perFrame(outOfBounds = 100, elapsedMillis = 2000f), equalTo(50))
        assertThat(perFrame(outOfBounds = 250, elapsedMillis = 3000f), equalTo(50))
        assertThat(perFrame(outOfBounds = -100, elapsedMillis = 2000f), equalTo(-50))
    }

    @Test
    fun `Given scrolling for a while, When a frame scrolls, Then it accelerates with t to the fifth`() {
        // 50 * 0.5^5 = 1.5625 -> 1; 50 * 0.9^5 = 29.52 -> 29.
        assertThat(perFrame(outOfBounds = 100, elapsedMillis = 1000f), equalTo(1))
        assertThat(perFrame(outOfBounds = 100, elapsedMillis = 1800f), equalTo(29))
    }

    @Test
    fun `Given a row partly out, When a frame scrolls, Then the speed is capped by how far it is out`() {
        // Half of the row out: 50 * (1 - 0.5^5) = 48.44 -> 48.
        assertThat(perFrame(outOfBounds = 50, elapsedMillis = 2000f), equalTo(48))
        assertThat(perFrame(outOfBounds = -50, elapsedMillis = 2000f), equalTo(-48))
    }

    @Test
    fun `Given a row without height, When a frame scrolls, Then the row counts as fully out`() {
        assertThat(
            scheduleListAutoScrollPerFrame(
                outOfBounds = 30,
                rowHeight = 0,
                maxScrollPerFrame = 50,
                elapsedMillis = 2000f
            ),
            equalTo(50)
        )
    }

    @Test
    fun `Given the row back in bounds, When a frame is stepped, Then nothing scrolls and the acceleration restarts`() {
        val step = step(outOfBounds = 0, elapsedMillis = 1500f)
        assertThat(step, equalTo(ScheduleListAutoScrollStep(elapsedMillis = 0f, distance = 0f, inBounds = true)))
    }

    @Test
    fun `Given the guard on, When a frame is stepped, Then nothing scrolls but the acceleration goes on`() {
        val step = step(outOfBounds = 100, guardBlocked = true, frameMillis = 16f, elapsedMillis = 1000f)
        assertThat(step, equalTo(ScheduleListAutoScrollStep(elapsedMillis = 1016f, distance = 0f, inBounds = false)))
    }

    @Test
    fun `Given a row out of bounds, When a frame is stepped, Then it scrolls by the frame's share of the step`() {
        val step = step(outOfBounds = 100, frameMillis = 1000f / 120, elapsedMillis = 2000f)
        assertEquals(2000.0 + 1000.0 / 120, step.elapsedMillis.toDouble(), EPS)
        assertEquals(25.0, step.distance.toDouble(), EPS)
        assertThat(step.inBounds, equalTo(false))
    }

    @Test
    fun `Given a long frame, When a frame is stepped, Then all its time accelerates but the distance is capped`() {
        val step = step(outOfBounds = 100, frameMillis = 200f, elapsedMillis = 1900f)
        assertEquals(2100.0, step.elapsedMillis.toDouble(), EPS)
        assertEquals(150.0, step.distance.toDouble(), EPS)
    }

    @Test
    fun `Given a frame of a 60 Hz screen, When the distance is taken, Then it is the per-frame value`() {
        assertEquals(20.0, scheduleListAutoScrollDistance(perFrame = 20, frameMillis = 1000f / 60).toDouble(), EPS)
    }

    @Test
    fun `Given a frame of a 120 Hz screen, When the distance is taken, Then it is half the per-frame value`() {
        assertEquals(10.0, scheduleListAutoScrollDistance(perFrame = 20, frameMillis = 1000f / 120).toDouble(), EPS)
        assertEquals(-0.5, scheduleListAutoScrollDistance(perFrame = -1, frameMillis = 1000f / 120).toDouble(), EPS)
    }

    @Test
    fun `Given a long frame, When the distance is taken, Then it counts for at most three 60 Hz frames`() {
        assertEquals(60.0, scheduleListAutoScrollDistance(perFrame = 20, frameMillis = 3000f / 60).toDouble(), EPS)
        assertEquals(60.0, scheduleListAutoScrollDistance(perFrame = 20, frameMillis = 200f).toDouble(), EPS)
    }

    @Test
    fun `Given the mirror centre within 24 dp of the list, When guarded, Then scrolling goes on`() {
        assertThat(scheduleListScrollGuardBlocked(mirrorCenterY = -24f, listHeight = 1000, margin = 24f), equalTo(false))
        assertThat(scheduleListScrollGuardBlocked(mirrorCenterY = 500f, listHeight = 1000, margin = 24f), equalTo(false))
        assertThat(scheduleListScrollGuardBlocked(mirrorCenterY = 1024f, listHeight = 1000, margin = 24f), equalTo(false))
    }

    @Test
    fun `Given the mirror centre more than 24 dp outside the list, When guarded, Then scrolling stops`() {
        assertThat(scheduleListScrollGuardBlocked(mirrorCenterY = -24.5f, listHeight = 1000, margin = 24f), equalTo(true))
        assertThat(scheduleListScrollGuardBlocked(mirrorCenterY = 1024.5f, listHeight = 1000, margin = 24f), equalTo(true))
    }

    private fun step(
        outOfBounds: Int,
        guardBlocked: Boolean = false,
        frameMillis: Float = 1000f / 60,
        elapsedMillis: Float,
    ): ScheduleListAutoScrollStep = scheduleListAutoScrollStep(
        outOfBounds = outOfBounds,
        guardBlocked = guardBlocked,
        frameMillis = frameMillis,
        elapsedMillis = elapsedMillis,
        rowHeight = 100,
        maxScrollPerFrame = 50
    )

    private fun perFrame(outOfBounds: Int, elapsedMillis: Float): Int = scheduleListAutoScrollPerFrame(
        outOfBounds = outOfBounds,
        rowHeight = 100,
        maxScrollPerFrame = 50,
        elapsedMillis = elapsedMillis
    )

    private companion object {
        const val EPS = 1e-4
    }
}
