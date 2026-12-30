/*
 * Copyright (C) 2025 The N's lab Open Source Project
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

package com.nlab.reminder.core.component.displayformat

import com.nlab.reminder.core.data.model.genScheduleTimingDateTimeType
import com.nlab.reminder.core.data.model.genScheduleTimingDateType
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.time.Clock

/**
 * @author Doohyun
 */
class ScheduleTimingDisplayResourceKtTest {
    // Behind UTC, so midnight in UTC is still the previous day there.
    private val offset = UtcOffset(hours = (-12..-1).random())
    private val expectedEntryAt = Clock.System.now().toLocalDateTime(offset.asTimeZone())

    // Two days apart, so mixing up triggerAt and entryAt changes the date in any time zone.
    private val expectedTriggerDate = expectedEntryAt.date + DatePeriod(days = 2)

    @Test
    fun `Given date timing, When create resource, Then triggerAt is UTC date`() {
        val scheduleTiming = genScheduleTimingDateType(
            triggerAt = expectedTriggerDate.atStartOfDayIn(TimeZone.UTC)
        )

        val actual = ScheduleTimingDisplayResource(
            scheduleTiming = scheduleTiming,
            timeZone = offset.asTimeZone(),
            entryAt = expectedEntryAt.toInstant(offset)
        )

        val expected = ScheduleTimingDisplayResource.Date(
            triggerAt = expectedTriggerDate,
            entryAt = expectedEntryAt,
            repeat = scheduleTiming.dateOnlyRepeat
        )
        assertThat(actual, equalTo(expected))
    }

    @Test
    fun `Given datetime timing, When create resource, Then triggerAt is local datetime`() {
        val expectedTriggerAt = LocalDateTime(expectedTriggerDate, expectedEntryAt.time)
        val scheduleTiming = genScheduleTimingDateTimeType(
            triggerAt = expectedTriggerAt.toInstant(offset)
        )

        val actual = ScheduleTimingDisplayResource(
            scheduleTiming = scheduleTiming,
            timeZone = offset.asTimeZone(),
            entryAt = expectedEntryAt.toInstant(offset)
        )

        val expected = ScheduleTimingDisplayResource.DateTime(
            triggerAt = expectedTriggerAt,
            entryAt = expectedEntryAt,
            repeat = scheduleTiming.repeat
        )
        assertThat(actual, equalTo(expected))
    }
}
