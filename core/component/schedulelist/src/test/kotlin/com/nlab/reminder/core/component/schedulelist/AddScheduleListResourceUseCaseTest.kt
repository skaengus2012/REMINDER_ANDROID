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
import com.nlab.reminder.core.data.model.genSchedule
import com.nlab.reminder.core.data.repository.SaveScheduleQuery
import com.nlab.reminder.core.data.repository.ScheduleRepository
import com.nlab.reminder.core.kotlin.toNonBlankString
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class AddScheduleListResourceUseCaseTest {
    @Test
    fun `Given a title and a note, when invoked, then a schedule with them is added`() = runTest {
        val query = slot<SaveScheduleQuery.Add>()
        val useCase = genAddScheduleListResourceUseCase(
            scheduleRepository = mockk { coEvery { save(capture(query)) } returns Result.success(genSchedule()) }
        )

        val result = useCase.invoke(title = " title ".toNonBlankString(), note = " note ")

        assertThat(result.isSuccess, equalTo(true))
        assertThat(
            query.captured.content,
            equalTo(
                ScheduleContent(
                    title = " title ".toNonBlankString(),
                    note = " note ".toNonBlankString(),
                    link = null,
                    tagIds = emptySet(),
                    timing = null
                )
            )
        )
    }

    @Test
    fun `Given a blank note, when invoked, then the schedule has no note`() = runTest {
        val query = slot<SaveScheduleQuery.Add>()
        val useCase = genAddScheduleListResourceUseCase(
            scheduleRepository = mockk { coEvery { save(capture(query)) } returns Result.success(genSchedule()) }
        )

        useCase.invoke(title = "title".toNonBlankString(), note = " ")

        assertThat(query.captured.content.note, equalTo(null))
    }

    @Test
    fun `Given the repository fails, when invoked, then the failure is returned`() = runTest {
        val expectedException = RuntimeException()
        val useCase = genAddScheduleListResourceUseCase(
            scheduleRepository = mockk { coEvery { save(any()) } returns Result.failure(expectedException) }
        )

        val result = useCase.invoke(title = "title".toNonBlankString(), note = "")

        assertThat(result.exceptionOrNull(), sameInstance(expectedException))
    }

    @Test
    fun `Given the caller is cancelled while adding, when the add goes on, then it still completes`() = runTest {
        var added = false
        val useCase = genAddScheduleListResourceUseCase(
            scheduleRepository = mockk {
                coEvery { save(any()) } coAnswers {
                    delay(100)
                    added = true
                    Result.success(genSchedule())
                }
            },
            coroutineScope = backgroundScope
        )
        val caller = launch { useCase.invoke(title = "title".toNonBlankString(), note = "") }
        runCurrent()

        caller.cancel()
        advanceTimeBy(100)
        runCurrent()

        assertThat(added, equalTo(true))
    }
}

private fun genAddScheduleListResourceUseCase(
    scheduleRepository: ScheduleRepository,
    coroutineScope: CoroutineScope = CoroutineScope(Job()),
) = AddScheduleListResourceUseCase(scheduleRepository = scheduleRepository, coroutineScope = coroutineScope)
