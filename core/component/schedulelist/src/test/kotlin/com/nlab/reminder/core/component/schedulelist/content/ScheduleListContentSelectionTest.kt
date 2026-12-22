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
import org.junit.Test

/**
 * @author Thalys
 */
class ScheduleListContentSelectionTest {
    @Test
    fun `Given fraction 0, When geometry read, Then the complete button shows and the selection elements are outside the row`() {
        assertThat(
            geometryOf(fraction = 0f),
            equalTo(
                ScheduleListContentSelectionGeometry(
                    completeStart = 7f,
                    completeAlpha = 1f,
                    selectionStart = -50f,
                    selectionAlpha = 0f,
                    handleEndInset = 0f,
                    handleAlpha = 0f,
                    linkCardEndPadding = 20f,
                )
            )
        )
    }

    @Test
    fun `Given fraction 1, When geometry read, Then the selection button takes the complete button place and the handle ends the row`() {
        assertThat(
            geometryOf(fraction = 1f),
            equalTo(
                ScheduleListContentSelectionGeometry(
                    completeStart = 46f,
                    completeAlpha = 0f,
                    selectionStart = 7f,
                    selectionAlpha = 1f,
                    handleEndInset = 50f,
                    handleAlpha = 1f,
                    linkCardEndPadding = 50f,
                )
            )
        )
    }

    @Test
    fun `Given a fraction between, When geometry read, Then every value moves linearly`() {
        assertThat(
            geometryOf(fraction = 0.5f),
            equalTo(
                ScheduleListContentSelectionGeometry(
                    completeStart = 26.5f,
                    completeAlpha = 0.5f,
                    selectionStart = -21.5f,
                    selectionAlpha = 0.5f,
                    handleEndInset = 25f,
                    handleAlpha = 0.5f,
                    linkCardEndPadding = 35f,
                )
            )
        )
    }

    @Test
    fun `Given a fraction outside 0 to 1, When geometry read, Then it is clamped`() {
        assertThat(geometryOf(fraction = -0.5f), equalTo(geometryOf(fraction = 0f)))
        assertThat(geometryOf(fraction = 1.5f), equalTo(geometryOf(fraction = 1f)))
    }

    @Test
    fun `Given a row width, When handle start read, Then it is the end inset before the row end`() {
        assertThat(geometryOf(fraction = 1f).handleStart(rowWidth = 400f), equalTo(350f))
        assertThat(geometryOf(fraction = 0f).handleStart(rowWidth = 400f), equalTo(400f))
    }

    @Test
    fun `Given a fraction, When alphas read alone, Then they match the geometry and are clamped`() {
        listOf(-0.5f, 0f, 0.25f, 1f, 1.5f).forEach { fraction ->
            val geometry = geometryOf(fraction)
            assertThat(scheduleListContentCompleteAlphaOf(fraction), equalTo(geometry.completeAlpha))
            assertThat(scheduleListContentSelectionAlphaOf(fraction), equalTo(geometry.selectionAlpha))
            assertThat(scheduleListContentSelectionAlphaOf(fraction), equalTo(geometry.handleAlpha))
        }
    }

    @Test
    fun `Given the mode and the fraction at rest, When slots read, Then only the mode's buttons are shown`() {
        assertThat(scheduleListContentCompleteShown(selectionMode = false, fraction = 0f), equalTo(true))
        assertThat(scheduleListContentSelectionShown(selectionMode = false, fraction = 0f), equalTo(false))
        assertThat(scheduleListContentCompleteShown(selectionMode = true, fraction = 1f), equalTo(false))
        assertThat(scheduleListContentSelectionShown(selectionMode = true, fraction = 1f), equalTo(true))
    }

    @Test
    fun `Given the mode changed before the fraction moved, When slots read, Then both buttons are shown`() {
        assertThat(scheduleListContentCompleteShown(selectionMode = true, fraction = 0f), equalTo(true))
        assertThat(scheduleListContentSelectionShown(selectionMode = true, fraction = 0f), equalTo(true))
        assertThat(scheduleListContentCompleteShown(selectionMode = false, fraction = 1f), equalTo(true))
        assertThat(scheduleListContentSelectionShown(selectionMode = false, fraction = 1f), equalTo(true))
    }

