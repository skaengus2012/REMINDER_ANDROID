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

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.BaselineShift
import com.nlab.reminder.core.data.model.genTag
import com.nlab.reminder.core.kotlin.toNonBlankString
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * The rules of the Compose list's detail field (#962).
 *
 * @author Thalys
 */
class ScheduleListDetailEditTest {
    @Test
    fun `Given timing and tags, When the view text is made, Then the prefix ends where the first tag starts`() {
        val detail = detailOf(dateTimeText = "12/24", repeatText = "Daily", tagTexts = listOf("#a", "#bc"))

        val viewText = scheduleListDetailViewTextOf(detail, completed = false, overdueColor = RED, tagColor = GREEN)

        assertThat(viewText.prefix, equalTo("12/24  ↩ Daily  "))
        assertThat(viewText.repeatSymbolRange, equalTo(TextRange(7, 8)))
        assertThat(viewText.tagTexts, equalTo(listOf("#a", "#bc")))
        assertThat(viewText.tagColor, equalTo(GREEN))
    }

    @Test
    fun `Given only tags, When the view text is made, Then the prefix is empty`() {
        val viewText = scheduleListDetailViewTextOf(
            detailOf(tagTexts = listOf("#a")),
            completed = false,
            overdueColor = RED,
            tagColor = GREEN
        )

        assertThat(viewText.prefix, equalTo(""))
        assertThat(viewText.tagTexts, equalTo(listOf("#a")))
    }

    @Test
    fun `Given only a timing, When the view text is made, Then the whole text is the prefix`() {
        val viewText = scheduleListDetailViewTextOf(
            detailOf(dateTimeText = "12/24"),
            completed = false,
            overdueColor = RED,
            tagColor = GREEN
        )

        assertThat(viewText.prefix, equalTo("12/24 "))
        assertThat(viewText.tagTexts, equalTo(emptyList()))
    }

    @Test
    fun `Given an overdue timing, When not completed, Then the prefix takes the overdue colour`() {
        val detail = detailOf(dateTimeText = "12/24", overdue = true, tagTexts = listOf("#a"))

        assertThat(
            scheduleListDetailViewTextOf(detail, completed = false, overdueColor = RED, tagColor = GREEN).prefixColor,
            equalTo(RED)
        )
        assertThat(
            scheduleListDetailViewTextOf(detail, completed = true, overdueColor = RED, tagColor = GREEN).prefixColor,
            nullValue()
        )
    }

    @Test
    fun `Given nothing shown yet, When synced, Then everything is written`() {
        assertThat(
            scheduleListDetailSyncOf(bound = null, next = viewText(), userEdited = true, reset = false),
            equalTo(ScheduleListDetailSync.All)
        )
    }

    @Test
    fun `Given a reset, When synced, Then everything is written even with typed text`() {
        assertThat(
            scheduleListDetailSyncOf(bound = viewText(), next = viewText(), userEdited = true, reset = true),
            equalTo(ScheduleListDetailSync.All)
        )
    }

    @Test
    fun `Given the same text, When synced, Then nothing is written`() {
        assertThat(
            scheduleListDetailSyncOf(bound = viewText(), next = viewText(), userEdited = false, reset = false),
            equalTo(ScheduleListDetailSync.None)
        )
    }

    @Test
    fun `Given not typed in, When the tags or the prefix change, Then everything is written`() {
        val bound = viewText()
        listOf(
            bound.copy(tagTexts = listOf("#b")),
            bound.copy(prefix = "12/25 "),
            bound.copy(tagColor = RED),
        ).forEach { next ->
            assertThat(
                scheduleListDetailSyncOf(bound = bound, next = next, userEdited = false, reset = false),
                equalTo(ScheduleListDetailSync.All)
            )
        }
    }

    @Test
    fun `Given typed in, When the tags change, Then nothing is written`() {
        val bound = viewText()

        assertThat(
            scheduleListDetailSyncOf(
                bound = bound,
                next = bound.copy(tagTexts = listOf("#b")),
                userEdited = true,
                reset = false
            ),
            equalTo(ScheduleListDetailSync.None)
        )
    }

    @Test
    fun `Given typed in, When the prefix characters change, Then only the prefix is written`() {
        val bound = viewText()

        assertThat(
            scheduleListDetailSyncOf(
                bound = bound,
                next = bound.copy(prefix = "12/25 ", tagTexts = listOf("#b")),
                userEdited = true,
                reset = false
            ),
            equalTo(ScheduleListDetailSync.Prefix)
        )
    }

    @Test
    fun `Given the same prefix characters, When only its styles change, Then the styles change in place`() {
        val bound = viewText()
        listOf(true, false).forEach { userEdited ->
            assertThat(
                scheduleListDetailSyncOf(
                    bound = bound,
                    next = bound.copy(prefixColor = RED),
                    userEdited = userEdited,
                    reset = false
                ),
                equalTo(ScheduleListDetailSync.PrefixStyles)
            )
        }
        assertThat(
            scheduleListDetailSyncOf(
                bound = bound,
                next = bound.copy(repeatSymbolRange = TextRange(1, 2)),
                userEdited = true,
                reset = false
            ),
            equalTo(ScheduleListDetailSync.PrefixStyles)
        )
    }

    @Test
    fun `Given typed tag names, When saved, Then they are sent instead of the schedule's`() {
        val typed = setOf("typed".toNonBlankString())

        assertThat(scheduleListSavedTagNames(typedTagNames = typed, tags = listOf(genTag())), equalTo(typed))
    }

    @Test
    fun `Given nothing typed, When saved, Then the schedule's tag names are sent`() {
        val tags = listOf(genTag(), genTag())

        assertThat(
            scheduleListSavedTagNames(typedTagNames = null, tags = tags),
            equalTo(tags.map { it.name }.toSet())
        )
    }

