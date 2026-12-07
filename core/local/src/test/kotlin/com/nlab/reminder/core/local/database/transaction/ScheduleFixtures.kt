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

import com.nlab.reminder.core.kotlin.toNonBlankString
import com.nlab.reminder.core.kotlin.toPositiveInt
import com.nlab.reminder.core.local.database.configuration.ReminderDatabase
import com.nlab.reminder.core.local.database.dao.ScheduleHeadlineSaveInput
import com.nlab.reminder.core.local.database.dao.ScheduleRepeatSaveInput
import com.nlab.reminder.core.local.database.dao.ScheduleTimingSaveInput
import com.nlab.reminder.core.local.database.entity.REPEAT_DAILY
import com.nlab.reminder.core.local.database.entity.ScheduleEntity
import com.nlab.reminder.core.local.database.entity.ScheduleTagListEntity
import com.nlab.reminder.core.local.database.entity.TagEntity
import kotlinx.coroutines.flow.first
import kotlin.time.Instant

/**
 * @author Doohyun
 */
internal suspend fun ReminderDatabase.insertSchedule(
    title: String = "title",
    isRepeat: Boolean = false
): ScheduleEntity = scheduleDAO().insertAndGet(
    headline = ScheduleHeadlineSaveInput(
        title = title.toNonBlankString(),
        description = "description".toNonBlankString(),
        link = "link".toNonBlankString()
    ),
    timing = ScheduleTimingSaveInput(
        triggerAt = Instant.fromEpochMilliseconds(0),
        isTriggerAtDateOnly = false,
        repeatInput = if (isRepeat) {
            ScheduleRepeatSaveInput(type = REPEAT_DAILY, interval = 1.toPositiveInt())
        } else {
            null
        }
    )
)

internal suspend fun ReminderDatabase.insertTags(scheduleId: Long, vararg names: String): List<TagEntity> {
    val tags = tagDAO().insertAndGet(names = names.map { it.toNonBlankString() }.toSet())
    scheduleTagListDAO().insert(tags.map { ScheduleTagListEntity(scheduleId, it.tagId) }.toSet())
    return tags
}

internal suspend fun ReminderDatabase.findTagIds(scheduleId: Long): Set<Long> = scheduleTagListDAO()
    .findByScheduleIdsAsStream(setOf(scheduleId))
    .first()
    .map { it.tagId }
    .toSet()
