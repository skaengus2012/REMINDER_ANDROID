/*
 * Copyright (C) 2025 The N's lab Open Source Project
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


package com.nlab.reminder.feature.all.impl

import com.nlab.reminder.core.component.schedulelist.EditScheduleListResourceUseCase
import com.nlab.reminder.core.component.schedulelist.genScheduleListResource
import com.nlab.reminder.core.component.schedulelist.genUserScheduleListResource
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleEdit
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.kotlin.toNonBlankString
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * @author Thalys
 */
class AllScheduleEditTest {
    @Test
    fun `Given the edited schedule is shown, When launched, Then the use case saves it from its resource`() = runTest {
        val resource = genScheduleListResource(id = ScheduleId(1))
        val edit = genSimpleEdit(id = ScheduleId(1))
        val useCase = genEditUseCase()

        backgroundScope.launchScheduleEdit(
            scheduleResources = listOf(
                genUserScheduleListResource(schedule = genScheduleListResource(id = ScheduleId(2))),
                genUserScheduleListResource(schedule = resource)
            ),
            edit = edit,
            editScheduleListResource = useCase
        )

        coVerify(exactly = 1) {
            useCase.invoke(
                originResource = resource,
                title = edit.title,
                note = edit.note,
                tagNames = edit.tagNames
            )
        }
    }

    @Test
    fun `Given a cancelled scope, When launched, Then the use case is still called before it returns`() = runTest {
        val resource = genScheduleListResource(id = ScheduleId(1))
        val useCase = genEditUseCase()
        val cancelledScope = CoroutineScope(Job().apply { cancel() })

        cancelledScope.launchScheduleEdit(
            scheduleResources = listOf(genUserScheduleListResource(schedule = resource)),
            edit = genSimpleEdit(id = ScheduleId(1)),
            editScheduleListResource = useCase
        )

        coVerify(exactly = 1) { useCase.invoke(originResource = resource, title = any(), note = any(), tagNames = any()) }
    }

    @Test
    fun `Given the edited schedule is not shown, When launched, Then nothing is saved`() = runTest {
        val useCase = genEditUseCase()

        backgroundScope.launchScheduleEdit(
            scheduleResources = listOf(
                genUserScheduleListResource(schedule = genScheduleListResource(id = ScheduleId(2)))
            ),
            edit = genSimpleEdit(id = ScheduleId(1)),
            editScheduleListResource = useCase
        )

        coVerify(exactly = 0) { useCase.invoke(any(), any(), any(), any()) }
    }
}

private fun genEditUseCase(): EditScheduleListResourceUseCase {
    val useCase = mockk<EditScheduleListResourceUseCase>()
    coEvery { useCase.invoke(any(), any(), any(), any()) } returns Result.success(Unit)
    return useCase
}

private fun genSimpleEdit(id: ScheduleId): SimpleEdit = SimpleEdit(
    id = id,
    title = "title".toNonBlankString(),
    note = "note".toNonBlankString(),
    tagNames = setOf("tag".toNonBlankString())
)