    @Test
    fun `Given a fraction between, When slots read, Then both buttons are shown in either mode`() {
        listOf(false, true).forEach { selectionMode ->
            assertThat(scheduleListContentCompleteShown(selectionMode, fraction = 0.5f), equalTo(true))
            assertThat(scheduleListContentSelectionShown(selectionMode, fraction = 0.5f), equalTo(true))
        }
    }

    @Test
    fun `Given a selection mode, When the fraction read, Then it is 1 in selection mode and 0 outside`() {
        assertThat(scheduleListContentSelectionFraction(selectionMode = true), equalTo(1f))
        assertThat(scheduleListContentSelectionFraction(selectionMode = false), equalTo(0f))
    }

    @Test
    fun `Given a line top, When selection button top read, Then the button is centred between the row top and the line`() {
        assertThat(scheduleListContentSelectionButtonTop(lineTop = 90f, buttonSize = 50f), equalTo(20f))
    }

    @Test
    fun `Given the line at its minimum, When selection button top read, Then the button starts at the row top`() {
        assertThat(scheduleListContentSelectionButtonTop(lineTop = 50f, buttonSize = 50f), equalTo(0f))
        assertThat(scheduleListContentSelectionButtonTop(lineTop = 40f, buttonSize = 50f), equalTo(0f))
    }

    @Test
    fun `Given a row height, When handle top read, Then the handle is centred in the whole row`() {
        assertThat(scheduleListContentHandleTop(rowHeight = 90.5f, buttonSize = 50f), equalTo(20.25f))
        assertThat(scheduleListContentHandleTop(rowHeight = 50.5f, buttonSize = 50f), equalTo(0.25f))
    }

    @Test
    fun `Given a row, When link card width read, Then it runs from the data start to the end padding`() {
        assertThat(
            scheduleListContentLinkCardWidth(rowWidth = 400f, dataStart = 57f, endPadding = 20f, maxWidth = 500f),
            equalTo(323f)
        )
        assertThat(
            scheduleListContentLinkCardWidth(rowWidth = 400f, dataStart = 57f, endPadding = 50f, maxWidth = 500f),
            equalTo(293f)
        )
    }

    @Test
    fun `Given a wide row, When link card width read, Then it stops at the maximum`() {
        assertThat(
            scheduleListContentLinkCardWidth(rowWidth = 1000f, dataStart = 57f, endPadding = 20f, maxWidth = 500f),
            equalTo(500f)
        )
    }

    @Test
    fun `Given a row narrower than the paddings, When link card width read, Then it is 0`() {
        assertThat(
            scheduleListContentLinkCardWidth(rowWidth = 60f, dataStart = 57f, endPadding = 20f, maxWidth = 500f),
            equalTo(0f)
        )
    }

    @Test
    fun `Given the complete button at the normal start, When visible width read, Then all of it shows`() {
        assertThat(
            scheduleListContentCompleteVisibleWidth(completeStart = 7, buttonSize = 50, dataStart = 57),
            equalTo(50)
        )
    }

    @Test
    fun `Given the complete button moving to the end, When visible width read, Then the part past the data start is hidden`() {
        assertThat(
            scheduleListContentCompleteVisibleWidth(completeStart = 27, buttonSize = 50, dataStart = 57),
            equalTo(30)
        )
        assertThat(
            scheduleListContentCompleteVisibleWidth(completeStart = 46, buttonSize = 50, dataStart = 57),
            equalTo(11)
        )
    }

    @Test
    fun `Given the complete button outside the visible range, When visible width read, Then it is clamped to the button`() {
        assertThat(
            scheduleListContentCompleteVisibleWidth(completeStart = 60, buttonSize = 50, dataStart = 57),
            equalTo(0)
        )
        assertThat(
            scheduleListContentCompleteVisibleWidth(completeStart = 0, buttonSize = 50, dataStart = 57),
            equalTo(50)
        )
    }

