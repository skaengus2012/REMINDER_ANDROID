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
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toLocalDateTime
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * @author Doohyun
 */
class ScheduleTimingDisplayResourceKtTest {
    private val triggerAt = Clock.System.now()
    private val entryAt = triggerAt - 1.hours
    private val timeZone = genTimeZoneOnDifferentDateFromUtc(triggerAt)

    @Test
    fun `Given triggerAt is date-only, When creating display resource, Then returns DateOnly with correct value`() {
        val scheduleTiming = genScheduleTimingDateType(triggerAt = triggerAt)

        val actual = ScheduleTimingDisplayResource(
            scheduleTiming = scheduleTiming,
            timeZone = timeZone,
            entryAt = entryAt
        )

        val expected = ScheduleTimingDisplayResource.Date(
            triggerAt = triggerAt.toLocalDateTime(TimeZone.UTC).date,
            entryAt = entryAt.toLocalDateTime(timeZone),
            repeat = scheduleTiming.dateOnlyRepeat
        )
        assertThat(actual, equalTo(expected))
    }

    @Test
    fun `Given triggerAt is datetime, When creating display resource, Then returns Datetime with correct values`() {
        val scheduleTiming = genScheduleTimingDateTimeType(triggerAt = triggerAt)

        val actual = ScheduleTimingDisplayResource(
            scheduleTiming = scheduleTiming,
            timeZone = timeZone,
            entryAt = entryAt
        )

        val expected = ScheduleTimingDisplayResource.DateTime(
            triggerAt = triggerAt.toLocalDateTime(timeZone),
            entryAt = entryAt.toLocalDateTime(timeZone),
            repeat = scheduleTiming.repeat
        )
        assertThat(actual, equalTo(expected))
    }
}

/**
 * Picks a random time zone where the date differs from UTC, so using the wrong time zone always fails the test.
 * UTC-12 to UTC+14 spans more than 24 hours, so there is always at least one.
 */
private fun genTimeZoneOnDifferentDateFromUtc(instant: Instant): TimeZone {
    val utcDate = instant.toLocalDateTime(TimeZone.UTC).date
    return (-12..14)
        .map { hours -> UtcOffset(hours = hours).asTimeZone() }
        .filter { timeZone -> instant.toLocalDateTime(timeZone).date != utcDate }
        .random()
}
