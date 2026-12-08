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
import com.nlab.reminder.core.local.database.dao.ScheduleTagListDAO
import com.nlab.reminder.core.local.database.entity.REPEAT_DAILY
import com.nlab.reminder.core.local.database.entity.REPEAT_SETTING_PROPERTY_WEEKLY
import com.nlab.reminder.core.local.database.entity.RepeatDetailEntity
import com.nlab.reminder.core.local.database.entity.ScheduleEntity
import com.nlab.reminder.core.local.database.util.TransactionScope
import io.mockk.coEvery
import io.mockk.mockk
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
internal class UpdateScheduleCompletesTransactionTest {
    private val database = genInMemoryReminderDatabase()

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `Given non repeating schedule, When completed, Then it is updated in place`() = runTest {
        // given
        val schedule = database.insertSchedule()
        val tagIds = database.insertTags(schedule.scheduleId, "a", "b").map { it.tagId }.toSet()
        val completionBacklog = database.scheduleCompletionBacklogDAO()
            .insertAndGet(scheduleId = schedule.scheduleId, targetCompleted = true)
        database.scheduleDeletionBacklogDAO().insertAll(setOf(schedule.scheduleId))
        val deletionBacklogs = database.scheduleDeletionBacklogDAO().getAll()

        // when
        genTransaction()(mapOf(schedule.scheduleId to true))

        // then
        assertThat(getAllSchedules(), equalTo(listOf(schedule.copy(isComplete = true, visiblePriority = 0))))
        assertThat(database.findTagIds(schedule.scheduleId), equalTo(tagIds))
        assertThat(database.scheduleCompletionBacklogDAO().getAll(), equalTo(listOf(completionBacklog)))
        assertThat(database.scheduleDeletionBacklogDAO().getAll(), equalTo(deletionBacklogs))
    }

    @Test
    fun `Given repeating schedule, When completed, Then a completion copy is inserted`() = runTest {
        // given
        val schedule = database.insertSchedule(isRepeat = true)
        val tagIds = database.insertTags(schedule.scheduleId, "a", "b").map { it.tagId }.toSet()
        database.repeatDetailDAO().insert(
            listOf(
                RepeatDetailEntity(
                    scheduleId = schedule.scheduleId,
                    propertyCode = REPEAT_SETTING_PROPERTY_WEEKLY,
                    value = "value"
                )
            )
        )
        val repeatDetails = database.repeatDetailDAO().findByScheduleId(schedule.scheduleId)
        val completionBacklog = database.scheduleCompletionBacklogDAO()
            .insertAndGet(scheduleId = schedule.scheduleId, targetCompleted = true)
        database.scheduleDeletionBacklogDAO().insertAll(setOf(schedule.scheduleId))
        val deletionBacklogs = database.scheduleDeletionBacklogDAO().getAll()

        // when
        genTransaction()(mapOf(schedule.scheduleId to true))

        // then
        val (originals, copies) = getAllSchedules().partition { it.scheduleId == schedule.scheduleId }
        val copy = copies.single()
        assertThat(originals, equalTo(listOf(schedule)))
        assertThat(
            copy,
            equalTo(
                schedule.copy(
                    scheduleId = copy.scheduleId,
                    isComplete = true,
                    visiblePriority = 0,
                    repeatType = null,
                    repeatInterval = null
                )
            )
        )
        assertThat(database.findTagIds(schedule.scheduleId), equalTo(tagIds))
        assertThat(database.findTagIds(copy.scheduleId), equalTo(tagIds))
        assertThat(database.repeatDetailDAO().findByScheduleId(schedule.scheduleId), equalTo(repeatDetails))
        assertThat(database.repeatDetailDAO().findByScheduleId(copy.scheduleId), equalTo(emptyList()))
        assertThat(database.scheduleCompletionBacklogDAO().getAll(), equalTo(listOf(completionBacklog)))
        assertThat(database.scheduleDeletionBacklogDAO().getAll(), equalTo(deletionBacklogs))
    }

    @Test
    fun `Given repeating schedules with different tags, When completed, Then each copy gets only the tags of its original`() = runTest {
        // given
        val first = database.insertSchedule(title = "first", isRepeat = true)
        val second = database.insertSchedule(title = "second", isRepeat = true)
        val noTag = database.insertSchedule(title = "noTag", isRepeat = true)
        val other = database.insertSchedule(title = "other")
        val firstTagIds = database.insertTags(first.scheduleId, "a", "b").map { it.tagId }.toSet()
        val secondTagIds = database.insertTags(second.scheduleId, "c").map { it.tagId }.toSet()
        val otherTagIds = database.insertTags(other.scheduleId, "d").map { it.tagId }.toSet()

        // when
        genTransaction()(
            mapOf(
                first.scheduleId to true,
                second.scheduleId to true,
                noTag.scheduleId to true
            )
        )

        // then
        val copyIdTable = getAllSchedules()
            .filter { it.isComplete }
            .associate { it.title to it.scheduleId }
        assertThat(database.findTagIds(copyIdTable.getValue(first.title)), equalTo(firstTagIds))
        assertThat(database.findTagIds(copyIdTable.getValue(second.title)), equalTo(secondTagIds))
        assertThat(database.findTagIds(copyIdTable.getValue(noTag.title)), equalTo(emptySet()))
        assertThat(database.findTagIds(first.scheduleId), equalTo(firstTagIds))
        assertThat(database.findTagIds(second.scheduleId), equalTo(secondTagIds))
        assertThat(database.findTagIds(other.scheduleId), equalTo(otherTagIds))
    }

