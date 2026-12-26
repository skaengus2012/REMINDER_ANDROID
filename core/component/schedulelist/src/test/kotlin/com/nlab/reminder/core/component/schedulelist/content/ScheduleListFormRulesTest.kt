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
import androidx.compose.ui.text.input.TextFieldValue
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleAdd
import com.nlab.reminder.core.kotlin.toNonBlankString
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * The footer form and inline form rules (#963), as the View's `FormViewHolderDelegate` and form layout.
 *
 * @author Thalys
 */
class ScheduleListFormRulesTest {
    @Test
    fun `Given a title with spaces around it, When a plan is made, Then the title and note are kept as typed`() {
        assertThat(
            scheduleListSimpleAddOf(title = " title ", note = " note\n"),
            equalTo(SimpleAdd(headerKey = null, title = " title ".toNonBlankString(), note = " note\n"))
        )
    }

    @Test
    fun `Given an empty note, When a plan is made, Then the note is empty`() {
        assertThat(
            scheduleListSimpleAddOf(title = "title", note = ""),
            equalTo(SimpleAdd(headerKey = null, title = "title".toNonBlankString(), note = ""))
        )
    }

    @Test
    fun `Given a blank title, When a plan is made, Then there is none`() {
        assertThat(scheduleListSimpleAddOf(title = "", note = "note"), nullValue())
        assertThat(scheduleListSimpleAddOf(title = " \n ", note = "note"), nullValue())
    }

    @Test
    fun `Given an empty or blank title, When the note takes focus, Then the title becomes New plan with the cursor at the start`() {
        listOf(TextFieldValue(), TextFieldValue("  ", selection = TextRange(2))).forEach { title ->
            assertThat(
                scheduleListFormTitleOnNoteFocus(title = title, newPlanTitle = NEW_PLAN),
                equalTo(TextFieldValue(NEW_PLAN, selection = TextRange.Zero))
            )
        }
    }

    @Test
    fun `Given a typed title, When the note takes focus, Then the title stays`() {
        val title = TextFieldValue(" a", selection = TextRange(1))

        assertThat(scheduleListFormTitleOnNoteFocus(title = title, newPlanTitle = NEW_PLAN), equalTo(title))
    }

    @Test
    fun `Given a line, When the height is taken, Then the line sits the margin below the last text`() {
        assertThat(
            scheduleListFormHeight(minHeight = 52, lastTextBottom = 60, lineShown = true, lineMargin = 15, lineHeight = 1),
            equalTo(76)
        )
    }

    @Test
    fun `Given no line, When the height is taken, Then the margin does not count`() {
        assertThat(
            scheduleListFormHeight(minHeight = 52, lastTextBottom = 60, lineShown = false, lineMargin = 15, lineHeight = 1),
            equalTo(60)
        )
    }

    @Test
    fun `Given short text, When the height is taken, Then it is at least the touchable size`() {
        assertThat(
            scheduleListFormHeight(minHeight = 52, lastTextBottom = 30, lineShown = true, lineMargin = 15, lineHeight = 1),
            equalTo(52)
        )
        assertThat(
            scheduleListFormHeight(minHeight = 52, lastTextBottom = 30, lineShown = false, lineMargin = 15, lineHeight = 1),
            equalTo(52)
        )
    }

    @Test
    fun `Given a part that turns on, When it is shown, Then it shows at once, before the wait writes`() {
        assertThat(scheduleListFormShownWithHideWait(target = true, keptByWait = false), equalTo(true))
    }

    @Test
    fun `Given a part that turned off, When the wait still keeps it, Then it stays shown until the wait ends`() {
        assertThat(scheduleListFormShownWithHideWait(target = false, keptByWait = true), equalTo(true))
        assertThat(scheduleListFormShownWithHideWait(target = false, keptByWait = false), equalTo(false))
    }

    private companion object {
        const val NEW_PLAN = "New plan"
    }
}