    @Test
    fun `Given LTR, When start clip read, Then it keeps the visible width from the left`() {
        assertThat(
            scheduleListContentStartClip(visibleWidth = 30f, width = 50f, isLtr = true),
            equalTo(ScheduleListContentClip(left = 0f, right = 30f))
        )
    }

    @Test
    fun `Given RTL, When start clip read, Then it keeps the visible width from the right`() {
        assertThat(
            scheduleListContentStartClip(visibleWidth = 30f, width = 50f, isLtr = false),
            equalTo(ScheduleListContentClip(left = 20f, right = 50f))
        )
    }

    @Test
    fun `Given the mode an element belongs to, When composed read, Then it is composed without reading its visibility`() {
        assertThat(scheduleListContentSlotComposed(inMode = true, visible = { error("not read in its mode") }), equalTo(true))
    }

    @Test
    fun `Given the other mode, When composed read, Then it stays composed only while it is visible`() {
        assertThat(scheduleListContentSlotComposed(inMode = false, visible = { true }), equalTo(true))
        assertThat(scheduleListContentSlotComposed(inMode = false, visible = { false }), equalTo(false))
    }

    @Test
    fun `Given a shown row away from the target, When the transition read, Then it animates`() {
        assertThat(
            scheduleListContentSelectionTransitionOf(firstRun = false, rowShown = { true }, value = 0f, target = 1f),
            equalTo(ScheduleListContentSelectionTransition.Animate)
        )
        assertThat(
            scheduleListContentSelectionTransitionOf(firstRun = false, rowShown = { true }, value = 0.4f, target = 0f),
            equalTo(ScheduleListContentSelectionTransition.Animate)
        )
    }

    @Test
    fun `Given a row not shown away from the target, When the transition read, Then it snaps to the target`() {
        assertThat(
            scheduleListContentSelectionTransitionOf(firstRun = false, rowShown = { false }, value = 0f, target = 1f),
            equalTo(ScheduleListContentSelectionTransition.Snap)
        )
    }

    @Test
    fun `Given a row at the target, When the transition read, Then nothing runs`() {
        assertThat(
            scheduleListContentSelectionTransitionOf(firstRun = false, rowShown = { true }, value = 1f, target = 1f),
            equalTo(ScheduleListContentSelectionTransition.None)
        )
        assertThat(
            scheduleListContentSelectionTransitionOf(firstRun = false, rowShown = { false }, value = 0f, target = 0f),
            equalTo(ScheduleListContentSelectionTransition.None)
        )
    }

    @Test
    fun `Given a row leaving the screen during the transition, When the transition read, Then it snaps to the target`() {
        assertThat(
            scheduleListContentSelectionTransitionOf(firstRun = false, rowShown = { false }, value = 0.4f, target = 0f),
            equalTo(ScheduleListContentSelectionTransition.Snap)
        )
    }

    @Test
    fun `Given the first run away from the target, When the transition read, Then it snaps without asking if shown`() {
        assertThat(
            scheduleListContentSelectionTransitionOf(
                firstRun = true,
                rowShown = { error("not read on the first run") },
                value = 0f,
                target = 1f
            ),
            equalTo(ScheduleListContentSelectionTransition.Snap)
        )
    }

    @Test
    fun `Given a row at the target, When the transition read, Then it does not ask if the row is shown`() {
        assertThat(
            scheduleListContentSelectionTransitionOf(
                firstRun = true,
                rowShown = { error("not read at the target") },
                value = 1f,
                target = 1f
            ),
            equalTo(ScheduleListContentSelectionTransition.None)
        )
    }
}

private fun geometryOf(fraction: Float) = scheduleListContentSelectionGeometryOf(
    fraction = fraction,
    buttonSize = 50f,
    dataStart = 57f,
    completeShift = 39f,
    linkCardEndPadding = 20f,
    selectionLinkCardEndPadding = 50f,
)
