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

package com.nlab.reminder.feature.all.impl

import com.nlab.reminder.core.component.schedulelist.UserScheduleListResource
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.kotlin.NonBlankString
import kotlin.time.Instant

/**
 * @author Thalys
 */
internal sealed interface AllAction {
    data class CleanupConfirmAnswered(val confirmed: Boolean) : AllAction

    data object CompletedSchedulesCleanupClicked : AllAction

    data class CompletedSchedulesToggleClicked(val visible: Boolean) : AllAction

    data class ItemCompletionUpdated(
        val scheduleId: ScheduleId,
        val targetCompleted: Boolean
    ) : AllAction

    data class ItemPositionUpdated(val snapshot: List<UserScheduleListResource>) : AllAction

    data class ItemSelectionUpdated(val selectedIds: Set<ScheduleId>) : AllAction

    data object MenuClicked : AllAction

    data object MenuDropdownDismissed : AllAction

    data class ScheduleAdditionSubmitted(val title: NonBlankString, val note: String) : AllAction

    data class ScheduleDeletionClicked(val scheduleId: ScheduleId) : AllAction

    data class ScheduleEditSubmitted(
        val id: ScheduleId,
        val title: NonBlankString,
        val note: NonBlankString?,
        val tagNames: Set<NonBlankString>
    ) : AllAction

    /**
     * Internal action, dispatched only by the reducer (an invalid or failed reorder). The UI does not send it.
     *
     * Increases `replayStamp` so the list replays [AllUiState.Success.scheduleResources], only when the state still
     * has [prevScheduleResources] and [prevReplayStamp].
     */
    data class ScheduleRestoreRequested(
        val prevScheduleResources: List<UserScheduleListResource>,
        val prevReplayStamp: Long,
    ) : AllAction

    data object SelectedSchedulesDeletionClicked : AllAction

    data class SchedulesDeletionConfirmAnswered(val confirmed: Boolean) : AllAction

    data class SelectionModeClicked(val enabled: Boolean) : AllAction

    /**
     * Internal action, dispatched only by the reducer to turn off selection when the synced list changes.
     * The UI sends [SelectionModeClicked] instead.
     */
    data class SelectionModeChangeRequested(val enabled: Boolean) : AllAction

    /**
     * Internal action, dispatched only by the bootstrap when the list report is synced. The UI does not send it.
     */
    data class StateSyncCompleted(
        val entryAt: Instant,
        val userScheduleListResourceReport: UserScheduleListResourceReport
    ) : AllAction
}