    @Test
    fun `Given the group or the detail View focused, When the row focus is read, Then it is focused`() {
        assertThat(scheduleListRowFocused(groupFocused = false, detailViewFocused = false), equalTo(false))
        assertThat(scheduleListRowFocused(groupFocused = true, detailViewFocused = false), equalTo(true))
        assertThat(scheduleListRowFocused(groupFocused = false, detailViewFocused = true), equalTo(true))
        assertThat(scheduleListRowFocused(groupFocused = true, detailViewFocused = true), equalTo(true))
    }

    @Test
    fun `Given the real row, When focusable read, Then it needs enabled fields and tags or the focus`() {
        assertThat(scheduleListDetailFocusable(isMirror = false, enabled = true, hasTags = true, detailFocused = false), equalTo(true))
        assertThat(scheduleListDetailFocusable(isMirror = false, enabled = true, hasTags = false, detailFocused = false), equalTo(false))
        assertThat(scheduleListDetailFocusable(isMirror = false, enabled = true, hasTags = false, detailFocused = true), equalTo(true))
        assertThat(scheduleListDetailFocusable(isMirror = false, enabled = false, hasTags = true, detailFocused = true), equalTo(false))
    }

    @Test
    fun `Given the mirror, When focusable read, Then it never is`() {
        assertThat(scheduleListDetailFocusable(isMirror = true, enabled = true, hasTags = true, detailFocused = true), equalTo(false))
    }

    @Test
    fun `Given the detail had focus, When no row is focused, Then the keyboard hide waits`() {
        val focused = scheduleListKeyboardHideStepOf(armed = false, detailFocused = true)
        assertThat(focused, equalTo(ScheduleListKeyboardHideStep(armed = true, waitToHide = false)))

        assertThat(
            scheduleListKeyboardHideStepOf(armed = focused.armed, detailFocused = null),
            equalTo(ScheduleListKeyboardHideStep(armed = false, waitToHide = true))
        )
    }

    @Test
    fun `Given focus moved from the detail to the title, When no row is focused, Then the keyboard is left to Compose`() {
        val detail = scheduleListKeyboardHideStepOf(armed = false, detailFocused = true)
        val title = scheduleListKeyboardHideStepOf(armed = detail.armed, detailFocused = false)

        assertThat(
            scheduleListKeyboardHideStepOf(armed = title.armed, detailFocused = null),
            equalTo(ScheduleListKeyboardHideStep(armed = false, waitToHide = false))
        )
    }

    @Test
    fun `Given the hide waits, When another row's detail takes focus, Then the wait ends and stays armed`() {
        val waiting = scheduleListKeyboardHideStepOf(armed = true, detailFocused = null)

        assertThat(
            scheduleListKeyboardHideStepOf(armed = waiting.armed, detailFocused = true),
            equalTo(ScheduleListKeyboardHideStep(armed = true, waitToHide = false))
        )
    }

    @Test
    fun `Given no detail focus before, When no row is focused, Then nothing waits`() {
        assertThat(
            scheduleListKeyboardHideStepOf(armed = false, detailFocused = null),
            equalTo(ScheduleListKeyboardHideStep(armed = false, waitToHide = false))
        )
    }

    @Test
    fun `Given the focused detail scrolled out of the list, When read, Then the row leaves editing`() {
        assertThat(
            scheduleListDetailScrolledAway(detailFocused = true, rowVisible = false, userScrolling = true),
            equalTo(true)
        )
    }

    @Test
    fun `Given the user drags the list, When it then flings and stops, Then the user scrolls until it stops`() {
        val dragging = scheduleListUserScrollingOf(false, dragging = true, scrollInProgress = true)
        val flinging = scheduleListUserScrollingOf(dragging, dragging = false, scrollInProgress = true)
        val stopped = scheduleListUserScrollingOf(flinging, dragging = false, scrollInProgress = false)

        assertThat(listOf(dragging, flinging, stopped), equalTo(listOf(true, true, false)))
    }

    @Test
    fun `Given the list scrolls from code, When read, Then the user does not scroll`() {
        assertThat(
            scheduleListUserScrollingOf(wasUserScrolling = false, dragging = false, scrollInProgress = true),
            equalTo(false)
        )
    }

    @Test
    fun `Given the row shown, not scrolled by the user, or not focused, When read, Then the row stays as it is`() {
        assertThat(
            scheduleListDetailScrolledAway(detailFocused = true, rowVisible = true, userScrolling = true),
            equalTo(false)
        )
        assertThat(
            scheduleListDetailScrolledAway(detailFocused = true, rowVisible = false, userScrolling = false),
            equalTo(false)
        )
        assertThat(
            scheduleListDetailScrolledAway(detailFocused = false, rowVisible = false, userScrolling = true),
            equalTo(false)
        )
    }

    private fun detailOf(
        dateTimeText: String = "",
        repeatText: String = "",
        overdue: Boolean = false,
        tagTexts: List<String> = emptyList(),
    ): ScheduleListDetailText = scheduleListDetailTextOf(
        dateTimeText = dateTimeText,
        repeatText = repeatText,
        overdue = overdue,
        tagTexts = tagTexts,
        repeatSymbolBaselineShift = BaselineShift.None
    )

    private fun viewText() = ScheduleListDetailViewText(
        prefix = "12/24 ",
        prefixColor = null,
        repeatSymbolRange = null,
        tagTexts = listOf("#a"),
        tagColor = GREEN
    )

    private companion object {
        const val RED = 0xFFFF0000.toInt()
        const val GREEN = 0xFF00FF00.toInt()
    }
}
