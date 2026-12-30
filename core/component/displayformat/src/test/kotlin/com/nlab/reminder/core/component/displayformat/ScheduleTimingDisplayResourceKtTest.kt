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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.time.Instant

/**
 * @author Doohyun
 */
class ScheduleTimingDisplayResourceKtTest {
    private val seoulTimeZone = TimeZone.of("Asia/Seoul")

    @Test
    fun `Given triggerAt is date-only, When creating display resource, Then returns DateOnly with correct value`() {
        // 20:00 UTC is already the next day in Seoul, so a wrong time zone changes the date.
        val scheduleTiming = genScheduleTimingDateType(
            triggerAt = Instant.parse("2026-01-01T20:00:00Z")
        )

        val actual = ScheduleTimingDisplayResource(
            scheduleTiming = scheduleTiming,
            timeZone = seoulTimeZone,
            entryAt = Instant.parse("2026-01-01T16:00:00Z")
        )

        val expected = ScheduleTimingDisplayResource.Date(
            triggerAt = LocalDate(2026, 1, 1),
            entryAt = LocalDateTime(2026, 1, 2, 1, 0),
            repeat = scheduleTiming.dateOnlyRepeat
        )
        assertThat(actual, equalTo(expected))
    }

    @Test
    fun `Given triggerAt is datetime, When creating display resource, Then returns Datetime with correct values`() {
        val scheduleTiming = genScheduleTimingDateTimeType(
            triggerAt = Instant.parse("2026-01-01T20:00:00Z")
        )

        val actual = ScheduleTimingDisplayResource(
            scheduleTiming = scheduleTiming,
            timeZone = seoulTimeZone,
            entryAt = Instant.parse("2026-01-01T16:00:00Z")
        )

        val expected = ScheduleTimingDisplayResource.DateTime(
            triggerAt = LocalDateTime(2026, 1, 2, 5, 0),
            entryAt = LocalDateTime(2026, 1, 2, 1, 0),
            repeat = scheduleTiming.repeat
        )
        assertThat(actual, equalTo(expected))
    }
}
