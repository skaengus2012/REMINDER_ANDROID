/*
 * Copyright (C) 2023 The N's lab Open Source Project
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

package com.nlab.reminder.feature.home.impl

import com.nlab.reminder.core.component.tag.edit.TagEditStep
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.kotlin.NonNegativeLong

/**
 * @author Doohyun
 */
internal sealed class HomeAction {
    /**
     * Internal action carrying the latest counts and tags.
     *
     * Dispatched only by the bootstrap ([StateSyncFlow]); UI code never dispatches it.
     */
    data class StateSynced(
        val todaySchedulesCount: NonNegativeLong,
        val timetableSchedulesCount: NonNegativeLong,
        val allSchedulesCount: NonNegativeLong,
        val sortedTags: List<Tag>,
    ) : HomeAction()

<<<<<<< HEAD
    /**
     * Internal action that sets the tag edit state to [newState] only while it is still [expectedState].
     *
     * Dispatched only by the reducer's tag edit effects; UI code never dispatches it.
     */
    data class CompareAndSetTagEditState(
        val expectedState: TagEditState,
        val newState: TagEditState
=======
    data class CompareAndSetTagEditStep(
        val expectedStep: TagEditStep,
        val newStep: TagEditStep
>>>>>>> origin/feature/issue1006
    ) : HomeAction()

    data class TagLongClicked(val tag: Tag) : HomeAction()

    data object TagRenameRequestClicked : HomeAction()

    data object TagRenameInputReady : HomeAction()

    data class TagRenameInputted(val text: String) : HomeAction()

    data object TagRenameConfirmClicked : HomeAction()

    data object TagReplaceConfirmClicked : HomeAction()

    data object TagReplaceCancelClicked : HomeAction()

    data object TagDeleteRequestClicked : HomeAction()

    data object TagDeleteConfirmClicked : HomeAction()

    data object TagEditCancelClicked : HomeAction()
}