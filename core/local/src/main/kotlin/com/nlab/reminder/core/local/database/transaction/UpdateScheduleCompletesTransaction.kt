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

import com.nlab.reminder.core.kotlin.collections.toSet
import com.nlab.reminder.core.local.database.dao.ScheduleDAO
import com.nlab.reminder.core.local.database.dao.ScheduleTagListDAO
import com.nlab.reminder.core.local.database.entity.EMPTY_GENERATED_ID
import com.nlab.reminder.core.local.database.entity.ScheduleEntity
import com.nlab.reminder.core.local.database.entity.ScheduleTagListEntity
import com.nlab.reminder.core.local.database.util.TransactionScope
import dagger.Reusable
import javax.inject.Inject

/**
 * @author Doohyun
 */
@Reusable
class UpdateScheduleCompletesTransaction @Inject internal constructor(
    private val transactionScope: TransactionScope,
    private val scheduleDAO: ScheduleDAO,
    private val scheduleTagListDAO: ScheduleTagListDAO,
) {
    suspend operator fun invoke(idToCompleteTable: Map<Long, Boolean>) {
        transactionScope.runIn { updateCompletes(idToCompleteTable) }
    }

    private suspend fun updateCompletes(idToCompleteTable: Map<Long, Boolean>) {
        val originToCopyIdTable = mutableMapOf<Long, Long>()
        scheduleDAO.findByIds(scheduleIds = idToCompleteTable.keys)
            .filter { it.isComplete != idToCompleteTable.getValue(it.scheduleId) }
            .groupBy { it.isComplete }
            .forEach { (isComplete, entities) ->
                val targetComplete = isComplete.not()
                val maxVisiblePriority = scheduleDAO.findMaxVisiblePriorityByComplete(targetComplete) ?: -1
                entities.sortedBy { it.visiblePriority }.forEachIndexed { index, entity ->
                    val visiblePriority = maxVisiblePriority + index + 1
                    if (entity.repeatType == null) {
                        completeNonRepeating(entity, targetComplete, visiblePriority)
                    } else {
                        originToCopyIdTable[entity.scheduleId] =
                            insertCompletionCopy(entity, targetComplete, visiblePriority)
                    }
                }
            }
        copyTags(originToCopyIdTable)
    }

    // Updated in place because the id is the identity of a schedule.
    // Switching to remove -> insert also requires re-pointing backlogs to the new id
    // and handling stale schedule ids in the workers.
    private suspend fun completeNonRepeating(
        entity: ScheduleEntity,
        isComplete: Boolean,
        visiblePriority: Long
    ) {
        scheduleDAO.update(entity.copy(isComplete = isComplete, visiblePriority = visiblePriority))
    }

    private suspend fun insertCompletionCopy(
        entity: ScheduleEntity,
        isComplete: Boolean,
        visiblePriority: Long
    ): Long = scheduleDAO.insert(
        entity.copy(
            scheduleId = EMPTY_GENERATED_ID,
            isComplete = isComplete,
            visiblePriority = visiblePriority,
            repeatType = null,
            repeatInterval = null
        )
    )

    // Repeat details are not copied because the completion copy does not repeat.
    private suspend fun copyTags(originToCopyIdTable: Map<Long, Long>) {
        val copyTagEntities = scheduleTagListDAO.findByScheduleIds(originToCopyIdTable.keys).toSet {
            ScheduleTagListEntity(scheduleId = originToCopyIdTable.getValue(it.scheduleId), tagId = it.tagId)
        }
        if (copyTagEntities.isEmpty()) return
        scheduleTagListDAO.insert(copyTagEntities)
    }
}
