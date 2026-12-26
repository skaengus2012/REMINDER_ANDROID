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
 * @author Doohyun
 */
sealed class TagEditState private constructor() {
    /**
     * The state to go back to when a task which started from this state fails.
     * Override it when restoring the same value is not enough.
     */
    internal open fun rollback(): TagEditState = this

    @ExcludeFromGeneratedTestReport
    data object None : TagEditState()

    @ExcludeFromGeneratedTestReport
    data class AwaitTaskSelection(val tag: Tag) : TagEditState(), Processable

    @ExcludeFromGeneratedTestReport
    data class Rename(
        val tag: Tag,
        val usageCount: NonNegativeInt,
        val renameText: String,
        val shouldUserInputReady: Boolean,
    ) : TagEditState(), Processable

    @ExcludeFromGeneratedTestReport
    data class Merge(
        val from: Tag,
        val fromUsageCount: NonNegativeInt,
        val to: Tag,
    ) : TagEditState(), Processable

    /**
     * @property revision Increases on every [rollback]. The delete sheet is hidden before the task starts, so the UI
     * needs a different value to show a new sheet, even if it never observed [Processing] in between.
     */
    @ExcludeFromGeneratedTestReport
    data class Delete(
        val tag: Tag,
        val usageCount: NonNegativeInt,
        val revision: Int = 0,
    ) : TagEditState(), Processable {
        override fun rollback(): Delete = copy(revision = revision + 1)
    }

    @ExcludeFromGeneratedTestReport
    class Processing private constructor(val state: TagEditState) : TagEditState() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as Processing

            return state == other.state
        }

        override fun hashCode(): Int {
            return state.hashCode()
        }

        override fun toString(): String {
            return "Processing(state=$state)"
        }

        companion object {
            operator fun <T> invoke(
                state: T
            ): Processing where T : TagEditState, T : Processable = Processing(state)
        }
    }
}