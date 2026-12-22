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

import com.nlab.reminder.core.component.schedule.ScheduleJobResult
import com.nlab.reminder.core.component.schedulelist.CompletedSchedulesCleanupConfirmation
import com.nlab.reminder.core.component.schedulelist.ScheduleDeletionConfirmation
import com.nlab.reminder.core.component.schedulelist.clear
import com.nlab.reminder.core.component.schedulelist.mapToScheduleIds
import com.nlab.reminder.core.component.schedulelist.mapToScheduleIdsList
import com.nlab.reminder.core.component.usermessage.UserMessageFactory
import com.nlab.reminder.core.component.usermessage.getOrThrowMessage
import com.nlab.reminder.core.data.model.ScheduleContent
import com.nlab.reminder.core.data.repository.SaveScheduleQuery
import com.nlab.reminder.core.data.repository.UpdateAllScheduleQuery
import com.nlab.reminder.core.kotlin.collections.toNonEmptySet
import com.nlab.reminder.core.kotlin.tryToNonBlankStringOrNull
import com.nlab.reminder.core.kotlin.tryToPositiveInt
import com.nlab.statekit.dsl.reduce.DslReduce
import com.nlab.statekit.reduce.Reduce
import kotlinx.coroutines.CancellationException
import com.nlab.reminder.feature.all.impl.AllAction.*
import com.nlab.reminder.feature.all.impl.AllUiState.*

internal typealias AllReduce = Reduce<AllAction, AllUiState>

/**
 * @author Thalys
 */
