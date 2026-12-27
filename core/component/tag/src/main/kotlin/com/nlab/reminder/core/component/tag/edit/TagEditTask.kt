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

import com.nlab.reminder.core.annotation.ExcludeFromGeneratedTestReport
import kotlin.reflect.KClass
import kotlin.reflect.safeCast

/**
 * @author Doohyun
 */
@ExcludeFromGeneratedTestReport
class TagEditTask(
    val current: TagEditState,
    val next: TagEditState,
    val processAndGet: suspend () -> Result<TagEditState>
)

@ExcludeFromGeneratedTestReport
data class TagEditStateTransition(
    val previous: TagEditState,
    val updated: TagEditState
)

/**
 * What a collector has to handle while a [TagEditTask] is processed.
 */
sealed interface TagEditTaskEvent {
    /**
     * A command to apply [transition] to the state.
     */
    @ExcludeFromGeneratedTestReport
    data class ApplyTransition(val transition: TagEditStateTransition) : TagEditTaskEvent

    /**
     * The task is over with [result]. It is always the last event, and every transition has been requested before it.
     */
    @ExcludeFromGeneratedTestReport
    data class Finished(val result: Result<Unit>) : TagEditTaskEvent
}

internal fun TagEditTask(current: TagEditState): TagEditTask = TagEditTask(current = current, next = current)

internal fun TagEditTask(current: TagEditState, next: TagEditState): TagEditTask {
    val ret = Result.success(next)
    val processAndGet = {
        // prevent Missing in the Jacoco report by SUSPEND FUNCTION
        ret
    }
    return TagEditTask(
        current = current,
        next = next,
        processAndGet = processAndGet
    )
}

/**
 * @param processAndGet receives the current state and the revision for the state it returns.
 */
internal inline fun <reified T> TagEditTask(
    current: TagEditState,
    noinline processAndGet: suspend (state: T, revision: Revision) -> Result<TagEditState>
): TagEditTask where T : TagEditState, T : Processable = TagEditTask(
    targetClazz = T::class,
    current = current,
    processAndGet = processAndGet
)

private fun <T> TagEditTask(
    targetClazz: KClass<T>,
    current: TagEditState,
    processAndGet: suspend (state: T, revision: Revision) -> Result<TagEditState>
): TagEditTask where T : TagEditState, T : Processable {
    val currentAsTarget = targetClazz.safeCast(current)
    return if (currentAsTarget == null) TagEditTask(current) else {
        val processing = TagEditState.Processing(currentAsTarget, revision = current.revision.next())
        TagEditTask(
            current = current,
            next = processing,
            processAndGet = { processAndGet(currentAsTarget, processing.revision.next()) }
        )
    }
}
