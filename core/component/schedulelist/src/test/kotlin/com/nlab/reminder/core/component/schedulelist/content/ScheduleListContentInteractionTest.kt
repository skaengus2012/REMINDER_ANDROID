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
 * One test per row of the interaction contract in #932, plus edges.
 *
 * @author Thalys
 */
class ScheduleListContentInteractionTest {
    @Test
    fun `Given nothing going on, When interaction read, Then swipe and long press drag can start and fields are enabled`() {
        val interaction = scheduleListContentInteractionOf(ScheduleListContentConditions())
        assertThat(
            interaction,
            equalTo(
                ScheduleListContentInteraction(
                    canStartSwipe = true,
                    canStartLongPressDrag = true,
                    canStartHandleDrag = false,
                    fieldsEnabled = true,
                    completeButtonEnabled = true,
                    selectionButtonEnabled = false,
                    clampAllowed = true,
                )
            )
        )
    }

    // Contract row 1: range selection in title or note, or detail focused.
    @Test
    fun `Given a range selection in title, note or a focused detail, When interaction read, Then swipe and drag cannot start`() {
        listOf(
            ScheduleListContentConditions(titleHasRangeSelection = true),
            ScheduleListContentConditions(noteHasRangeSelection = true),
            ScheduleListContentConditions(detailFocused = true),
            ScheduleListContentConditions(selectionMode = true, titleHasRangeSelection = true),
        ).forEach { conditions ->
            val interaction = scheduleListContentInteractionOf(conditions)
            assertThat(interaction.canStartSwipe, equalTo(false))
            assertThat(interaction.canStartLongPressDrag, equalTo(false))
            assertThat(interaction.canStartHandleDrag, equalTo(false))
        }
    }

    // Contract row 2: only a cursor in title or note. The model has no cursor input: a cursor alone is the default.
    @Test
    fun `Given only a cursor, When a drag or swipe of this row starts, Then it could start and the fields turn disabled`() {
        val beforeStart = scheduleListContentInteractionOf(ScheduleListContentConditions())
        assertThat(beforeStart.canStartSwipe, equalTo(true))
        assertThat(beforeStart.canStartLongPressDrag, equalTo(true))

        val dragging = scheduleListContentInteractionOf(
            ScheduleListContentConditions(rowDragging = true, listDragging = true)
        )
        val swiping = scheduleListContentInteractionOf(
            ScheduleListContentConditions(rowSwiping = true, listSwiping = true)
        )
        assertThat(dragging.fieldsEnabled, equalTo(false))
        assertThat(swiping.fieldsEnabled, equalTo(false))
    }

    // Contract row 3: selection mode, dragging or swiping.
    @Test
    fun `Given selection mode, this row dragged or this row swiped, When interaction read, Then fields are disabled`() {
        listOf(
            ScheduleListContentConditions(selectionMode = true),
            ScheduleListContentConditions(rowDragging = true, listDragging = true),
            ScheduleListContentConditions(rowSwiping = true, listSwiping = true),
        ).forEach { conditions ->
            assertThat(scheduleListContentInteractionOf(conditions).fieldsEnabled, equalTo(false))
        }
    }

    @Test
    fun `Given another row dragged or swiped, When interaction read, Then this row keeps its fields enabled`() {
        listOf(
            ScheduleListContentConditions(listDragging = true),
            ScheduleListContentConditions(listSwiping = true),
        ).forEach { conditions ->
            assertThat(scheduleListContentInteractionOf(conditions).fieldsEnabled, equalTo(true))
        }
    }

    // Contract row 4: selection mode.
    @Test
    fun `Given selection mode, When interaction read, Then only handle drag can start, no clamp and the selection button replaces the complete button`() {
        val interaction = scheduleListContentInteractionOf(ScheduleListContentConditions(selectionMode = true))
        assertThat(
            interaction,
            equalTo(
                ScheduleListContentInteraction(
                    canStartSwipe = false,
                    canStartLongPressDrag = false,
                    canStartHandleDrag = true,
                    fieldsEnabled = false,
                    completeButtonEnabled = false,
                    selectionButtonEnabled = true,
                    clampAllowed = false,
                )
            )
        )
    }

    // Contract row 5: swipe and drag are mutually exclusive.
    @Test
    fun `Given a drag in the list, When interaction read, Then swipe and another drag cannot start`() {
        listOf(
            ScheduleListContentConditions(listDragging = true),
            ScheduleListContentConditions(selectionMode = true, listDragging = true),
        ).forEach { conditions ->
            val interaction = scheduleListContentInteractionOf(conditions)
            assertThat(interaction.canStartSwipe, equalTo(false))
            assertThat(interaction.canStartLongPressDrag, equalTo(false))
            assertThat(interaction.canStartHandleDrag, equalTo(false))
        }
    }

    @Test
    fun `Given a swipe in the list, When interaction read, Then a drag cannot start but a swipe on another row can`() {
        val interaction = scheduleListContentInteractionOf(ScheduleListContentConditions(listSwiping = true))
        assertThat(interaction.canStartLongPressDrag, equalTo(false))
        assertThat(interaction.canStartHandleDrag, equalTo(false))
        assertThat(interaction.canStartSwipe, equalTo(true))
    }

    @Test
    fun `Given this row's clamp open, When interaction read, Then it can still be swiped closed`() {
        val interaction = scheduleListContentInteractionOf(
            ScheduleListContentConditions(rowSwiping = true, listSwiping = true)
        )
        assertThat(interaction.canStartSwipe, equalTo(true))
    }

    // Contract row 6: completion toggle waiting to apply, delete animation running. The contract blocks only the
    // swipe, so a drag stays possible (decision D7 of #954).
    @Test
    fun `Given a completion waiting to apply or a delete animation, When interaction read, Then swipe cannot start but drag can`() {
        listOf(
            ScheduleListContentConditions(completionPending = true),
            ScheduleListContentConditions(deleteAnimating = true),
        ).forEach { conditions ->
            val interaction = scheduleListContentInteractionOf(conditions)
            assertThat(interaction.canStartSwipe, equalTo(false))
            assertThat(interaction.canStartLongPressDrag, equalTo(true))
        }
    }

    @Test
    fun `Given selection mode is off, When interaction read, Then handle drag cannot start`() {
        assertThat(
            scheduleListContentInteractionOf(ScheduleListContentConditions()).canStartHandleDrag,
            equalTo(false)
        )
    }
}
