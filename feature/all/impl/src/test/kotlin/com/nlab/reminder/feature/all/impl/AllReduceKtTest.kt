/*
 * Copyright (C) 2026 The N's lab Open Source Project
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
import com.nlab.reminder.core.component.schedule.ScheduleJobResult
import com.nlab.reminder.core.component.schedule.UpdateScheduleCompletionUseCase
import com.nlab.reminder.core.component.schedulelist.CompletedSchedulesCleanupConfirmation
import com.nlab.reminder.core.component.schedulelist.EditScheduleListResourceUseCase
import com.nlab.reminder.core.component.schedulelist.IsScheduleListResourceChangedUseCase
import com.nlab.reminder.core.component.schedulelist.ScheduleDeletionConfirmation
import com.nlab.reminder.core.component.schedulelist.UserScheduleListResource
import com.nlab.reminder.core.component.schedulelist.UserSelectedSchedulesStore
import com.nlab.reminder.core.component.schedulelist.genScheduleListResource
import com.nlab.reminder.core.component.schedulelist.genUserScheduleListResource
import com.nlab.reminder.core.component.usermessage.UserMessageException
import com.nlab.reminder.core.component.usermessage.UserMessageExceptionSource
import com.nlab.reminder.core.component.usermessage.UserMessageFactory
import com.nlab.reminder.core.component.usermessage.genUserMessageException
import com.nlab.reminder.core.component.usermessage.genUserMessageExceptionSource
import com.nlab.reminder.core.data.model.ScheduleContent
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.repository.CompletedScheduleShownRepository
import com.nlab.reminder.core.data.repository.SaveScheduleQuery
import com.nlab.reminder.core.data.repository.ScheduleRepository
import com.nlab.reminder.core.data.repository.UpdateAllScheduleQuery
import com.nlab.reminder.core.kotlin.collections.toNonEmptySet
import com.nlab.reminder.core.kotlin.faker.genNonBlankString
import com.nlab.reminder.core.kotlin.toNonBlankString
import com.nlab.reminder.core.kotlin.toNonNegativeInt
import com.nlab.reminder.core.kotlin.toPositiveInt
import com.nlab.statekit.test.reduce.LaunchedTrace
import com.nlab.statekit.test.reduce.expectedNotChanged
import com.nlab.statekit.test.reduce.test
import com.nlab.testkit.faker.genBlank
import com.nlab.testkit.faker.genBoolean
import com.nlab.testkit.faker.genInt
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class AllReduceKtTest {
    @Test
    fun `Given loading, When state sync completed, Then become success with default ui values`() = runTest {
        genAllReduce().test()
            .givenCurrent(AllUiState.Loading)
            .actionToDispatch(genAllActionStateSyncCompleted())
            .transitionScenario()
            .expectedNextState {
                AllUiState.Success(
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
    }

    @Test
    fun `Given success, When state sync completed, Then update synced fields and reset replayStamp`() = runTest {
        genAllReduce().test()
            .givenCurrent(
                genAllUiStateSuccess(
                    completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Present(
                        completedCount = genInt(min = 1, max = 10).toPositiveInt()
                    ),
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(ScheduleId(rawId = 1)).toNonEmptySet()
                    ),
                    replayStamp = genInt(min = 1, max = 10).toLong()
                )
            )
            .actionToDispatch(genAllActionStateSyncCompleted())
            .transitionScenario()
            .expectedNextState {
                current.copy(
                    entryAt = action.entryAt,
                    scheduleResources = action.userScheduleListResourceReport.userScheduleListResources,
                    stats = action.userScheduleListResourceReport.scheduleListStats,
                    replayStamp = 0,
                )
            }
    }

    @Test
    fun `Given selection disabled, When state sync completed, Then do not check resource changes`() = runTest {
        val isScheduleListResourceChanged: IsScheduleListResourceChangedUseCase = mockk()
        val action = genAllActionStateSyncCompleted()
        val traces = genAllReduce(
            environment = genAllEnvironment(isScheduleListResourceChanged = isScheduleListResourceChanged)
        ).test()
            .givenCurrent(genAllUiStateSuccess(selectionEnabled = false))
            .actionToDispatch(action)
            .effectScenario()
            .launchAndGetTrace()

        verify(exactly = 0) { isScheduleListResourceChanged(any(), any()) }
        assertThat(traces.dispatchedActions(), equalTo(listOf(action)))
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given selection enabled, When synced with changed list, Then disable selection and clear store`() = runTest {
        val current = genAllUiStateSuccess(selectionEnabled = true)
        val action = genAllActionStateSyncCompleted()
        val userSelectedSchedulesStore = genUserSelectedSchedulesStore(
            selectedIds = current.scheduleResources.mapTo(mutableSetOf()) { it.schedule.id }
        )
        val environment = genAllEnvironment(
            userSelectedSchedulesStore = userSelectedSchedulesStore,
            isScheduleListResourceChanged = mockk {
                every {
                    this@mockk(
                        oldElements = current.scheduleResources,
                        newElements = action.userScheduleListResourceReport.userScheduleListResources
                    )
                } returns true
            }
        )
        genAllReduce(environment).test()
            .givenCurrent(current)
            .actionToDispatch(action)
            .transitionScenario(dispatchWithEffect = true)
            .expectedNextState {
                current.copy(
                    entryAt = action.entryAt,
                    scheduleResources = action.userScheduleListResourceReport.userScheduleListResources,
                    stats = action.userScheduleListResourceReport.scheduleListStats,
                    selectionEnabled = false,
                    replayStamp = 0,
                )
            }
        assertThat(userSelectedSchedulesStore.selectedIds.value, equalTo(emptySet()))
    }

    @Test
    fun `Given selection enabled, When state sync completed with same resources, Then keep selection`() = runTest {
        val selectedIds = setOf(ScheduleId(rawId = 1))
        val userSelectedSchedulesStore = genUserSelectedSchedulesStore(selectedIds = selectedIds)
        val action = genAllActionStateSyncCompleted()
        val traces = genAllReduce(
            environment = genAllEnvironment(
                userSelectedSchedulesStore = userSelectedSchedulesStore,
                isScheduleListResourceChanged = mockk {
                    every { this@mockk(oldElements = any(), newElements = any()) } returns false
                }
            )
        ).test()
            .givenCurrent(genAllUiStateSuccess(selectionEnabled = true))
            .actionToDispatch(action)
            .effectScenario()
            .launchAndGetTrace()

        assertThat(traces.dispatchedActions(), equalTo(listOf(action)))
        assertThat(traces.errors(), equalTo(emptyList()))
        assertThat(userSelectedSchedulesStore.selectedIds.value, equalTo(selectedIds))
    }

    @Test
    fun `Given matched resources and replayStamp, When restore requested, Then increase replayStamp`() = runTest {
        val current = genAllUiStateSuccess()
        genAllReduce().test()
            .givenCurrent(current)
            .actionToDispatch(
                AllAction.ScheduleRestoreRequested(
                    prevScheduleResources = current.scheduleResources,
                    prevReplayStamp = current.replayStamp
                )
            )
            .transitionScenario()
            .expectedNextState { current.copy(replayStamp = current.replayStamp + 1) }
    }

    @Test
    fun `Given different replayStamp, When restore requested, Then state not changed`() = runTest {
        val current = genAllUiStateSuccess()
        genAllReduce().test()
            .givenCurrent(current)
            .actionToDispatch(
                AllAction.ScheduleRestoreRequested(
                    prevScheduleResources = current.scheduleResources,
                    prevReplayStamp = current.replayStamp + 1
                )
            )
            .transitionScenario()
            .expectedNotChanged()
    }

    @Test
    fun `Given different resources, When restore requested, Then state not changed`() = runTest {
        val current = genAllUiStateSuccess()
        genAllReduce().test()
            .givenCurrent(current)
            .actionToDispatch(
                AllAction.ScheduleRestoreRequested(
                    prevScheduleResources = current.scheduleResources.drop(1),
                    prevReplayStamp = current.replayStamp
                )
            )
            .transitionScenario()
            .expectedNotChanged()
    }

    @Test
    fun `Given completed item before uncompleted item, When item position updated, Then request restore`() = runTest {
        val scheduleRepository: ScheduleRepository = mockk()
        val (uncompleted, completed) = genUncompletedAndCompletedResources()
        val current = genAllUiStateSuccess(scheduleResources = uncompleted + completed)
        val action = AllAction.ItemPositionUpdated(
            snapshot = listOf(completed.first()) + uncompleted + completed.drop(1)
        )
        val traces = genAllReduce(environment = genAllEnvironment(scheduleRepository = scheduleRepository))
            .test()
            .givenCurrent(current)
            .actionToDispatch(action)
            .effectScenario()
            .launchAndGetTrace()

        assertThat(
            traces.dispatchedActions(),
            equalTo(
                listOf(
                    action,
                    AllAction.ScheduleRestoreRequested(
                        prevScheduleResources = current.scheduleResources,
                        prevReplayStamp = current.replayStamp
                    )
                )
            )
        )
        assertThat(traces.errors(), equalTo(emptyList()))
        coVerify(exactly = 0) { scheduleRepository.updateAll(any()) }
    }

    @Test
    fun `Given valid order, When item position updated, Then update order by completed groups`() = runTest {
        val (uncompleted, completed) = genUncompletedAndCompletedResources()
        val snapshot = uncompleted.shuffled() + completed.shuffled()
        val expectedQuery = UpdateAllScheduleQuery.ReorderWithCompletedGroup(
            completedGroupSortedIds = snapshot.drop(uncompleted.size).map { it.schedule.id },
            uncompletedGroupSortedIds = snapshot.take(uncompleted.size).map { it.schedule.id }
        )
        val scheduleRepository: ScheduleRepository = mockk {
            coEvery { updateAll(expectedQuery) } returns Result.success(Unit)
        }
        val action = AllAction.ItemPositionUpdated(snapshot = snapshot)
        val traces = genAllReduce(environment = genAllEnvironment(scheduleRepository = scheduleRepository))
            .test()
            .givenCurrent(genAllUiStateSuccess(scheduleResources = uncompleted + completed))
            .actionToDispatch(action)
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) { scheduleRepository.updateAll(expectedQuery) }
        assertThat(traces.dispatchedActions(), equalTo(listOf(action)))
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given reorder failed, When item position updated, Then request restore and throw user message`() = runTest {
        val origin = Throwable()
        val exceptionSource = genUserMessageExceptionSource()
        val (uncompleted, completed) = genUncompletedAndCompletedResources()
        val current = genAllUiStateSuccess(scheduleResources = uncompleted + completed)
        val action = AllAction.ItemPositionUpdated(snapshot = uncompleted.shuffled() + completed.shuffled())
        val traces = genAllReduce(
            environment = genAllEnvironment(
                scheduleRepository = mockk {
                    coEvery { updateAll(any()) } returns Result.failure(origin)
                },
                userMessageFactory = genUserMessageFactory(exceptionSource)
            )
        ).test()
            .givenCurrent(current)
            .actionToDispatch(action)
            .effectScenario()
            .launchAndGetTrace()

        assertThat(
            traces.dispatchedActions(),
            equalTo(
                listOf(
                    action,
                    AllAction.ScheduleRestoreRequested(
                        prevScheduleResources = current.scheduleResources,
                        prevReplayStamp = current.replayStamp
                    )
                )
            )
        )
        assertUserMessageException(
            actualTraces = traces,
            expected = UserMessageException(source = exceptionSource, origin = origin)
        )
    }

    @Test
    fun `Given only uncompleted items, When item position updated, Then completed group is empty`() = runTest {
        val (uncompleted, _) = genUncompletedAndCompletedResources()
        val snapshot = uncompleted.shuffled()
        val expectedQuery = UpdateAllScheduleQuery.ReorderWithCompletedGroup(
            completedGroupSortedIds = emptyList(),
            uncompletedGroupSortedIds = snapshot.map { it.schedule.id }
        )
        val scheduleRepository: ScheduleRepository = mockk {
            coEvery { updateAll(expectedQuery) } returns Result.success(Unit)
        }
        genAllReduce(environment = genAllEnvironment(scheduleRepository = scheduleRepository))
            .test()
            .givenCurrent(genAllUiStateSuccess(scheduleResources = uncompleted))
            .actionToDispatch(AllAction.ItemPositionUpdated(snapshot = snapshot))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) { scheduleRepository.updateAll(expectedQuery) }
    }

    @Test
    fun `Given only completed items, When item position updated, Then uncompleted group is empty`() = runTest {
        val (_, completed) = genUncompletedAndCompletedResources()
        val snapshot = completed.shuffled()
        val expectedQuery = UpdateAllScheduleQuery.ReorderWithCompletedGroup(
            completedGroupSortedIds = snapshot.map { it.schedule.id },
            uncompletedGroupSortedIds = emptyList()
        )
        val scheduleRepository: ScheduleRepository = mockk {
            coEvery { updateAll(expectedQuery) } returns Result.success(Unit)
        }
        genAllReduce(environment = genAllEnvironment(scheduleRepository = scheduleRepository))
            .test()
            .givenCurrent(genAllUiStateSuccess(scheduleResources = completed))
            .actionToDispatch(AllAction.ItemPositionUpdated(snapshot = snapshot))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) { scheduleRepository.updateAll(expectedQuery) }
    }

    @Test
    fun `Given no completed schedules, When cleanup clicked, Then confirmation is absent`() = runTest {
        genAllReduce().test()
            .givenCurrent(
                genAllUiStateSuccess(
                    stats = genAllScheduleListStats(completedCount = 0.toNonNegativeInt()),
                    completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Present(
                        completedCount = 1.toPositiveInt()
                    )
                )
            )
            .actionToDispatch(AllAction.CompletedSchedulesCleanupClicked)
            .transitionScenario()
            .expectedNextState {
                current.copy(completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Absent)
            }
    }

    @Test
    fun `Given completed schedules, When cleanup clicked, Then confirmation is present with count`() = runTest {
        val completedCount = genInt(min = 1, max = 100)
        genAllReduce().test()
            .givenCurrent(
                genAllUiStateSuccess(
                    stats = genAllScheduleListStats(completedCount = completedCount.toNonNegativeInt())
                )
            )
            .actionToDispatch(AllAction.CompletedSchedulesCleanupClicked)
            .transitionScenario()
            .expectedNextState {
                current.copy(
                    completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Present(
                        completedCount = completedCount.toPositiveInt()
                    )
                )
            }
    }

    @Test
    fun `Given cleanup confirmation, When cleanup answered, Then confirmation is absent`() = runTest {
        genAllReduce().test()
            .givenCurrent(
                genAllUiStateSuccess(
                    completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Present(
                        completedCount = 1.toPositiveInt()
                    )
                )
            )
            .actionToDispatch(AllAction.CleanupConfirmAnswered(confirmed = genBoolean()))
            .transitionScenario()
            .expectedNextState {
                current.copy(completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Absent)
            }
    }

    @Test
    fun `Given cleanup confirmation, When cleanup confirmed, Then delete completed schedules`() = runTest {
        val (uncompleted, completed) = genUncompletedAndCompletedResources()
        val expectedIds = completed.mapTo(mutableSetOf()) { it.schedule.id }
        val deleteSchedule: DeleteScheduleUseCase = mockk {
            coEvery { this@mockk(scheduleIds = expectedIds) } returns ScheduleJobResult.Success
        }
        val traces = genAllReduce(environment = genAllEnvironment(deleteSchedule = deleteSchedule))
            .test()
            .givenCurrent(
                genAllUiStateSuccess(
                    scheduleResources = (uncompleted + completed).shuffled(),
                    completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Present(
                        completedCount = completed.size.toPositiveInt()
                    )
                )
            )
            .actionToDispatch(AllAction.CleanupConfirmAnswered(confirmed = true))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) { deleteSchedule(scheduleIds = expectedIds) }
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given no cleanup confirmation, When cleanup confirmed, Then do not delete`() = runTest {
        val deleteSchedule: DeleteScheduleUseCase = mockk()
        val traces = genAllReduce(environment = genAllEnvironment(deleteSchedule = deleteSchedule))
            .test()
            .givenCurrent(
                genAllUiStateSuccess(
                    completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Absent
                )
            )
            .actionToDispatch(AllAction.CleanupConfirmAnswered(confirmed = true))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 0) { deleteSchedule(scheduleIds = any()) }
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given cleanup confirmation, When cleanup not confirmed, Then do not delete`() = runTest {
        val deleteSchedule: DeleteScheduleUseCase = mockk()
        genAllReduce(environment = genAllEnvironment(deleteSchedule = deleteSchedule))
            .test()
            .givenCurrent(
                genAllUiStateSuccess(
                    completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Present(
                        completedCount = 1.toPositiveInt()
                    )
                )
            )
            .actionToDispatch(AllAction.CleanupConfirmAnswered(confirmed = false))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 0) { deleteSchedule(scheduleIds = any()) }
    }

    @Test
    fun `When schedule deletion clicked, Then deletion confirmation has the schedule`() = runTest {
        val scheduleId = ScheduleId(rawId = genInt().toLong())
        genAllReduce().test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(AllAction.ScheduleDeletionClicked(scheduleId = scheduleId))
            .transitionScenario()
            .expectedNextState {
                current.copy(
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(scheduleId).toNonEmptySet()
                    )
                )
            }
    }

    @Test
    fun `Given empty store, When selected schedules deletion clicked, Then confirmation is absent`() = runTest {
        genAllReduce(
            environment = genAllEnvironment(userSelectedSchedulesStore = genUserSelectedSchedulesStore(emptySet()))
        ).test()
            .givenCurrent(
                genAllUiStateSuccess(
                    // Stale flags of the list must not be used.
                    scheduleResources = genUserScheduleListResourcesWith(selectedFlags = listOf(true, true, true)),
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(ScheduleId(rawId = 1)).toNonEmptySet()
                    )
                )
            )
            .actionToDispatch(AllAction.SelectedSchedulesDeletionClicked)
            .transitionScenario()
            .expectedNextState {
                current.copy(schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Absent)
            }
    }

    @Test
    fun `Given selection store, When selected schedules deletion clicked, Then confirm ids from store`() = runTest {
        // Stale flags of the list must not be used.
        val scheduleResources = genUserScheduleListResourcesWith(selectedFlags = listOf(false, true, false))
        val selectedIds = setOf(scheduleResources[0].schedule.id, scheduleResources[2].schedule.id)
        genAllReduce(
            environment = genAllEnvironment(userSelectedSchedulesStore = genUserSelectedSchedulesStore(selectedIds))
        ).test()
            .givenCurrent(genAllUiStateSuccess(scheduleResources = scheduleResources))
            .actionToDispatch(AllAction.SelectedSchedulesDeletionClicked)
            .transitionScenario()
            .expectedNextState {
                current.copy(
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = selectedIds.toNonEmptySet()
                    )
                )
            }
    }

    @Test
    fun `Given store ids not in list, When selected schedules deletion clicked, Then drop those ids`() = runTest {
        val scheduleResources = genUserScheduleListResourcesWith(selectedFlags = listOf(false, false, false))
        val listedId = scheduleResources[1].schedule.id
        val missingId = ScheduleId(rawId = scheduleResources.maxOf { it.schedule.id.rawId } + 1)
        genAllReduce(
            environment = genAllEnvironment(
                userSelectedSchedulesStore = genUserSelectedSchedulesStore(setOf(listedId, missingId))
            )
        ).test()
            .givenCurrent(genAllUiStateSuccess(scheduleResources = scheduleResources))
            .actionToDispatch(AllAction.SelectedSchedulesDeletionClicked)
            .transitionScenario()
            .expectedNextState {
                current.copy(
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(listedId).toNonEmptySet()
                    )
                )
            }
    }

    @Test
    fun `Given only ids not in list, When selected deletion clicked, Then confirmation is absent`() = runTest {
        val scheduleResources = genUserScheduleListResourcesWith(selectedFlags = listOf(true, true, true))
        val missingId = ScheduleId(rawId = scheduleResources.maxOf { it.schedule.id.rawId } + 1)
        genAllReduce(
            environment = genAllEnvironment(
                userSelectedSchedulesStore = genUserSelectedSchedulesStore(setOf(missingId))
            )
        ).test()
            .givenCurrent(
                genAllUiStateSuccess(
                    scheduleResources = scheduleResources,
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(ScheduleId(rawId = 1)).toNonEmptySet()
                    )
                )
            )
            .actionToDispatch(AllAction.SelectedSchedulesDeletionClicked)
            .transitionScenario()
            .expectedNextState {
                current.copy(schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Absent)
            }
    }

    @Test
    fun `Given deletion confirmation, When deletion answered, Then confirmation is absent`() = runTest {
        genAllReduce().test()
            .givenCurrent(
                genAllUiStateSuccess(
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(ScheduleId(rawId = 1)).toNonEmptySet()
                    )
                )
            )
            .actionToDispatch(AllAction.SchedulesDeletionConfirmAnswered(confirmed = genBoolean()))
            .transitionScenario()
            .expectedNextState {
                current.copy(schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Absent)
            }
    }

    @Test
    fun `Given deletion confirmation, When deletion confirmed, Then delete target schedules`() = runTest {
        val targetIds = setOf(ScheduleId(rawId = 1), ScheduleId(rawId = 2))
        val deleteSchedule: DeleteScheduleUseCase = mockk {
            coEvery { this@mockk(scheduleIds = targetIds) } returns ScheduleJobResult.Success
        }
        val traces = genAllReduce(environment = genAllEnvironment(deleteSchedule = deleteSchedule))
            .test()
            .givenCurrent(
                genAllUiStateSuccess(
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = targetIds.toNonEmptySet()
                    )
                )
            )
            .actionToDispatch(AllAction.SchedulesDeletionConfirmAnswered(confirmed = true))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) { deleteSchedule(scheduleIds = targetIds) }
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given no deletion confirmation, When deletion confirmed, Then do not delete`() = runTest {
        val deleteSchedule: DeleteScheduleUseCase = mockk()
        genAllReduce(environment = genAllEnvironment(deleteSchedule = deleteSchedule))
            .test()
            .givenCurrent(genAllUiStateSuccess(schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Absent))
            .actionToDispatch(AllAction.SchedulesDeletionConfirmAnswered(confirmed = true))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 0) { deleteSchedule(scheduleIds = any()) }
    }

    @Test
    fun `Given deletion confirmation, When deletion not confirmed, Then do not delete`() = runTest {
        val deleteSchedule: DeleteScheduleUseCase = mockk()
        genAllReduce(environment = genAllEnvironment(deleteSchedule = deleteSchedule))
            .test()
            .givenCurrent(
                genAllUiStateSuccess(
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(ScheduleId(rawId = 1)).toNonEmptySet()
                    )
                )
            )
            .actionToDispatch(AllAction.SchedulesDeletionConfirmAnswered(confirmed = false))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 0) { deleteSchedule(scheduleIds = any()) }
    }

    @Test
    fun `Given menu collapsed, When menu clicked, Then menu expanded`() = runTest {
        genAllReduce().test()
            .givenCurrent(genAllUiStateSuccess(menuExpanded = false))
            .actionToDispatch(AllAction.MenuClicked)
            .transitionScenario()
            .expectedNextState { current.copy(menuExpanded = true) }
    }

    @Test
    fun `Given menu expanded, When menu dropdown dismissed, Then menu collapsed`() = runTest {
        genAllReduce().test()
            .givenCurrent(genAllUiStateSuccess(menuExpanded = true))
            .actionToDispatch(AllAction.MenuDropdownDismissed)
            .transitionScenario()
            .expectedNextState { current.copy(menuExpanded = false) }
    }

    @Test
    fun `When item selection updated, Then replace selected ids of store`() = runTest {
        val userSelectedSchedulesStore = genUserSelectedSchedulesStore(selectedIds = setOf(ScheduleId(rawId = 1)))
        val selectedIds = setOf(ScheduleId(rawId = 2), ScheduleId(rawId = 3))
        genAllReduce(environment = genAllEnvironment(userSelectedSchedulesStore = userSelectedSchedulesStore))
            .test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(AllAction.ItemSelectionUpdated(selectedIds = selectedIds))
            .effectScenario()
            .launchAndGetTrace()

        assertThat(userSelectedSchedulesStore.selectedIds.value, equalTo(selectedIds))
    }

    @Test
    fun `Given selection disabled, When selection mode enabled, Then selection enabled and store kept`() = runTest {
        val selectedIds = setOf(ScheduleId(rawId = 1))
        val userSelectedSchedulesStore = genUserSelectedSchedulesStore(selectedIds = selectedIds)
        genAllReduce(environment = genAllEnvironment(userSelectedSchedulesStore = userSelectedSchedulesStore))
            .test()
            .givenCurrent(genAllUiStateSuccess(selectionEnabled = false))
            .actionToDispatch(AllAction.SelectionModeClicked(enabled = true))
            .transitionScenario(dispatchWithEffect = true)
            .expectedNextState { current.copy(selectionEnabled = true) }
        assertThat(userSelectedSchedulesStore.selectedIds.value, equalTo(selectedIds))
    }

    @Test
    fun `Given selection enabled, When selection mode disabled, Then selection disabled and store cleared`() = runTest {
        val userSelectedSchedulesStore = genUserSelectedSchedulesStore(selectedIds = setOf(ScheduleId(rawId = 1)))
        genAllReduce(environment = genAllEnvironment(userSelectedSchedulesStore = userSelectedSchedulesStore))
            .test()
            .givenCurrent(genAllUiStateSuccess(selectionEnabled = true))
            .actionToDispatch(AllAction.SelectionModeClicked(enabled = false))
            .transitionScenario(dispatchWithEffect = true)
            .expectedNextState { current.copy(selectionEnabled = false) }
        assertThat(userSelectedSchedulesStore.selectedIds.value, equalTo(emptySet()))
    }

    @Test
    fun `When selection mode clicked, Then update selectionEnabled by transition`() = runTest {
        val enabled = genBoolean()
        genAllReduce().test()
            .givenCurrent(genAllUiStateSuccess(selectionEnabled = enabled.not()))
            .actionToDispatch(AllAction.SelectionModeClicked(enabled = enabled))
            .transitionScenario()
            .expectedNextState { current.copy(selectionEnabled = enabled) }
    }

    @Test
    fun `When selection mode enabled, Then keep store without dispatching other actions`() = runTest {
        val selectedIds = setOf(ScheduleId(rawId = 1))
        val userSelectedSchedulesStore = genUserSelectedSchedulesStore(selectedIds = selectedIds)
        val action = AllAction.SelectionModeClicked(enabled = true)
        val environment = genAllEnvironment(userSelectedSchedulesStore = userSelectedSchedulesStore)
        val traces = genAllReduce(environment)
            .test()
            .givenCurrent(genAllUiStateSuccess(selectionEnabled = false))
            .actionToDispatch(action)
            .effectScenario()
            .launchAndGetTrace()

        assertThat(traces.dispatchedActions(), equalTo(listOf(action)))
        assertThat(traces.errors(), equalTo(emptyList()))
        assertThat(userSelectedSchedulesStore.selectedIds.value, equalTo(selectedIds))
    }

    @Test
    fun `When selection mode disabled, Then clear store without dispatching other actions`() = runTest {
        val userSelectedSchedulesStore = genUserSelectedSchedulesStore(selectedIds = setOf(ScheduleId(rawId = 1)))
        val action = AllAction.SelectionModeClicked(enabled = false)
        val environment = genAllEnvironment(userSelectedSchedulesStore = userSelectedSchedulesStore)
        val traces = genAllReduce(environment)
            .test()
            .givenCurrent(genAllUiStateSuccess(selectionEnabled = true))
            .actionToDispatch(action)
            .effectScenario()
            .launchAndGetTrace()

        assertThat(traces.dispatchedActions(), equalTo(listOf(action)))
        assertThat(traces.errors(), equalTo(emptyList()))
        assertThat(userSelectedSchedulesStore.selectedIds.value, equalTo(emptySet()))
    }

    @Test
    fun `When selection mode change requested, Then update selection and clear store only when disabled`() = runTest {
        listOf(true, false).forEach { enabled ->
            val selectedIds = setOf(ScheduleId(rawId = 1))
            val userSelectedSchedulesStore = genUserSelectedSchedulesStore(selectedIds = selectedIds)
            genAllReduce(environment = genAllEnvironment(userSelectedSchedulesStore = userSelectedSchedulesStore))
                .test()
                .givenCurrent(genAllUiStateSuccess(selectionEnabled = enabled.not()))
                .actionToDispatch(AllAction.SelectionModeChangeRequested(enabled = enabled))
                .transitionScenario(dispatchWithEffect = true)
                .expectedNextState { current.copy(selectionEnabled = enabled) }
            assertThat(
                userSelectedSchedulesStore.selectedIds.value,
                equalTo(if (enabled) selectedIds else emptySet())
            )
        }
    }

    @Test
    fun `Given blank note, When schedule addition submitted, Then save schedule without note`() = runTest {
        val title = genNonBlankString()
        val expectedQuery = SaveScheduleQuery.Add(
            content = ScheduleContent(title = title, note = null, link = null, tagIds = emptySet(), timing = null)
        )
        val scheduleRepository: ScheduleRepository = mockk {
            coEvery { save(expectedQuery) } returns Result.success(mockk())
        }
        val traces = genAllReduce(environment = genAllEnvironment(scheduleRepository = scheduleRepository))
            .test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(AllAction.ScheduleAdditionSubmitted(title = title, note = genBlank()))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) { scheduleRepository.save(expectedQuery) }
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given note, When schedule addition submitted, Then save schedule with note`() = runTest {
        val title = genNonBlankString()
        val note = genNonBlankString()
        val expectedQuery = SaveScheduleQuery.Add(
            content = ScheduleContent(title = title, note = note, link = null, tagIds = emptySet(), timing = null)
        )
        val scheduleRepository: ScheduleRepository = mockk {
            coEvery { save(expectedQuery) } returns Result.success(mockk())
        }
        genAllReduce(environment = genAllEnvironment(scheduleRepository = scheduleRepository))
            .test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(AllAction.ScheduleAdditionSubmitted(title = title, note = note.value))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) { scheduleRepository.save(expectedQuery) }
    }

    @Test
    fun `Given schedule in list, When schedule edit submitted, Then edit the schedule`() = runTest {
        val current = genAllUiStateSuccess()
        val target = current.scheduleResources.random().schedule
        val action = genScheduleEditSubmitted(id = target.id)
        val editScheduleListResource: EditScheduleListResourceUseCase = mockk {
            coEvery {
                this@mockk(
                    originResource = target,
                    title = action.title,
                    note = action.note,
                    tagNames = action.tagNames
                )
            } returns Result.success(Unit)
        }
        val traces = genAllReduce(
            environment = genAllEnvironment(editScheduleListResource = editScheduleListResource)
        ).test()
            .givenCurrent(current)
            .actionToDispatch(action)
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) {
            editScheduleListResource(
                originResource = target,
                title = action.title,
                note = action.note,
                tagNames = action.tagNames
            )
        }
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given schedule not in list, When schedule edit submitted, Then do not edit`() = runTest {
        val editScheduleListResource: EditScheduleListResourceUseCase = mockk()
        val current = genAllUiStateSuccess()
        val missingId = ScheduleId(rawId = current.scheduleResources.maxOf { it.schedule.id.rawId } + 1)
        val traces = genAllReduce(
            environment = genAllEnvironment(editScheduleListResource = editScheduleListResource)
        ).test()
            .givenCurrent(current)
            .actionToDispatch(genScheduleEditSubmitted(id = missingId))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 0) { editScheduleListResource(any(), any(), any(), any()) }
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `When completed schedules toggle clicked, Then set completed schedules shown`() = runTest {
        val visible = genBoolean()
        val completedScheduleShownRepository: CompletedScheduleShownRepository = mockk {
            coEvery { setShown(isShown = visible) } returns Result.success(Unit)
        }
        val traces = genAllReduce(
            environment = genAllEnvironment(completedScheduleShownRepository = completedScheduleShownRepository)
        ).test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(AllAction.CompletedSchedulesToggleClicked(visible = visible))
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) { completedScheduleShownRepository.setShown(isShown = visible) }
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `When item completion updated, Then update schedule completion`() = runTest {
        val scheduleId = ScheduleId(rawId = genInt().toLong())
        val targetCompleted = genBoolean()
        val updateScheduleCompletion: UpdateScheduleCompletionUseCase = mockk {
            coEvery {
                this@mockk(scheduleId = scheduleId, targetCompleted = targetCompleted)
            } returns ScheduleJobResult.Success
        }
        val traces = genAllReduce(environment = genAllEnvironment(updateScheduleCompletion = updateScheduleCompletion))
            .test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(
                AllAction.ItemCompletionUpdated(scheduleId = scheduleId, targetCompleted = targetCompleted)
            )
            .effectScenario()
            .launchAndGetTrace()

        coVerify(exactly = 1) {
            updateScheduleCompletion(scheduleId = scheduleId, targetCompleted = targetCompleted)
        }
        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given setShown failed, When completed schedules toggle clicked, Then throw user message`() = runTest {
        val origin = Throwable()
        val exceptionSource = genUserMessageExceptionSource()
        val traces = genAllReduce(
            environment = genAllEnvironment(
                completedScheduleShownRepository = mockk {
                    coEvery { setShown(isShown = any()) } returns Result.failure(origin)
                },
                userMessageFactory = genUserMessageFactory(exceptionSource)
            )
        ).test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(AllAction.CompletedSchedulesToggleClicked(visible = genBoolean()))
            .effectScenario()
            .launchAndGetTrace()

        assertUserMessageException(
            actualTraces = traces,
            expected = UserMessageException(source = exceptionSource, origin = origin)
        )
    }

    @Test
    fun `Given save failed, When schedule addition submitted, Then throw user message`() = runTest {
        val origin = Throwable()
        val exceptionSource = genUserMessageExceptionSource()
        val traces = genAllReduce(
            environment = genAllEnvironment(
                scheduleRepository = mockk {
                    coEvery { save(any()) } returns Result.failure(origin)
                },
                userMessageFactory = genUserMessageFactory(exceptionSource)
            )
        ).test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(AllAction.ScheduleAdditionSubmitted(title = genNonBlankString(), note = genBlank()))
            .effectScenario()
            .launchAndGetTrace()

        assertUserMessageException(
            actualTraces = traces,
            expected = UserMessageException(source = exceptionSource, origin = origin)
        )
    }

    @Test
    fun `Given edit failed, When schedule edit submitted, Then throw user message`() = runTest {
        val origin = Throwable()
        val exceptionSource = genUserMessageExceptionSource()
        val current = genAllUiStateSuccess()
        val traces = genAllReduce(
            environment = genAllEnvironment(
                editScheduleListResource = mockk {
                    coEvery { this@mockk(any(), any(), any(), any()) } returns Result.failure(origin)
                },
                userMessageFactory = genUserMessageFactory(exceptionSource)
            )
        ).test()
            .givenCurrent(current)
            .actionToDispatch(genScheduleEditSubmitted(id = current.scheduleResources.random().schedule.id))
            .effectScenario()
            .launchAndGetTrace()

        assertUserMessageException(
            actualTraces = traces,
            expected = UserMessageException(source = exceptionSource, origin = origin)
        )
    }

    @Test
    fun `Given deletion failed, When cleanup confirmed, Then throw user message`() = runTest {
        val origin = Throwable()
        val exceptionSource = genUserMessageExceptionSource()
        val traces = genAllReduce(
            environment = genAllEnvironment(
                deleteSchedule = mockk {
                    coEvery { this@mockk(scheduleIds = any()) } returns ScheduleJobResult.Failure(origin)
                },
                userMessageFactory = genUserMessageFactory(exceptionSource)
            )
        ).test()
            .givenCurrent(
                genAllUiStateSuccess(
                    completedSchedulesCleanupConfirmation = CompletedSchedulesCleanupConfirmation.Present(
                        completedCount = 1.toPositiveInt()
                    )
                )
            )
            .actionToDispatch(AllAction.CleanupConfirmAnswered(confirmed = true))
            .effectScenario()
            .launchAndGetTrace()

        assertUserMessageException(
            actualTraces = traces,
            expected = UserMessageException(source = exceptionSource, origin = origin)
        )
    }

    @Test
    fun `Given deletion failed, When deletion confirmed, Then throw user message`() = runTest {
        val origin = Throwable()
        val exceptionSource = genUserMessageExceptionSource()
        val traces = genAllReduce(
            environment = genAllEnvironment(
                deleteSchedule = mockk {
                    coEvery { this@mockk(scheduleIds = any()) } returns ScheduleJobResult.Failure(origin)
                },
                userMessageFactory = genUserMessageFactory(exceptionSource)
            )
        ).test()
            .givenCurrent(
                genAllUiStateSuccess(
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(ScheduleId(rawId = 1)).toNonEmptySet()
                    )
                )
            )
            .actionToDispatch(AllAction.SchedulesDeletionConfirmAnswered(confirmed = true))
            .effectScenario()
            .launchAndGetTrace()

        assertUserMessageException(
            actualTraces = traces,
            expected = UserMessageException(source = exceptionSource, origin = origin)
        )
    }

    @Test
    fun `Given deletion failed with cancellation, When deletion confirmed, Then do not throw`() = runTest {
        val traces = genAllReduce(
            environment = genAllEnvironment(
                deleteSchedule = mockk {
                    coEvery {
                        this@mockk(scheduleIds = any())
                    } returns ScheduleJobResult.Failure(CancellationException())
                }
            )
        ).test()
            .givenCurrent(
                genAllUiStateSuccess(
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(ScheduleId(rawId = 1)).toNonEmptySet()
                    )
                )
            )
            .actionToDispatch(AllAction.SchedulesDeletionConfirmAnswered(confirmed = true))
            .effectScenario()
            .launchAndGetTrace()

        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given deletion cancelled, When deletion confirmed, Then do not throw`() = runTest {
        val traces = genAllReduce(
            environment = genAllEnvironment(
                deleteSchedule = mockk {
                    coEvery {
                        this@mockk(scheduleIds = any())
                    } returns ScheduleJobResult.Cancelled
                }
            )
        ).test()
            .givenCurrent(
                genAllUiStateSuccess(
                    schedulesDeletionConfirmation = ScheduleDeletionConfirmation.Present(
                        targetIds = setOf(ScheduleId(rawId = 1)).toNonEmptySet()
                    )
                )
            )
            .actionToDispatch(AllAction.SchedulesDeletionConfirmAnswered(confirmed = true))
            .effectScenario()
            .launchAndGetTrace()

        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given completion update failed, When item completion updated, Then throw user message`() = runTest {
        val origin = Throwable()
        val exceptionSource = genUserMessageExceptionSource()
        val traces = genAllReduce(
            environment = genAllEnvironment(
                updateScheduleCompletion = genUpdateScheduleCompletionUseCase(ScheduleJobResult.Failure(origin)),
                userMessageFactory = genUserMessageFactory(exceptionSource)
            )
        ).test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(genItemCompletionUpdated())
            .effectScenario()
            .launchAndGetTrace()

        assertUserMessageException(
            actualTraces = traces,
            expected = UserMessageException(source = exceptionSource, origin = origin)
        )
    }

    @Test
    fun `Given completion failed with user message, When item completion updated, Then throw it as is`() = runTest {
        val origin = genUserMessageException()
        val traces = genAllReduce(
            environment = genAllEnvironment(
                updateScheduleCompletion = genUpdateScheduleCompletionUseCase(ScheduleJobResult.Failure(origin)),
                userMessageFactory = genUserMessageFactory(
                    genUserMessageExceptionSource(message = null, priority = null)
                )
            )
        ).test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(genItemCompletionUpdated())
            .effectScenario()
            .launchAndGetTrace()

        assertThat(traces.errors(), equalTo(listOf<Throwable>(origin)))
    }

    @Test
    fun `Given completion update retrying, When item completion updated, Then do not throw`() = runTest {
        val traces = genAllReduce(
            environment = genAllEnvironment(
                updateScheduleCompletion = genUpdateScheduleCompletionUseCase(ScheduleJobResult.Retrying)
            )
        ).test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(genItemCompletionUpdated())
            .effectScenario()
            .launchAndGetTrace()

        assertThat(traces.errors(), equalTo(emptyList()))
    }

    @Test
    fun `Given completion update cancelled, When item completion updated, Then do not throw`() = runTest {
        val traces = genAllReduce(
            environment = genAllEnvironment(
                updateScheduleCompletion = genUpdateScheduleCompletionUseCase(ScheduleJobResult.Cancelled)
            )
        ).test()
            .givenCurrent(genAllUiStateSuccess())
            .actionToDispatch(genItemCompletionUpdated())
            .effectScenario()
            .launchAndGetTrace()

        assertThat(traces.errors(), equalTo(emptyList()))
    }
}

private fun genAllReduce(environment: AllEnvironment = genAllEnvironment()): AllReduce = AllReduce(environment)

private fun genUserSelectedSchedulesStore(
    selectedIds: Set<ScheduleId>
): UserSelectedSchedulesStore = UserSelectedSchedulesStore().apply { replace(selectedIds) }

private fun genUncompletedAndCompletedResources(
): Pair<List<UserScheduleListResource>, List<UserScheduleListResource>> {
    val uncompleted = (1..3).map { index ->
        genUserScheduleListResource(
            schedule = genScheduleListResource(id = ScheduleId(rawId = index.toLong()), isComplete = false)
        )
    }
    val completed = (4..6).map { index ->
        genUserScheduleListResource(
            schedule = genScheduleListResource(id = ScheduleId(rawId = index.toLong()), isComplete = true)
        )
    }
    return uncompleted to completed
}

private fun genUserScheduleListResourcesWith(selectedFlags: List<Boolean>): List<UserScheduleListResource> =
    selectedFlags.mapIndexed { index, selected ->
        genUserScheduleListResource(
            schedule = genScheduleListResource(id = ScheduleId(rawId = index.toLong() + 1)),
            selected = selected
        )
    }

private fun genScheduleEditSubmitted(id: ScheduleId): AllAction.ScheduleEditSubmitted =
    AllAction.ScheduleEditSubmitted(
        id = id,
        title = genNonBlankString(),
        note = genNonBlankString(),
        tagNames = setOf("tag".toNonBlankString())
    )

private fun List<LaunchedTrace<AllAction, AllUiState, *, *>>.dispatchedActions(): List<AllAction> =
    mapNotNull { (it as? LaunchedTrace.ActionDispatched)?.action }

private fun List<LaunchedTrace<*, *, *, *>>.errors(): List<Throwable> =
    mapNotNull { (it as? LaunchedTrace.Error)?.throwable }

private fun genUserMessageFactory(
    exceptionSource: UserMessageExceptionSource
): UserMessageFactory = mockk {
    every { createExceptionSource() } returns exceptionSource
}

private fun genUpdateScheduleCompletionUseCase(result: ScheduleJobResult): UpdateScheduleCompletionUseCase = mockk {
    coEvery { this@mockk(scheduleId = any(), targetCompleted = any()) } returns result
}

private fun genItemCompletionUpdated(): AllAction.ItemCompletionUpdated = AllAction.ItemCompletionUpdated(
    scheduleId = ScheduleId(rawId = genInt().toLong()),
    targetCompleted = genBoolean()
)

private fun assertUserMessageException(
    actualTraces: List<LaunchedTrace<*, *, *, *>>,
    expected: UserMessageException
) {
    val actual = actualTraces.errors().single() as UserMessageException
    assertThat(actual.origin, sameInstance(expected.origin))
    assertThat(actual.userMessage, equalTo(expected.userMessage))
}
