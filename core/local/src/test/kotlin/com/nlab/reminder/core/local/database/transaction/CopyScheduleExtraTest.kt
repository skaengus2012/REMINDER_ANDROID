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

package com.nlab.reminder.core.local.database.transaction

import com.nlab.reminder.core.local.database.configuration.genInMemoryReminderDatabase
import com.nlab.reminder.core.local.database.entity.REPEAT_SETTING_PROPERTY_WEEKLY
import com.nlab.reminder.core.local.database.entity.RepeatDetailEntity
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * @author Doohyun
 */
@RunWith(RobolectricTestRunner::class)
internal class CopyScheduleExtraTest {
    private val database = genInMemoryReminderDatabase()
    private val copyScheduleExtra = CopyScheduleExtra(
        scheduleTagListDAO = database.scheduleTagListDAO(),
        insertAndGetScheduleExtra = InsertAndGetScheduleExtra(
            scheduleTagListDAO = database.scheduleTagListDAO(),
            repeatDetailDAO = database.repeatDetailDAO()
        )
    )

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `Given tagged schedules, When copied, Then only tags of the source are linked to the target`() = runTest {
        // given
        val from = database.insertSchedule()
        val to = database.insertSchedule()
        val other = database.insertSchedule()
        val fromTagIds = database.insertTags(from.scheduleId, "a", "b").map { it.tagId }.toSet()
        val otherTagIds = database.insertTags(other.scheduleId, "c").map { it.tagId }.toSet()

        // when
        copyScheduleExtra(fromScheduleId = from.scheduleId, toScheduleId = to.scheduleId)

        // then
        assertThat(database.findTagIds(to.scheduleId), equalTo(fromTagIds))
        assertThat(database.findTagIds(from.scheduleId), equalTo(fromTagIds))
        assertThat(database.findTagIds(other.scheduleId), equalTo(otherTagIds))
    }

    @Test
    fun `Given schedule without tags, When copied, Then no tag is linked to the target`() = runTest {
        // given
        val from = database.insertSchedule()
        val to = database.insertSchedule()

        // when
        copyScheduleExtra(fromScheduleId = from.scheduleId, toScheduleId = to.scheduleId)

        // then
        assertThat(database.findTagIds(to.scheduleId), equalTo(emptySet()))
    }

    @Test
    fun `Given schedule with repeat detail, When copied, Then repeat detail is not copied`() = runTest {
        // given
        val from = database.insertSchedule(isRepeat = true)
        val to = database.insertSchedule()
        database.repeatDetailDAO().insert(
            listOf(
                RepeatDetailEntity(
                    scheduleId = from.scheduleId,
                    propertyCode = REPEAT_SETTING_PROPERTY_WEEKLY,
                    value = "value"
                )
            )
        )

        // when
        copyScheduleExtra(fromScheduleId = from.scheduleId, toScheduleId = to.scheduleId)

        // then
        assertThat(database.repeatDetailDAO().findByScheduleId(to.scheduleId), equalTo(emptyList()))
    }
}
