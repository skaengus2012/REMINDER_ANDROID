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

package com.nlab.reminder.core.local.database.configuration

import com.nlab.reminder.core.kotlin.toNonBlankString
import com.nlab.reminder.core.local.database.dao.ScheduleHeadlineSaveInput
import com.nlab.reminder.core.local.database.entity.ScheduleTagListEntity
import kotlinx.coroutines.flow.first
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
internal class ReminderDatabaseTest {
    private val database = genInMemoryReminderDatabase()

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `Given schedule and tag, When saved, Then they are read back`() = runTest {
        // given
        val tag = database.tagDAO().insertAndGet(name = "tag".toNonBlankString())
        val schedule = database.scheduleDAO().insertAndGet(
            headline = ScheduleHeadlineSaveInput(
                title = "title".toNonBlankString(),
                description = null,
                link = null
            ),
            timing = null
        )
        val scheduleTag = ScheduleTagListEntity(scheduleId = schedule.scheduleId, tagId = tag.tagId)
        database.scheduleTagListDAO().insert(setOf(scheduleTag))

        // when
        val actual = database.scheduleCompositeDAO().getAsStream().first().single()

        // then
        assertThat(actual.scheduleEntity, equalTo(schedule))
        assertThat(actual.scheduleTagListEntities, equalTo(listOf(scheduleTag)))
    }
}
