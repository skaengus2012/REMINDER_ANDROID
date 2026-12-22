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

import com.nlab.reminder.core.component.schedule.DeleteScheduleUseCase
import com.nlab.reminder.core.component.currenttime.GetCurrentTimeSnapshotStreamUseCase
import com.nlab.reminder.core.component.schedule.UpdateScheduleCompletionUseCase
import com.nlab.reminder.core.component.schedulelist.EditScheduleListResourceUseCase
import com.nlab.reminder.core.component.schedulelist.UserSelectedSchedulesStore
import com.nlab.reminder.core.data.repository.CompletedScheduleShownRepository
import com.nlab.reminder.core.data.repository.ScheduleRepository
import com.nlab.reminder.core.component.schedulelist.IsScheduleListResourceChangedUseCase
import com.nlab.reminder.core.component.schedulelist.CompletedSchedulesCleanupConfirmation
import com.nlab.reminder.core.component.schedulelist.ScheduleDeletionConfirmation
import com.nlab.reminder.core.component.schedulelist.UserScheduleListResource
import com.nlab.reminder.core.component.schedulelist.genUserScheduleListResources
import com.nlab.reminder.core.component.usermessage.UserMessageFactory
import com.nlab.reminder.core.kotlin.NonNegativeInt
import com.nlab.reminder.core.kotlin.PositiveInt
import com.nlab.reminder.core.kotlin.faker.genNonNegativeInt
import com.nlab.reminder.core.kotlin.faker.genPositiveInt
import com.nlab.testkit.faker.genBoolean
import com.nlab.testkit.faker.genLong
import io.mockk.mockk
import kotlin.time.Instant

/**
 * @author Doohyun
 */
internal fun genAllEnvironment(
    deleteSchedule: DeleteScheduleUseCase = mockk(),
    scheduleRepository: ScheduleRepository = mockk(),
    completedScheduleShownRepository: CompletedScheduleShownRepository = mockk(),
    getUserScheduleListResourceReportFlow: GetUserScheduleListResourceReportFlowUseCase = mockk(),
    getCurrentTimeSnapshotStream: GetCurrentTimeSnapshotStreamUseCase = mockk(),
    updateScheduleCompletion: UpdateScheduleCompletionUseCase = mockk(),
    userSelectedSchedulesStore: UserSelectedSchedulesStore = mockk(),
    editScheduleListResource: EditScheduleListResourceUseCase = mockk(),
    isScheduleListResourceChanged: IsScheduleListResourceChangedUseCase = mockk(),
    userMessageFactory: UserMessageFactory = mockk()
): AllEnvironment = AllEnvironment(
    deleteSchedule = deleteSchedule,
    scheduleRepository = scheduleRepository,
    completedScheduleShownRepository = completedScheduleShownRepository,
    getUserScheduleListResourceReportFlow = getUserScheduleListResourceReportFlow,
    getCurrentTimeSnapshotStream = getCurrentTimeSnapshotStream,
    updateScheduleCompletion = updateScheduleCompletion,
    userSelectedSchedulesStore = userSelectedSchedulesStore,
    editScheduleListResource = editScheduleListResource,
    isScheduleListResourceChanged = isScheduleListResourceChanged,
    userMessageFactory = userMessageFactory
)

internal fun genInstant(): Instant = Instant.fromEpochMilliseconds(genLong())

internal fun genAllScheduleListStats(
    completedShown: Boolean = genBoolean(),
    completedCount: NonNegativeInt = genNonNegativeInt(),
    selectedCount: PositiveInt? = genPositiveInt()
): AllScheduleListStats = AllScheduleListStats(
    completedShown = completedShown,
    completedCount = completedCount,
    selectedCount = selectedCount
)

internal fun genUserScheduleListResourceReport(
    scheduleListStats: AllScheduleListStats = genAllScheduleListStats(),
    userScheduleListResources: List<UserScheduleListResource> = genUserScheduleListResources().toList()
): UserScheduleListResourceReport = UserScheduleListResourceReport(
    scheduleListStats = scheduleListStats,
    userScheduleListResources = userScheduleListResources
)

internal fun genAllActionStateSyncCompleted(
    entryAt: Instant = genInstant(),
    userScheduleListResourceReport: UserScheduleListResourceReport = genUserScheduleListResourceReport()
): AllAction.StateSyncCompleted = AllAction.StateSyncCompleted(
    entryAt = entryAt,
    userScheduleListResourceReport = userScheduleListResourceReport
)

internal fun genAllUiStateSuccess(
    entryAt: Instant = genInstant(),
    scheduleResources: List<UserScheduleListResource> = genUserScheduleListResources().toList(),
    stats: AllScheduleListStats = genAllScheduleListStats(),
    menuExpanded: Boolean = genBoolean(),
    selectionEnabled: Boolean = genBoolean(),
    completedSchedulesCleanupConfirmation: CompletedSchedulesCleanupConfirmation =
        CompletedSchedulesCleanupConfirmation.Absent,
    schedulesDeletionConfirmation: ScheduleDeletionConfirmation = ScheduleDeletionConfirmation.Absent,
    replayStamp: Long = genLong(min = 0, max = 100)
): AllUiState.Success = AllUiState.Success(
    entryAt = entryAt,
    scheduleResources = scheduleResources,
    stats = stats,
    menuExpanded = menuExpanded,
    selectionEnabled = selectionEnabled,
    completedSchedulesCleanupConfirmation = completedSchedulesCleanupConfirmation,
    schedulesDeletionConfirmation = schedulesDeletionConfirmation,
    replayStamp = replayStamp
)
