/*
 * Copyright (C) 2024 The N's lab Open Source Project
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

package com.nlab.reminder.core.data.repository.impl

import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.genSchedule
import com.nlab.reminder.core.data.model.genScheduleAndEntities
import com.nlab.reminder.core.data.model.genScheduleAndEntity
import com.nlab.reminder.core.data.model.genScheduleContent
import com.nlab.reminder.core.data.model.toAggregate
import com.nlab.reminder.core.data.repository.DeleteScheduleQuery
import com.nlab.reminder.core.data.repository.GetScheduleQuery
import com.nlab.reminder.core.data.repository.SaveScheduleQuery
import com.nlab.reminder.core.data.repository.UpdateAllScheduleQuery
import com.nlab.reminder.core.kotlin.toNonNegativeLong
import com.nlab.reminder.core.local.database.dao.ScheduleDAO
import com.nlab.reminder.core.local.database.dao.ScheduleCompositeDAO
import com.nlab.reminder.core.local.database.entity.ScheduleCompositeEntity
import com.nlab.reminder.core.local.database.transaction.InsertAndGetScheduleContentAggregateTransaction
import com.nlab.reminder.core.local.database.transaction.ScheduleContentAggregateSavedSnapshot
import com.nlab.reminder.core.local.database.transaction.UpdateAndGetScheduleContentAggregateTransaction
import com.nlab.reminder.core.local.database.transaction.UpdateScheduleCompletesTransaction
import com.nlab.testkit.faker.genBoolean
import com.nlab.testkit.faker.genInt
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
internal class LocalScheduleRepositoryTest {
    @Test
    fun `Given schedule and tagIds, When save is called, Then it should insert and return the schedule`() = runTest {
        // given
        val (schedule, entity) = genScheduleAndEntities(count = 1).first()
        val aggregate = schedule.content.toAggregate()
        val insertAndGetScheduleWithExtra: InsertAndGetScheduleContentAggregateTransaction = mockk {
            coEvery { invoke(scheduleContentAggregate = aggregate) } returns ScheduleContentAggregateSavedSnapshot(
                scheduleEntity = entity.scheduleEntity,
                scheduleTagListEntities = entity.scheduleTagListEntities.toSet(),
                repeatDetailEntities = entity.repeatDetailEntities.toSet()
            )
        }
        val repository = genLocalScheduleRepository(
            insertAndGetScheduleContentAggregate = insertAndGetScheduleWithExtra
        )

        // when
        val actual = repository.save(query = SaveScheduleQuery.Add(schedule.content))

        // then
        coVerify(exactly = 1) {
            insertAndGetScheduleWithExtra(aggregate)
        }
        assertThat(actual.getOrThrow(), equalTo(schedule))
    }

    @Test
    fun `Given schedule and tagIds, When modify is called, Then it should update and return the schedule`() = runTest {
        // given
        val (schedule, entity) = genScheduleAndEntities(count = 1).first()
        val rawScheduleId = schedule.id.rawId
        val aggregate = schedule.content.toAggregate()
        val updateAndGetScheduleWithExtra: UpdateAndGetScheduleContentAggregateTransaction = mockk {
            coEvery {
                invoke(
                    scheduleId = rawScheduleId,
                    scheduleContentAggregate = aggregate
                )
            } returns ScheduleContentAggregateSavedSnapshot(
                scheduleEntity = entity.scheduleEntity,
                scheduleTagListEntities = entity.scheduleTagListEntities.toSet(),
                repeatDetailEntities = entity.repeatDetailEntities.toSet()
            )
        }
        val repository = genLocalScheduleRepository(
            updateAndGetScheduleContentAggregate = updateAndGetScheduleWithExtra
        )

        // when
        val actual = repository.save(query = SaveScheduleQuery.Modify(schedule.id, schedule.content))

        // then
        coVerify(exactly = 1) {
            updateAndGetScheduleWithExtra(rawScheduleId, aggregate)
        }
        assertThat(actual.getOrThrow(), equalTo(schedule))
    }

    @Test
    fun `Given id-complete, When update completes, Then transaction is called and return success`() = runTest {
        // given
        val sampleSize = genInt(min = 5, max = 10)
        val ids = List(sampleSize) { ScheduleId(it.toLong()) }
        val completes = List(sampleSize) { genBoolean() }
        val idToComplete = ids.zip(completes).toMap()
        val updateScheduleCompletes: UpdateScheduleCompletesTransaction = mockk(relaxed = true)
        val repository = genLocalScheduleRepository(updateScheduleCompletes = updateScheduleCompletes)

        // when
        val result = repository.updateAll(UpdateAllScheduleQuery.Completes(idToComplete))

        // then
        coVerify(exactly = 1) {
            updateScheduleCompletes(
                idToCompleteTable = ids.map { it.rawId }.zip(completes).toMap()
            )
        }
        assertThat(result.isSuccess, equalTo(true))
    }

    @Test
    fun `Given schedule order, When reordering with completed group, Then dao updates successfully`() = runTest {
        // given
        val completedRandomRawIds = (1..genInt(min = 5, max = 10)).map { it.toLong() }.shuffled()
        val uncompletedRandomRawIds = (1..genInt(min = 5, max = 10)).map { it.toLong() }.shuffled()
        val scheduleDAO: ScheduleDAO = mockk(relaxed = true)
        val repository = genLocalScheduleRepository(scheduleDAO = scheduleDAO)

        // when
        val result = repository.updateAll(
            query = UpdateAllScheduleQuery.ReorderWithCompletedGroup(
                completedGroupSortedIds = completedRandomRawIds.map { ScheduleId(it) },
                uncompletedGroupSortedIds = uncompletedRandomRawIds.map { ScheduleId(it) }
            )
        )

        // then
        coVerify(exactly = 1) {
            scheduleDAO.updateByCompletedToSortedIdsTable(
                completedGroupSortedIds = completedRandomRawIds,
                uncompletedGroupSortedIds = uncompletedRandomRawIds
            )
        }
        assertThat(result.isSuccess, equalTo(true))
    }

    @Test
    fun `When reindex visible priorities, Then dao called reindexVisiblePriorities and return success`() = runTest {
        // given
        val scheduleDAO: ScheduleDAO = mockk(relaxed = true)
        val repository = genLocalScheduleRepository(scheduleDAO = scheduleDAO)

        // when
        val result = repository.updateAll(UpdateAllScheduleQuery.ReindexVisiblePriorities)

        // then
        coVerify(exactly = 1) {
            scheduleDAO.reindexVisiblePriorities()
        }
        assertThat(result.isSuccess, equalTo(true))
    }

    @Test
    fun `Given complete flag, When delete by complete, Then dao deletes by completion and return success`() = runTest {
        // given
        val isComplete = genBoolean()
        val scheduleDAO: ScheduleDAO = mockk(relaxed = true)
        val repository = genLocalScheduleRepository(scheduleDAO = scheduleDAO)

        // when
        val result = repository.delete(DeleteScheduleQuery.ByComplete(isComplete))

        // then
        coVerify(exactly = 1) {
            scheduleDAO.deleteByComplete(isComplete)
        }
        assertThat(result.isSuccess, equalTo(true))
    }

    @Test
    fun `Given scheduleIds, When delete by ids, Then dao deletes by scheduleIds and return success`() = runTest {
        // given
        val ids = List(genInt(min = 2, max = 5)) { ScheduleId(it.toLong()) }
        val scheduleDAO: ScheduleDAO = mockk(relaxed = true)
        val repository = genLocalScheduleRepository(scheduleDAO = scheduleDAO)

        // when
        val result = repository.delete(DeleteScheduleQuery.ByIds(ids.toSet()))

        // then
        coVerify(exactly = 1) {
            scheduleDAO.deleteByScheduleIds(scheduleIds = ids.map { it.rawId }.toSet())
        }
        assertThat(result.isSuccess, equalTo(true))
    }

    @Test
    fun `Given all query, When collect schedules, Then return schedules from dao`() = runTest {
        // given
        val (schedule, entity) = genScheduleAndEntity()
        val query = GetScheduleQuery.All
        val dbComposite = ScheduleCompositeEntity(
            scheduleEntity = entity.scheduleEntity,
            scheduleTagListEntities = entity.scheduleTagListEntities.toList(),
            repeatDetailEntities = entity.repeatDetailEntities.toList()
        )

        // when
        val repository = genLocalScheduleRepository(
            scheduleCompositeDAO = mockk {
                every { getAsStream() } returns flowOf(listOf(dbComposite))
            }
        )
        val result = repository
            .getSchedulesAsStream(query)
            .first()

        // then
        assertThat(result, equalTo(setOf(schedule)))
    }

    @Test
    fun `Given all query, When collect schedules, Then return schedules with no tags from dao`() = runTest {
        // given
        val (schedule, entity) = genScheduleAndEntity(
            schedule = genSchedule(
                content = genScheduleContent(tagIds = emptySet())
            )
        )
        val query = GetScheduleQuery.All
        val dbComposite = ScheduleCompositeEntity(
            scheduleEntity = entity.scheduleEntity,
            scheduleTagListEntities = emptyList(),
            repeatDetailEntities = entity.repeatDetailEntities.toList()
        )

        // when
        val repository = genLocalScheduleRepository(
            scheduleCompositeDAO = mockk {
                every { getAsStream() } returns flowOf(listOf(dbComposite))
            }
        )
        val result = repository
            .getSchedulesAsStream(query)
            .first()

        // then
        assertThat(
            result.first().content.tagIds.isEmpty(),
            equalTo(true)
        )
    }

    @Test
    fun `Given completion status, When collect schedules, Then return schedules from dao`() = runTest {
        // given
        val (schedule, entity) = genScheduleAndEntity()
        val dbComposite = ScheduleCompositeEntity(
            scheduleEntity = entity.scheduleEntity,
            scheduleTagListEntities = entity.scheduleTagListEntities.toList(),
            repeatDetailEntities = entity.repeatDetailEntities.toList()
        )
        val repository = genLocalScheduleRepository(
            scheduleCompositeDAO = mockk {
                every {
                    findByCompleteAsStream(isComplete = schedule.isComplete)
                } returns flowOf(listOf(dbComposite))
            }
        )

        // when
        val result = repository
            .getSchedulesAsStream(GetScheduleQuery.ByComplete(isComplete = schedule.isComplete))
            .first()

        // then
        assertThat(result, equalTo(setOf(schedule)))
    }
}

private fun genLocalScheduleRepository(
    scheduleDAO: ScheduleDAO = mockk(),
    scheduleCompositeDAO: ScheduleCompositeDAO = mockk(),
    insertAndGetScheduleContentAggregate:
        InsertAndGetScheduleContentAggregateTransaction = mockk(),
    updateAndGetScheduleContentAggregate:
        UpdateAndGetScheduleContentAggregateTransaction = mockk(),
    updateScheduleCompletes: UpdateScheduleCompletesTransaction = mockk()
) = LocalScheduleRepository(
    scheduleDAO = scheduleDAO,
    scheduleCompositeDAO = scheduleCompositeDAO,
    insertAndGetScheduleContentAggregate = insertAndGetScheduleContentAggregate,
    updateAndGetScheduleContentAggregate = updateAndGetScheduleContentAggregate,
    updateScheduleCompletes = updateScheduleCompletes
)