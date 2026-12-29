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
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.kotlin.NonNegativeInt

/**
 * Where the user is in editing a tag.
 *
 * @author Doohyun
 */
sealed class TagEditStep private constructor() {
    @ExcludeFromGeneratedTestReport
    data object None : TagEditStep()

    @ExcludeFromGeneratedTestReport
    data class AwaitTaskSelection(val tag: Tag) : TagEditStep(), Processable

    @ExcludeFromGeneratedTestReport
    data class Rename(
        val tag: Tag,
        val usageCount: NonNegativeInt,
        val renameText: String,
        val shouldUserInputReady: Boolean,
    ) : TagEditStep(), Processable

    @ExcludeFromGeneratedTestReport
    data class Merge(
        val from: Tag,
        val fromUsageCount: NonNegativeInt,
        val to: Tag,
    ) : TagEditStep(), Processable

    @ExcludeFromGeneratedTestReport
    data class Delete(
        val tag: Tag,
        val usageCount: NonNegativeInt,
    ) : TagEditStep(), Processable

    @ExcludeFromGeneratedTestReport
    class Processing private constructor(val step: TagEditStep) : TagEditStep() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as Processing

            return step == other.step
        }

        override fun hashCode(): Int {
            return step.hashCode()
        }

        override fun toString(): String {
            return "Processing(step=$step)"
        }

        companion object {
            operator fun <T> invoke(
                step: T
            ): Processing where T : TagEditStep, T : Processable = Processing(step)
        }
    }
}