    @Test
    fun `Given same completion or unknown id, When updated, Then nothing changes`() = runTest {
        // given
        val schedule = database.insertSchedule()
        val repeatSchedule = database.insertSchedule(isRepeat = true)
        val unknownId = repeatSchedule.scheduleId + 1

        // when
        genTransaction()(
            mapOf(
                schedule.scheduleId to false,
                repeatSchedule.scheduleId to false,
                unknownId to true
            )
        )

        // then
        assertThat(getAllSchedules(), equalTo(listOf(schedule, repeatSchedule)))
    }

    @Test
    fun `Given mixed directions, When updated, Then they are placed at the end of the target group in order`() = runTest {
        // given
        val a = insertEntity(title = "a", visiblePriority = 0, isComplete = false)
        val b = insertEntity(title = "b", visiblePriority = 1, isComplete = false, isRepeat = true)
        val c = insertEntity(title = "c", visiblePriority = 2, isComplete = false)
        val d = insertEntity(title = "d", visiblePriority = 3, isComplete = true)
        val e = insertEntity(title = "e", visiblePriority = 7, isComplete = true)
        val f = insertEntity(title = "f", visiblePriority = 9, isComplete = true, isRepeat = true)

        // when
        genTransaction()(
            linkedMapOf(
                f.scheduleId to false,
                b.scheduleId to true,
                e.scheduleId to false,
                a.scheduleId to true
            )
        )

        // then
        val actual = getAllSchedules()
            .map { Triple(it.title, it.isComplete, it.visiblePriority) }
            .toSet()
        assertThat(
            actual,
            equalTo(
                setOf(
                    Triple(a.title, true, 10L),
                    Triple(b.title, false, 1L), // original of the repeating schedule
                    Triple(b.title, true, 11L), // completion copy
                    Triple(c.title, false, 2L),
                    Triple(d.title, true, 3L),
                    Triple(e.title, false, 3L),
                    Triple(f.title, true, 9L), // original of the repeating schedule
                    Triple(f.title, false, 4L) // completion copy
                )
            )
        )
    }

    @Test
    fun `Given failure on copying tags, When updated, Then all changes are rolled back`() = runTest {
        // given
        val schedule = database.insertSchedule()
        val repeatSchedule = database.insertSchedule(isRepeat = true)
        val failure = IllegalStateException()
        val scheduleTagListDAO: ScheduleTagListDAO = mockk {
            coEvery { findByScheduleIds(any()) } throws failure
        }

        // when
        val result = runCatching {
            genTransaction(scheduleTagListDAO)(
                mapOf(schedule.scheduleId to true, repeatSchedule.scheduleId to true)
            )
        }

        // then
        assertThat(result.exceptionOrNull()?.javaClass, equalTo(failure.javaClass))
        assertThat(getAllSchedules(), equalTo(listOf(schedule, repeatSchedule)))
    }

    private fun genTransaction(
        scheduleTagListDAO: ScheduleTagListDAO = database.scheduleTagListDAO()
    ) = UpdateScheduleCompletesTransaction(
        transactionScope = TransactionScope(database),
        scheduleDAO = database.scheduleDAO(),
        scheduleTagListDAO = scheduleTagListDAO
    )

    private suspend fun insertEntity(
        title: String,
        visiblePriority: Long,
        isComplete: Boolean,
        isRepeat: Boolean = false
    ): ScheduleEntity {
        val entity = ScheduleEntity(
            title = title,
            visiblePriority = visiblePriority,
            isComplete = isComplete,
            triggerAt = null,
            isTriggerAtDateOnly = null,
            repeatType = if (isRepeat) REPEAT_DAILY else null,
            repeatInterval = if (isRepeat) 1 else null
        )
        return entity.copy(scheduleId = database.scheduleDAO().insert(entity))
    }

    private suspend fun getAllSchedules(): List<ScheduleEntity> = database.scheduleCompositeDAO()
        .getAsStream()
        .first()
        .map { it.scheduleEntity }
        .sortedBy { it.scheduleId }
}
