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
    val current: TagEditStep,
    val next: TagEditStep,
    val processAndGet: suspend () -> Result<TagEditStep>
)

@ExcludeFromGeneratedTestReport
data class TagEditStepTransition(
    val previous: TagEditStep,
    val updated: TagEditStep
)

/**
 * What a collector has to handle while a [TagEditTask] is processed.
 */
sealed interface TagEditTaskEvent {
    /**
     * A command to apply [transition] to the step.
     */
    @ExcludeFromGeneratedTestReport
    data class ApplyTransition(val transition: TagEditStepTransition) : TagEditTaskEvent

    /**
     * The task is over with [result]. It is always the last event, and every transition has been requested before it.
     */
    @ExcludeFromGeneratedTestReport
    data class Finished(val result: Result<Unit>) : TagEditTaskEvent
}

internal fun TagEditTask(current: TagEditStep): TagEditTask = TagEditTask(current = current, next = current)

internal fun TagEditTask(current: TagEditStep, next: TagEditStep): TagEditTask {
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

internal inline fun <reified T> TagEditTask(
    current: TagEditStep,
    noinline processAndGet: suspend (T) -> Result<TagEditStep>
): TagEditTask where T : TagEditStep, T : Processable = TagEditTask(
    targetClazz = T::class,
    current = current,
    processAndGet = processAndGet
)

private fun <T> TagEditTask(
    targetClazz: KClass<T>,
    current: TagEditStep,
    processAndGet: suspend (T) -> Result<TagEditStep>
): TagEditTask where T : TagEditStep, T : Processable {
    val currentAsTarget = targetClazz.safeCast(current)
    return if (currentAsTarget == null) TagEditTask(current) else {
        TagEditTask(
            current = current,
            next = TagEditStep.Processing(currentAsTarget),
            processAndGet = { processAndGet(currentAsTarget) }
        )
    }
}
