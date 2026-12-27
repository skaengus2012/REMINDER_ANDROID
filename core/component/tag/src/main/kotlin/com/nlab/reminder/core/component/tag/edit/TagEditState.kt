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
     * Moves to the next one on every [transitionTo], so a state which comes back after a failure differs from the one
     * before it. The UI relies on this to show a new delete sheet, even if it never observed [Processing] in between.
     *
     * Updates within the same step, such as typing a name, keep it.
     */
    abstract val revision: Revision

    protected abstract fun withRevision(revision: Revision): TagEditState

    /**
     * Returns [next] with the revision following this state, or this state if [next] is equal to it.
     */
    internal fun transitionTo(next: TagEditState): TagEditState =
        if (this == next) this
        else next.withRevision(revision.next())

    /**
     * No editing is in progress. The revision starts over from here.
     */
    @ExcludeFromGeneratedTestReport
    data object None : TagEditState() {
        override val revision: Revision = Revision.initial()
        override fun withRevision(revision: Revision): TagEditState = this
    }

    @ExcludeFromGeneratedTestReport
    data class AwaitTaskSelection(
        val tag: Tag,
        override val revision: Revision = Revision.initial(),
    ) : TagEditState(), Processable {
        override fun withRevision(revision: Revision): TagEditState = copy(revision = revision)
    }

    @ExcludeFromGeneratedTestReport
    data class Rename(
        val tag: Tag,
        val usageCount: NonNegativeInt,
        val renameText: String,
        val shouldUserInputReady: Boolean,
        override val revision: Revision = Revision.initial(),
    ) : TagEditState(), Processable {
        override fun withRevision(revision: Revision): TagEditState = copy(revision = revision)
    }

    @ExcludeFromGeneratedTestReport
    data class Merge(
        val from: Tag,
        val fromUsageCount: NonNegativeInt,
        val to: Tag,
        override val revision: Revision = Revision.initial(),
    ) : TagEditState(), Processable {
        override fun withRevision(revision: Revision): TagEditState = copy(revision = revision)
    }

    @ExcludeFromGeneratedTestReport
    data class Delete(
        val tag: Tag,
        val usageCount: NonNegativeInt,
        override val revision: Revision = Revision.initial(),
    ) : TagEditState(), Processable {
        override fun withRevision(revision: Revision): TagEditState = copy(revision = revision)
    }

    @ExcludeFromGeneratedTestReport
    class Processing private constructor(
        val state: TagEditState,
        override val revision: Revision,
    ) : TagEditState() {
        override fun withRevision(revision: Revision): TagEditState = Processing(state, revision)

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as Processing

            return state == other.state && revision == other.revision
        }

        override fun hashCode(): Int {
            return 31 * state.hashCode() + revision.hashCode()
        }

        override fun toString(): String {
            return "Processing(state=$state, revision=$revision)"
        }

        companion object {
            operator fun <T> invoke(
                state: T,
                revision: Revision = Revision.initial(),
            ): Processing where T : TagEditState, T : Processable = Processing(state, revision)
        }
    }
}
