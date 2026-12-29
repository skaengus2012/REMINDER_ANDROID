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

import com.nlab.reminder.core.component.usermessage.UserMessageFactory
import com.nlab.reminder.core.component.usermessage.getOrThrowMessage
import dagger.Reusable
import javax.inject.Inject

/**
 * The default way to process a [TagEditTask]: it hands over every transition and throws the failure as a user message.
 *
 * Collect [GetTagEditTaskTransitionFlowUseCase] directly when the events need to be handled differently.
 *
 * @author Doohyun
 */
@Reusable
class ProcessTagEditTaskUseCase @Inject constructor(
    private val getTagEditTaskTransitionFlow: GetTagEditTaskTransitionFlowUseCase,
    private val userMessageFactory: UserMessageFactory
) {
    /**
     * @param applyTransition Applies the transition to the state. The rollback of a failed task is also handed over
     * here, before the failure is thrown.
     * @throws com.nlab.reminder.core.component.usermessage.UserMessageException when the task fails.
     */
    suspend operator fun invoke(
        task: TagEditTask,
        applyTransition: suspend (TagEditStepTransition) -> Unit
    ) {
        getTagEditTaskTransitionFlow(task).collect { event ->
            when (event) {
                is TagEditTaskEvent.ApplyTransition -> applyTransition(event.transition)
                is TagEditTaskEvent.Finished -> {
                    event.result.getOrThrowMessage { userMessageFactory.createExceptionSource() }
                }
            }
        }
    }
}
