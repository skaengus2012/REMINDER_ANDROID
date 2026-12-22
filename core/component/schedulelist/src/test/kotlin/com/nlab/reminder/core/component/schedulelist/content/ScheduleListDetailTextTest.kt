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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import com.nlab.reminder.core.component.displayformat.ScheduleTimingDisplayResource
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.math.ceil

/**
 * @author Thalys
 */
class ScheduleListDetailTextTest {
    @Test
    fun `Given a date time without repeat, When built, Then the text is the date time and one space`() {
        val detail = detailOf(dateTimeText = "12/24")

        assertThat(detail.text.text, equalTo("12/24 "))
        assertThat(detail.text.spanStyles, equalTo(emptyList()))
        assertThat(detail.repeatSymbolRange, nullValue())
        assertThat(detail.tagRanges, equalTo(emptyList()))
    }

    @Test
    fun `Given a repeat, When built, Then the bold shifted symbol and the repeat text follow the date time`() {
        val shift = BaselineShift(0.05f)
        val detail = detailOf(dateTimeText = "12/24", repeatText = "Daily", shift = shift)

        assertThat(detail.text.text, equalTo("12/24  ↩ Daily  "))
        assertThat(detail.repeatSymbolRange, equalTo(TextRange(7, 8)))
        assertThat(
            detail.text.spanStyles,
            equalTo(
                listOf(
                    AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold, baselineShift = shift), 7, 8)
                )
            )
        )
    }

    @Test
    fun `Given an empty date time and a repeat, When built, Then only the repeat part is written`() {
        val detail = detailOf(repeatText = "Daily")

        assertThat(detail.text.text, equalTo(" ↩ Daily  "))
        assertThat(detail.repeatSymbolRange, equalTo(TextRange(1, 2)))
    }

    @Test
    fun `Given only tags, When built, Then each bold tag is followed by a space`() {
        val detail = detailOf(tagTexts = listOf("#a", "#bc"))

        assertThat(detail.text.text, equalTo("#a #bc "))
        assertThat(detail.tagRanges, equalTo(listOf(TextRange(0, 2), TextRange(3, 6))))
        assertThat(
            detail.text.spanStyles,
            equalTo(
                listOf(
                    AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), 0, 2),
                    AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), 3, 6),
                )
            )
        )
    }

    @Test
    fun `Given timing and tags, When built, Then the tag ranges start after the timing`() {
        val detail = detailOf(dateTimeText = "12/24", tagTexts = listOf("#a"))

        assertThat(detail.text.text, equalTo("12/24 #a "))
        assertThat(detail.tagRanges, equalTo(listOf(TextRange(6, 8))))
    }

    @Test
    fun `Given overdue, When built, Then the overdue range covers the whole timing and no tag`() {
        val detail = detailOf(dateTimeText = "12/24", repeatText = "Daily", overdue = true, tagTexts = listOf("#a"))

        assertThat(detail.overdueRange, equalTo(TextRange(0, "12/24  ↩ Daily  ".length)))
    }

    @Test
    fun `Given not overdue, When built, Then there is no overdue range`() {
        assertThat(detailOf(dateTimeText = "12/24").overdueRange, nullValue())
    }

    @Test
    fun `Given overdue without timing text, When built, Then there is no overdue range`() {
        assertThat(detailOf(overdue = true, tagTexts = listOf("#a")).overdueRange, nullValue())
    }

    @Test
    fun `Given a date time before entry, When overdue read, Then it is overdue`() {
        assertThat(scheduleTimingOverdue(dateTimeResource(triggerMinute = 0, entryMinute = 1)), equalTo(true))
    }

    @Test
    fun `Given a date time at or after entry, When overdue read, Then it is not overdue`() {
        assertThat(scheduleTimingOverdue(dateTimeResource(triggerMinute = 1, entryMinute = 1)), equalTo(false))
        assertThat(scheduleTimingOverdue(dateTimeResource(triggerMinute = 2, entryMinute = 1)), equalTo(false))
    }

    @Test
    fun `Given a date before the entry date, When overdue read, Then it is overdue`() {
        assertThat(scheduleTimingOverdue(dateResource(triggerDay = 23, entryDay = 24)), equalTo(true))
    }

    @Test
    fun `Given the entry date with an earlier time, When overdue read, Then it is not overdue`() {
        assertThat(scheduleTimingOverdue(dateResource(triggerDay = 24, entryDay = 24)), equalTo(false))
        assertThat(scheduleTimingOverdue(dateResource(triggerDay = 25, entryDay = 24)), equalTo(false))
    }

    @Test
    fun `Given overdue and not completed, When styled, Then the timing is red and tags take the tag colour`() {
        val detail = detailOf(dateTimeText = "12/24", overdue = true, tagTexts = listOf("#a"))

        val styled = scheduleListDetailStyledText(detail, completed = false, overdueColor = Red, tagColor = Green)

        assertThat(
            styled.spanStyles,
            equalTo(
                listOf(
                    AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), 6, 8),
                    AnnotatedString.Range(SpanStyle(color = Red), 0, 6),
                    AnnotatedString.Range(SpanStyle(color = Green), 6, 8),
                )
            )
        )
        assertThat(styled.text, equalTo(detail.text.text))
    }

    @Test
    fun `Given overdue and completed, When styled, Then the timing is not red and tags keep the tag colour`() {
        val detail = detailOf(dateTimeText = "12/24", overdue = true, tagTexts = listOf("#a"))

        val styled = scheduleListDetailStyledText(detail, completed = true, overdueColor = Red, tagColor = Green)

        assertThat(
            styled.spanStyles,
            equalTo(
                listOf(
                    AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), 6, 8),
                    AnnotatedString.Range(SpanStyle(color = Green), 6, 8),
                )
            )
        )
    }

    @Test
    fun `Given tags and no overdue timing, When styled, Then only the tags take a colour`() {
        val detail = detailOf(dateTimeText = "12/24", tagTexts = listOf("#a"))

        val styled = scheduleListDetailStyledText(detail, completed = false, overdueColor = Red, tagColor = Green)

        assertThat(
            styled.spanStyles,
            equalTo(
                listOf(
                    AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), 6, 8),
                    AnnotatedString.Range(SpanStyle(color = Green), 6, 8),
                )
            )
        )
    }

    @Test
    fun `Given nothing to colour, When styled, Then the text is returned as it is`() {
        val detail = detailOf(dateTimeText = "12/24", overdue = true)

        assertThat(
            scheduleListDetailStyledText(detail, completed = true, overdueColor = Red, tagColor = Green),
            sameInstance(detail.text)
        )
    }

    @Test
    fun `Given view shifts and ascents, When converted, Then compose rounding lands on the view shift`() {
        for (shiftPx in listOf(-3, -2, -1, 0, 1)) {
            for (ascent in 20..60) {
                // The measured ascent is an integer metric; the paint's ascent may be up to one pixel smaller.
                for (paintAscent in listOf(ascent.toFloat(), ascent - 0.5f, ascent - 0.99f)) {
                    val multiplier = repeatSymbolBaselineShiftOf(shiftPx = shiftPx, ascentPx = ascent.toFloat())
                        .multiplier
                    val composeShift = ceil(-paintAscent * multiplier).toInt()

                    assertThat("shift=$shiftPx ascent=$paintAscent", composeShift, equalTo(shiftPx))
                }
            }
        }
    }

    @Test
    fun `Given no ascent, When converted, Then there is no shift`() {
        assertThat(repeatSymbolBaselineShiftOf(shiftPx = -1, ascentPx = 0f), equalTo(BaselineShift.None))
    }

    private fun detailOf(
        dateTimeText: String = "",
        repeatText: String = "",
        overdue: Boolean = false,
        tagTexts: List<String> = emptyList(),
        shift: BaselineShift = BaselineShift.None,
    ): ScheduleListDetailText = scheduleListDetailTextOf(
        dateTimeText = dateTimeText,
        repeatText = repeatText,
        overdue = overdue,
        tagTexts = tagTexts,
        repeatSymbolBaselineShift = shift
    )

    private fun dateTimeResource(triggerMinute: Int, entryMinute: Int) = ScheduleTimingDisplayResource.DateTime(
        triggerAt = LocalDateTime(year = 2026, month = 12, day = 24, hour = 9, minute = triggerMinute),
        entryAt = LocalDateTime(year = 2026, month = 12, day = 24, hour = 9, minute = entryMinute),
        repeat = null
    )

    private fun dateResource(triggerDay: Int, entryDay: Int) = ScheduleTimingDisplayResource.Date(
        triggerAt = LocalDate(year = 2026, month = 12, day = triggerDay),
        entryAt = LocalDateTime(year = 2026, month = 12, day = entryDay, hour = 23, minute = 59),
        repeat = null
    )

    private companion object {
        val Red = Color(0xFFFF1744)
        val Green = Color(0xFF4FC498)
    }
}