internal fun AllReduce(environment: AllEnvironment): AllReduce = DslReduce {
    actionScope<StateSyncCompleted> {
        transition<Loading> {
            Success(
                entryAt = action.entryAt,
                scheduleResources = action.userScheduleListResourceReport.userScheduleListResources,
                stats = action.userScheduleListResourceReport.scheduleListStats,
                menuExpanded = false,
                selectionEnabled = false,
                completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Absent,
                schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Absent,
                replayStamp = 0,
            )
        }
        transition<Success> {
            current.copy(
                entryAt = action.entryAt,
                scheduleResources = action.userScheduleListResourceReport.userScheduleListResources,
                stats = action.userScheduleListResourceReport.scheduleListStats,
                replayStamp = 0,
            )
        }
    }
    stateScope<Success> {
        transition<ScheduleRestoreRequested> {
            when {
                current.replayStamp != action.prevReplayStamp -> current
                current.scheduleResources != action.prevScheduleResources -> current
                else -> current.copy(replayStamp = current.replayStamp + 1)
            }
        }

        suspendEffect<CompletedSchedulesToggleClicked> {
            environment.completedScheduleShownRepository
                .setShown(isShown = action.visible)
                .getOrThrowMessage { environment.userMessageFactory.createExceptionSource() }
        }

        transition<CompletedSchedulesCleanupClicked> {
            val completedCount = current.stats.completedCount.tryToPositiveInt()
            current.copy(
                completedSchedulesCleanupConfirmation = if (completedCount == null) {
                    CompletedSchedulesCleanupConfirmation.Absent
                } else {
                    CompletedSchedulesCleanupConfirmation.Present(completedCount)
                }
            )
        }

        transition<CleanupConfirmAnswered> {
            current.copy(
                completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Absent
            )
        }

        suspendEffect<CleanupConfirmAnswered> {
            if (action.confirmed.not()) {
                return@suspendEffect
            }
            if (current.completedSchedulesCleanupConfirmation !is CompletedSchedulesCleanupConfirmation.Present) {
                return@suspendEffect
            }

            environment
                .deleteSchedule(scheduleIds = current.scheduleResources.mapToScheduleIds { it.schedule.isComplete })
                .throwMessageIfFailure(environment.userMessageFactory)
        }

        suspendEffect<StateSyncCompleted> {
            if (current.selectionEnabled.not()) return@suspendEffect

            val isChanged = environment.isScheduleListResourceChanged(
                oldElements = current.scheduleResources,
                newElements = action.userScheduleListResourceReport.userScheduleListResources
            )
            if (isChanged) {
                dispatch(SelectionModeChangeRequested(enabled = false))
            }
        }

        transition<SelectionModeClicked> {
            current.copy(selectionEnabled = action.enabled)
        }

        effect<SelectionModeClicked> {
            if (action.enabled.not()) {
                environment.userSelectedSchedulesStore.clear()
            }
        }

        transition<SelectionModeChangeRequested> {
            current.copy(selectionEnabled = action.enabled)
        }

        effect<SelectionModeChangeRequested> {
            if (action.enabled.not()) {
                environment.userSelectedSchedulesStore.clear()
            }
        }

        transition<MenuClicked> { current.copy(menuExpanded = true) }

        transition<MenuDropdownDismissed> { current.copy(menuExpanded = false) }

        effect<ItemSelectionUpdated> {
            environment.userSelectedSchedulesStore.replace(action.selectedIds)
        }

        suspendEffect<ItemCompletionUpdated> {
            environment.updateScheduleCompletion(
                scheduleId = action.scheduleId,
                targetCompleted = action.targetCompleted
            ).throwMessageIfFailure(environment.userMessageFactory)
        }

        suspendEffect<ItemPositionUpdated> {
            val snapshot = action.snapshot
            val restoreRequest = ScheduleRestoreRequested(
                prevScheduleResources = current.scheduleResources,
                prevReplayStamp = current.replayStamp
            )

            val maxUncompletedIndex = snapshot.indexOfLast { it.schedule.isComplete.not() }
            val minCompletedIndex = snapshot.indexOfFirst { it.schedule.isComplete }
            if (maxUncompletedIndex != -1 && minCompletedIndex != -1 && maxUncompletedIndex >= minCompletedIndex) {
                dispatch(action = restoreRequest)
                return@suspendEffect
            }

            val completedScheduleIds =
                if (minCompletedIndex == -1) emptyList()
                else snapshot.mapToScheduleIdsList { it.schedule.isComplete }
            val uncompletedScheduleIds =
                if (maxUncompletedIndex == -1) emptyList()
                else snapshot.mapToScheduleIdsList { it.schedule.isComplete.not() }
            environment.scheduleRepository.updateAll(
                query = UpdateAllScheduleQuery.ReorderWithCompletedGroup(
                    completedGroupSortedIds = completedScheduleIds,
                    uncompletedGroupSortedIds = uncompletedScheduleIds
                )
            ).onFailure {
                // The list already shows the new order, so restore the stored order before reporting.
                dispatch(action = restoreRequest)
            }.getOrThrowMessage { environment.userMessageFactory.createExceptionSource() }
        }

        suspendEffect<ScheduleAdditionSubmitted> {
            environment.scheduleRepository.save(
                query = SaveScheduleQuery.Add(
                    content = ScheduleContent(
                        title = action.title,
                        note = action.note.tryToNonBlankStringOrNull(),
                        link = null,
                        tagIds = emptySet(),
                        timing = null
                    )
                )
            ).getOrThrowMessage { environment.userMessageFactory.createExceptionSource() }
        }

        transition<ScheduleDeletionClicked> {
            current.copy(
                schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                    targetIds = setOf(action.scheduleId).toNonEmptySet()
                )
            )
        }

        suspendEffect<ScheduleEditSubmitted> {
            val curSchedule = current.scheduleResources
                .find { it.schedule.id == action.id }
                ?.schedule
                ?: return@suspendEffect
            environment.editScheduleListResource(
                originResource = curSchedule,
                title = action.title,
                note = action.note,
                tagNames = action.tagNames
            ).getOrThrowMessage { environment.userMessageFactory.createExceptionSource() }
        }

        transition<SelectedSchedulesDeletionClicked> {
            // Read the store, not scheduleResources[*].selected: the flags reach the list later through the flow.
            // Keep only ids in the current list, the same filter the list flow applies.
            // The store is up to date here because ItemSelectionUpdated is queued before this action:
            // the store runs actions one at a time in order, its plain effect writes the store inline,
            // and the list UI dispatches ItemSelectionUpdated from a Main.immediate collector in the same
            // turn as the tap (ScheduleListFragment). A new list UI must keep that dispatch order.
            val userSelectedIds = environment.userSelectedSchedulesStore.selectedIds.value
            val targetIds = current.scheduleResources.mapToScheduleIds { it.schedule.id in userSelectedIds }
            current.copy(
                schedulesDeletionConfirmation = if (targetIds.isEmpty()) {
                    ScheduleDeletionConfirmation.Absent
                } else {
                    ScheduleDeletionConfirmation.Present(targetIds = targetIds.toNonEmptySet())
                }
            )
        }

        transition<SchedulesDeletionConfirmAnswered> {
            current.copy(schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Absent)
        }

        suspendEffect<SchedulesDeletionConfirmAnswered> {
            if (action.confirmed.not()) {
                return@suspendEffect
            }
            val confirmation = current.schedulesDeletionConfirmation
            if (confirmation !is ScheduleDeletionConfirmation.Present) {
                return@suspendEffect
            }

            environment
                .deleteSchedule(scheduleIds = confirmation.targetIds.value)
                .throwMessageIfFailure(environment.userMessageFactory)
        }
    }
}

/**
 * Reports only [ScheduleJobResult.Failure], in the same way as a failed [Result].
 * [ScheduleJobResult.Retrying] and [ScheduleJobResult.Cancelled] are not failures for the user.
 * A [ScheduleJobResult.Failure] that carries a [CancellationException] is a cancelled job too,
 * so it is not reported either.
 */
private fun ScheduleJobResult.throwMessageIfFailure(userMessageFactory: UserMessageFactory) {
    if (this is ScheduleJobResult.Failure && throwable !is CancellationException) {
        Result.failure<Unit>(throwable).getOrThrowMessage { userMessageFactory.createExceptionSource() }
    }
}
