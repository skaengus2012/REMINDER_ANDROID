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

package com.nlab.reminder.feature.all.impl

import com.nlab.reminder.core.component.schedulelist.AddScheduleListResourceUseCase
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleAdd
import com.nlab.reminder.core.kotlin.toNonBlankString
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * @author Thalys
 */
class AllScheduleAddTest {
    @Test
    fun `When launched, Then the use case adds the form's title and note`() = runTest {
        val add = genSimpleAdd()
        val useCase = genAddUseCase()

        backgroundScope.launchScheduleAdd(add = add, addScheduleListResource = useCase)

        coVerify(exactly = 1) { useCase.invoke(title = add.title, note = add.note) }
    }

    @Test
    fun `Given a cancelled scope, When launched, Then the use case is still called before it returns`() = runTest {
        val useCase = genAddUseCase()
        val cancelledScope = CoroutineScope(Job().apply { cancel() })

        cancelledScope.launchScheduleAdd(add = genSimpleAdd(), addScheduleListResource = useCase)

        coVerify(exactly = 1) { useCase.invoke(title = any(), note = any()) }
    }

    @Test
    fun `Given the add never ends, When launched, Then the use case is called before it returns`() = runTest {
        val useCase = mockk<AddScheduleListResourceUseCase>().also { mock ->
            coEvery { mock.invoke(title = any(), note = any()) } coAnswers { awaitCancellation() }
        }

        backgroundScope.launchScheduleAdd(add = genSimpleAdd(), addScheduleListResource = useCase)

        coVerify(exactly = 1) { useCase.invoke(title = any(), note = any()) }
    }
}

private fun genAddUseCase(): AddScheduleListResourceUseCase =
    mockk<AddScheduleListResourceUseCase>().also { useCase ->
        coEvery { useCase.invoke(title = any(), note = any()) } returns Result.success(Unit)
    }

private fun genSimpleAdd(): SimpleAdd = SimpleAdd(headerKey = null, title = "title".toNonBlankString(), note = "note")
