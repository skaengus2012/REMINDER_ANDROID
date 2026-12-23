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

package com.nlab.reminder.core.component.schedulelist

import com.nlab.reminder.core.data.model.ScheduleContent
import com.nlab.reminder.core.data.repository.SaveBulkTagQuery
import com.nlab.reminder.core.data.repository.SaveScheduleQuery
import com.nlab.reminder.core.data.repository.ScheduleRepository
import com.nlab.reminder.core.data.repository.TagRepository
import com.nlab.reminder.core.kotlin.NonBlankString
import com.nlab.reminder.core.kotlin.collections.toSet
import com.nlab.reminder.core.kotlinx.coroutines.di.qualifiers.coroutine.AppScope
import com.nlab.reminder.core.kotlinx.coroutines.suspendRunCatching
import dagger.Reusable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import javax.inject.Inject

/**
 * Saves an edit of a schedule from a list.
 *
 * The write runs in [coroutineScope], the app's scope, so it finishes even when the caller's scope ends first: a list
 * saves an edit in progress when the screen closes (#961, #963), and the screen's store is cleared in the same pass.
 * It starts undispatched, so writes reach the repository in the order they were asked for.
 *
 * @author Thalys
 */
@Reusable
class EditScheduleListResourceUseCase @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
    private val tagRepository: TagRepository,
    @param:AppScope private val coroutineScope: CoroutineScope,
) {
    suspend operator fun invoke(
        originResource: ScheduleListResource,
        title: NonBlankString,
        note: NonBlankString?,
        tagNames: Set<NonBlankString>,
    ): Result<Unit> {
        if (originResource.title == title
            && originResource.note == note
            && originResource.tags.toSet { it.name } == tagNames
        ) {
            // not changed
            return Result.success(Unit)
        }

        return coroutineScope.async(start = CoroutineStart.UNDISPATCHED) { save(originResource, title, note, tagNames) }
            .await()
    }

    private suspend fun save(
        originResource: ScheduleListResource,
        title: NonBlankString,
        note: NonBlankString?,
        tagNames: Set<NonBlankString>,
    ): Result<Unit> {
        return suspendRunCatching {
            val tagIds = tagRepository.saveBulk(query = SaveBulkTagQuery.Add(tagNames))
                .getOrThrow()
                .toSet { it.id }
            val newContent = ScheduleContent(
                title = title,
                note = note,
                link = originResource.link,
                tagIds = tagIds,
                timing = originResource.timing,
            )
            scheduleRepository
                .save(query = SaveScheduleQuery.Modify(id = originResource.id, content = newContent))
                .getOrThrow()
        }
    }
}