/*
 * Copyright (C) 2024 The N's lab Open Source Project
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

/**
 * The current [step] of tag editing, with a [revision] which advances whenever a [transition] changes the step.
 *
 * A step which comes back after a failure equals the one before it, but its revision differs. The UI relies on this to
 * show a new delete sheet, even if it never observed [TagEditStep.Processing] in between.
 *
 * @author Doohyun
 */
data class TagEditState @PublishedApi internal constructor(
    val revision: Long,
    val step: TagEditStep
) {
    /**
     * @return The state with the step from [block] and the next revision, or this state when the step stays equal.
     */
    // Jacoco does not count the calls of an inline function. TagEditStateTest verifies it.
    @ExcludeFromGeneratedTestReport
    inline fun transition(block: (TagEditStep) -> TagEditStep): TagEditState {
        val newStep = block(step)
        return if (newStep == step) this else TagEditState(revision + 1, newStep)
    }

    companion object {
        fun initial(step: TagEditStep): TagEditState = TagEditState(
            revision = Long.MIN_VALUE,
            step = step
        )
    }
}
