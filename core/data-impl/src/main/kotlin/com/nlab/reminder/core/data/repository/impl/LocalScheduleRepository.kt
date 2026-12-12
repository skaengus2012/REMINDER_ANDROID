/*
 * Copyright (C) 2023 The N's lab Open Source Project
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

import com.nlab.reminder.core.annotation.ExcludeFromGeneratedTestReport
import com.nlab.reminder.core.data.model.Schedule
import com.nlab.reminder.core.data.model.toAggregate
import com.nlab.reminder.core.data.repository.DeleteScheduleQuery
import com.nlab.reminder.core.data.repository.GetScheduleCountQuery
import com.nlab.reminder.core.data.repository.GetScheduleQuery
import com.nlab.reminder.core.data.repository.SaveScheduleQuery
import com.nlab.reminder.core.data.repository.ScheduleRepository
import com.nlab.reminder.core.data.repository.UpdateAllScheduleQuery
import com.nlab.reminder.core.data.repository.fake.FakeScheduleRepositoryDelegate
import com.nlab.reminder.core.kotlin.NonNegativeLong
import com.nlab.reminder.core.kotlin.collections.toSet
import com.nlab.reminder.core.kotlin.tryToNonNegativeLongOrZero
import com.nlab.reminder.core.kotlinx.coroutines.flow.map
import com.nlab.reminder.core.kotlinx.coroutines.suspendRunCatching
import com.nlab.reminder.core.local.database.dao.ScheduleDAO
import com.nlab.reminder.core.local.database.dao.ScheduleCompositeDAO
import com.nlab.reminder.core.local.database.transaction.InsertAndGetScheduleContentAggregateTransaction
import com.nlab.reminder.core.local.database.transaction.UpdateAndGetScheduleContentAggregateTransaction
import com.nlab.reminder.core.local.database.transaction.UpdateScheduleCompletesTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * @author Doohyun
 */
class LocalScheduleRepository(
    private val scheduleDAO: ScheduleDAO,
    private val scheduleCompositeDAO: ScheduleCompositeDAO,
    private val insertAndGetScheduleContentAggregate: InsertAndGetScheduleContentAggregateTransaction,
    private val updateAndGetScheduleContentAggregate: UpdateAndGetScheduleContentAggregateTransaction,
    private val updateScheduleCompletes: UpdateScheduleCompletesTransaction
) : ScheduleRepository {
    override suspend fun save(query: SaveScheduleQuery): Result<Schedule> = suspendRunCatching {
        when (query) {
            is SaveScheduleQuery.Add -> {
                val insertedSnapshot = insertAndGetScheduleContentAggregate(
                    scheduleContentAggregate = query.content.toAggregate()
                )
                Schedule(
                    scheduleEntity = insertedSnapshot.scheduleEntity,
                    scheduleTagListEntities = insertedSnapshot.scheduleTagListEntities,
                    repeatDetailEntities = insertedSnapshot.repeatDetailEntities,
                )
            }

            is SaveScheduleQuery.Modify -> {
                val updatedSnapshot = updateAndGetScheduleContentAggregate(
                    scheduleId = query.id.rawId,
                    scheduleContentAggregate = query.content.toAggregate()
                )
                Schedule(
                    scheduleEntity = updatedSnapshot.scheduleEntity,
                    scheduleTagListEntities = updatedSnapshot.scheduleTagListEntities,
                    repeatDetailEntities = updatedSnapshot.repeatDetailEntities,
                )
            }
        }
    }

    override suspend fun updateAll(query: UpdateAllScheduleQuery): Result<Unit> = suspendRunCatching {
        when (query) {
            is UpdateAllScheduleQuery.Completes -> {
                updateScheduleCompletes(
                    idToCompleteTable = query.idToCompleteTable.mapKeys { (key) -> key.rawId }
                )
            }

            is UpdateAllScheduleQuery.ReorderWithCompletedGroup -> {
                scheduleDAO.updateByCompletedToSortedIdsTable(
                    completedGroupSortedIds = query.completedGroupSortedIds.map { it.rawId },
                    uncompletedGroupSortedIds = query.uncompletedGroupSortedIds.map { it.rawId },
                )
            }

            is UpdateAllScheduleQuery.ReindexVisiblePriorities -> {
                scheduleDAO.reindexVisiblePriorities()
            }
        }
    }

    override suspend fun delete(query: DeleteScheduleQuery): Result<Unit> = suspendRunCatching {
        when (query) {
            is DeleteScheduleQuery.ByComplete -> {
                scheduleDAO.deleteByComplete(query.isComplete)
            }

            is DeleteScheduleQuery.ByIds -> {
                scheduleDAO.deleteByScheduleIds(scheduleIds = query.scheduleIds.toSet { it.rawId })
            }
        }
    }

    override fun getSchedulesAsStream(
        request: GetScheduleQuery
    ): Flow<Set<Schedule>> {
        val compositeFlow = when (request) {
            is GetScheduleQuery.All -> scheduleCompositeDAO.getAsStream()
            is GetScheduleQuery.ByComplete -> {
                scheduleCompositeDAO.findByCompleteAsStream(request.isComplete)
            }
        }

        return compositeFlow.distinctUntilChanged().map { composites ->
            composites.toSet { composite ->
                Schedule(
                    scheduleEntity = composite.scheduleEntity,
                    scheduleTagListEntities = composite.scheduleTagListEntities.toSet(),
                    repeatDetailEntities = composite.repeatDetailEntities.toSet()
                )
            }
        }
    }

    @ExcludeFromGeneratedTestReport
    override fun getScheduleCountAsStream(query: GetScheduleCountQuery): Flow<NonNegativeLong> {
        val rawCountFlow = when (query) {
            is GetScheduleCountQuery.Today -> FakeScheduleRepositoryDelegate.getTodaySchedulesCount()
            is GetScheduleCountQuery.Timetable -> FakeScheduleRepositoryDelegate.getTimetableSchedulesCount()
            is GetScheduleCountQuery.All -> FakeScheduleRepositoryDelegate.getAllSchedulesCount()
        }
        return rawCountFlow.distinctUntilChanged().map(Long::tryToNonNegativeLongOrZero)
    }
}