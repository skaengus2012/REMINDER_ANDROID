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
import com.nlab.reminder.core.data.repository.SaveScheduleQuery
import com.nlab.reminder.core.data.repository.ScheduleRepository
import com.nlab.reminder.core.kotlin.NonBlankString
import com.nlab.reminder.core.kotlin.tryToNonBlankStringOrNull
import com.nlab.reminder.core.kotlinx.coroutines.di.qualifiers.coroutine.AppScope
import dagger.Reusable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import javax.inject.Inject

/**
 * Adds a schedule from a list's form (the View's and the Compose list's `SimpleAdd`): the title, and the note when it
 * is not blank.
 *
 * The write runs in [coroutineScope], the app's scope, so it finishes even when the caller's scope ends first: the
 * Compose list adds a form's plan when the screen closes while the form is edited (#963), and the screen's store is
 * cleared in the same pass. It starts undispatched, so adds reach the repository in the order they were asked for.
 *
 * @author Thalys
 */
@Reusable
class AddScheduleListResourceUseCase @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
    @param:AppScope private val coroutineScope: CoroutineScope,
) {
    suspend operator fun invoke(title: NonBlankString, note: String): Result<Unit> =
        coroutineScope.async(start = CoroutineStart.UNDISPATCHED) {
            scheduleRepository
                .save(
                    query = SaveScheduleQuery.Add(
                        content = ScheduleContent(
                            title = title,
                            note = note.tryToNonBlankStringOrNull(),
                            link = null,
                            tagIds = emptySet(),
                            timing = null
                        )
                    )
                )
                .map { }
        }.await()
}
