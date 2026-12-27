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

package com.nlab.reminder.core.component.tag.edit

import com.nlab.reminder.core.component.usermessage.UserMessageException
import com.nlab.reminder.core.component.usermessage.genUserMessageExceptionSource
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class ProcessTagEditTaskUseCaseTest {
    @Test
    fun `Given task with success, When invoke, Then apply transitions in order`() = runTest {
        val current = genAwaitTaskSelectionStep()
        val next = TagEditStep.Processing(current)
        val updated = genDeleteStep()
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.success(updated) }
        )
        val processTagEditTask = ProcessTagEditTaskUseCase(
            getTagEditTaskTransitionFlow = GetTagEditTaskTransitionFlowUseCase(),
            userMessageFactory = mockk()
        )

        val actualTransitions = mutableListOf<TagEditStepTransition>()
        processTagEditTask(task, applyTransition = { actualTransitions += it })

        assertThat(
            actualTransitions,
            equalTo(
                listOf(
                    TagEditStepTransition(previous = current, updated = next),
                    TagEditStepTransition(previous = next, updated = updated)
                )
            )
        )
    }

    @Test
    fun `Given task with failure, When invoke, Then apply rollback and throw user message`() = runTest {
        val current = genDeleteStep()
        val next = TagEditStep.Processing(current)
        val throwable = RuntimeException()
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.failure(throwable) }
        )
        val exceptionSource = genUserMessageExceptionSource()
        val processTagEditTask = ProcessTagEditTaskUseCase(
            getTagEditTaskTransitionFlow = GetTagEditTaskTransitionFlowUseCase(),
            userMessageFactory = mockk { every { createExceptionSource() } returns exceptionSource }
        )

        val actualTransitions = mutableListOf<TagEditStepTransition>()
        val actualException = runCatching {
            processTagEditTask(task, applyTransition = { actualTransitions += it })
        }.exceptionOrNull() as UserMessageException

        assertThat(
            actualTransitions,
            equalTo(
                listOf(
                    TagEditStepTransition(previous = current, updated = next),
                    TagEditStepTransition(previous = next, updated = current)
                )
            )
        )
        assertThat(actualException.origin, sameInstance(throwable))
        assertThat(
            actualException.userMessage,
            equalTo(UserMessageException(exceptionSource, throwable).userMessage)
        )
    }
}
