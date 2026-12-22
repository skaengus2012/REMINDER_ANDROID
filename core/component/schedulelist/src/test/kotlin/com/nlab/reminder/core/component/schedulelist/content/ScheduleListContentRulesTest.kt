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
class ScheduleListContentRulesTest {
    @Test
    fun `Given an empty note and no focus, When note visibility read, Then the note is hidden`() {
        assertThat(scheduleListContentNoteVisible(note = null, rowFocused = false), equalTo(false))
        assertThat(scheduleListContentNoteVisible(note = "", rowFocused = false), equalTo(false))
    }

    @Test
    fun `Given a note or a focused row, When note visibility read, Then the note is shown`() {
        assertThat(scheduleListContentNoteVisible(note = "memo", rowFocused = false), equalTo(true))
        assertThat(scheduleListContentNoteVisible(note = null, rowFocused = true), equalTo(true))
    }

    @Test
    fun `Given no timing and no tags, When detail visibility read, Then the detail is hidden`() {
        assertThat(scheduleListContentDetailVisible(hasTiming = false, tagCount = 0), equalTo(false))
    }

    @Test
    fun `Given a timing or a tag, When detail visibility read, Then the detail is shown`() {
        assertThat(scheduleListContentDetailVisible(hasTiming = true, tagCount = 0), equalTo(true))
        assertThat(scheduleListContentDetailVisible(hasTiming = false, tagCount = 1), equalTo(true))
    }

    @Test
    fun `Given timing text and tags, When detail text built, Then each tag follows the timing with a trailing space`() {
        assertThat(
            scheduleListContentDetailText(timingText = "12/24 ", tagTexts = listOf("#a", "#b")),
            equalTo("12/24 #a #b ")
        )
    }

    @Test
    fun `Given only timing or only tags, When detail text built, Then only that part is written`() {
        assertThat(scheduleListContentDetailText(timingText = "12/24 ", tagTexts = emptyList()), equalTo("12/24 "))
        assertThat(scheduleListContentDetailText(timingText = "", tagTexts = listOf("#a")), equalTo("#a "))
        assertThat(scheduleListContentDetailText(timingText = "", tagTexts = emptyList()), equalTo(""))
    }

    @Test
    fun `Given not completed, When tones read, Then title is content 1 and note and detail are content 2`() {
        assertThat(
            scheduleListContentTonesOf(completionChecked = false),
            equalTo(
                ScheduleListContentTones(
                    title = ScheduleListContentTone.Content1,
                    note = ScheduleListContentTone.Content2,
                    noteHint = ScheduleListContentTone.Content2Hint,
                    detail = ScheduleListContentTone.Content2,
                )
            )
        )
    }

    @Test
    fun `Given completed, When tones read, Then texts are content 3 and the hint stays content 2 hint`() {
        assertThat(
            scheduleListContentTonesOf(completionChecked = true),
            equalTo(
                ScheduleListContentTones(
                    title = ScheduleListContentTone.Content3,
                    note = ScheduleListContentTone.Content3,
                    noteHint = ScheduleListContentTone.Content2Hint,
                    detail = ScheduleListContentTone.Content3,
                )
            )
        )
    }

    @Test
    fun `Given a single line shorter than the minimum, When title box read, Then the minimum box is centred on the button`() {
        assertThat(
            scheduleListContentTitleBox(centerY = 25f, minHeight = 22f, textHeight = 18f, firstLineHeight = 18f),
            equalTo(ScheduleListContentTitleBox(top = 14f, height = 22f, textTop = 16f))
        )
    }

    @Test
    fun `Given several lines, When title box read, Then the first line is centred on the button`() {
        assertThat(
            scheduleListContentTitleBox(centerY = 25f, minHeight = 22f, textHeight = 36f, firstLineHeight = 18f),
            equalTo(ScheduleListContentTitleBox(top = 16f, height = 36f, textTop = 16f))
        )
    }

    @Test
    fun `Given a first line taller than the button, When title box read, Then the box starts at the top`() {
        assertThat(
            scheduleListContentTitleBox(centerY = 25f, minHeight = 22f, textHeight = 60f, firstLineHeight = 60f),
            equalTo(ScheduleListContentTitleBox(top = 0f, height = 60f, textTop = 0f))
        )
    }

    @Test
    fun `Given a one line probe taller than the title text, When title box read, Then the text height is used`() {
        assertThat(
            scheduleListContentTitleBox(centerY = 25f, minHeight = 10f, textHeight = 16f, firstLineHeight = 20f),
            equalTo(ScheduleListContentTitleBox(top = 17f, height = 16f, textTop = 17f))
        )
    }

    @Test
    fun `Given info visibility, When title end padding read, Then it is the info button while shown, else the gone margin`() {
        assertThat(
            scheduleListContentTitleEndPadding(
                infoVisible = true,
                selectionMode = false,
                infoButtonSize = 50f,
                selectionEndPadding = 50f,
                goneMargin = 20f
            ),
            equalTo(50f)
        )
        assertThat(
            scheduleListContentTitleEndPadding(
                infoVisible = false,
                selectionMode = false,
                infoButtonSize = 50f,
                selectionEndPadding = 50f,
                goneMargin = 20f
            ),
            equalTo(20f)
        )
    }

    @Test
    fun `Given selection mode without the info button, When title end padding read, Then it is the selection end padding`() {
        assertThat(
            scheduleListContentTitleEndPadding(
                infoVisible = false,
                selectionMode = true,
                infoButtonSize = 50f,
                selectionEndPadding = 48f,
                goneMargin = 20f
            ),
            equalTo(48f)
        )
    }

    @Test
    fun `Given short texts, When line top read, Then the line sits at the minimum`() {
        assertThat(scheduleListContentLineTop(minTop = 50f, lastTextBottom = 30f, margin = 15f), equalTo(50f))
    }

    @Test
    fun `Given tall texts, When line top read, Then the line sits the margin below the last text`() {
        assertThat(scheduleListContentLineTop(minTop = 50f, lastTextBottom = 60f, margin = 15f), equalTo(75f))
    }
}
