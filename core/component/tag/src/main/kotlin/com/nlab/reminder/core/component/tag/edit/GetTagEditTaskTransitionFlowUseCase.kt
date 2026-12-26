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

package com.nlab.reminder.core.component.tag.edit

import dagger.Reusable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/**
 * Converts a [TagEditTask] into a flow of [TagEditTaskEvent].
 *
 * The returned flow emits events as they occur:
 * - If the current and next states differ, emits [TagEditTaskEvent.ApplyTransition] from `current` to `next`.
 * - Then performs the processing via [TagEditTask.processAndGet], and:
 *    - If it succeeds, emits another [TagEditTaskEvent.ApplyTransition] when the resulting state is different from
 *      `next`, and then [TagEditTaskEvent.Finished.Success].
 *    - If it fails, emits [TagEditTaskEvent.ApplyTransition] containing the rollback transition from `next` back to
 *      `current` (only if they differ), and then [TagEditTaskEvent.Finished.Failure] containing the exception.
 *      The state to go back to is decided by [rollback] of `current`.
 *      The rollback comes first so that collectors which stop on failure still restore the state.
 *
 * Nothing is executed on invocation; the task is processed only when the returned flow is collected.
 *
 * @author Doohyun
 */
@Reusable
class GetTagEditTaskTransitionFlowUseCase @Inject constructor() {
    /**
     * @return A cold flow that emits up to two [TagEditTaskEvent.ApplyTransition] and
     * ends with one [TagEditTaskEvent.Finished].
     */
    operator fun invoke(task: TagEditTask): Flow<TagEditTaskEvent> = flow {
        val current = task.current
        val next = task.next
        if (current != next) {
            emit(TagEditTaskEvent.ApplyTransition(TagEditStateTransition(current, next)))
        }
        task.processAndGet()
            .onSuccess { updated ->
                if (updated != next) {
                    emit(TagEditTaskEvent.ApplyTransition(TagEditStateTransition(next, updated)))
                }
                emit(TagEditTaskEvent.Finished.Success)
            }
            .onFailure { t ->
                if (current != next) {
                    emit(TagEditTaskEvent.ApplyTransition(TagEditStateTransition(next, current.rollback())))
                }
                emit(TagEditTaskEvent.Finished.Failure(t))
            }
    }
}

/**
 * The state to restore when a task which started from this state fails.
 *
 * [TagEditState.Delete] needs a different value to be restored. Other states are restored as they are.
 * Every type is listed without `else`, so that a new type does not compile until its rollback is decided.
 */
private fun TagEditState.rollback(): TagEditState = when (this) {
    is TagEditState.Delete -> copy(revision = revision.next())
    is TagEditState.None,
    is TagEditState.AwaitTaskSelection,
    is TagEditState.Rename,
    is TagEditState.Merge,
    is TagEditState.Processing -> this
}
