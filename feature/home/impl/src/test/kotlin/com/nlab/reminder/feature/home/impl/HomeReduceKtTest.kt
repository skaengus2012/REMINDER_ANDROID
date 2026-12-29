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

package com.nlab.reminder.feature.home.impl

import com.nlab.reminder.core.component.tag.edit.ProcessTagEditTaskUseCase
import com.nlab.reminder.core.component.tag.edit.TagEditState
import com.nlab.reminder.core.component.tag.edit.TagEditStateMachine
import com.nlab.reminder.core.component.tag.edit.TagEditStep
import com.nlab.reminder.core.component.tag.edit.TagEditStepTransition
import com.nlab.reminder.core.component.tag.edit.TagEditTask
import com.nlab.reminder.core.component.tag.edit.TagEditTaskEvent
import com.nlab.reminder.core.component.tag.edit.genTagEditState
import com.nlab.reminder.core.component.tag.edit.genTagEditStepExcludeTypeOf
import com.nlab.reminder.core.component.tag.edit.genTagEditStepTypeOf
import com.nlab.reminder.core.component.usermessage.UserMessageException
import com.nlab.reminder.core.component.usermessage.UserMessageExceptionSource
import com.nlab.reminder.core.component.usermessage.genUserMessageExceptionSource
import com.nlab.reminder.core.data.model.genTag
import com.nlab.reminder.core.data.model.genTags
import com.nlab.statekit.test.reduce.LaunchedTrace
import com.nlab.statekit.test.reduce.expectedNotChanged
import com.nlab.statekit.test.reduce.test
import com.nlab.testkit.faker.genBothify
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
<<<<<<< HEAD
import io.mockk.verify
=======
import io.mockk.slot
>>>>>>> origin/feature/issue1006
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class HomeReduceKtTest {
    @Test
    fun `Given loading, When stateSynced received, Then become Success without reconcile`() = runTest {
        val tagEditStateMachine: TagEditStateMachine = mockk()
        genHomeReduce(environment = genHomeEnvironment(tagEditStateMachine = tagEditStateMachine)).test()
            .givenCurrent(HomeUiState.Loading)
            .actionToDispatch(genHomeActionStateSynced())
            .transitionScenario()
            .expectedNextState {
                HomeUiState.Success(
                    todayScheduleCount = action.todaySchedulesCount,
                    timetableScheduleCount = action.timetableSchedulesCount,
                    allScheduleCount = action.allSchedulesCount,
                    tags = action.sortedTags,
                    tagEditState = TagEditState.initial(step = TagEditStep.None)
                )
            }
        verify(exactly = 0) { tagEditStateMachine.reconcile(any(), any()) }
    }

    @Test
    fun `Given success, When stateSynced received, Then update fields with reconciled tagEditState`() = runTest {
        val current = genHomeUiStateSuccess(
            tagEditState = genTagEditState(genTagEditStepExcludeTypeOf<TagEditStep.None>())
        )
        val action = genHomeActionStateSynced()
        genHomeReduce(
            environment = genHomeEnvironment(tagEditStateMachine = mockk {
                every { reconcile(current.tagEditState.step, action.sortedTags) } returns TagEditStep.None
            })
        ).test()
            .givenCurrent(current)
            .actionToDispatch(action)
            .transitionScenario()
            .expectedNextState {
                HomeUiState.Success(
                    todayScheduleCount = action.todaySchedulesCount,
                    timetableScheduleCount = action.timetableSchedulesCount,
                    allScheduleCount = action.allSchedulesCount,
                    tags = action.sortedTags,
                    tagEditState = current.tagEditState.transition { TagEditStep.None },
                )
            }
    }

    @Test
    fun `Given success, step matches expected, When CAS invoked, Then update state`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        genHomeReduce().test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(
                HomeAction.CompareAndSetTagEditStep(
                    expectedStep = currentTagEditStep,
                    newStep = nextTagEditStep
                )
            )
            .transitionScenario()
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given success, step does not match expected, When CAS invoked, Then don't update state`() = runTest {
        val currentTagEditStep = genTagEditStepTypeOf<TagEditStep.Rename>()
        genHomeReduce().test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(
                HomeAction.CompareAndSetTagEditStep(
                    expectedStep = TagEditStep.None,
                    newStep = genTagEditStepTypeOf<TagEditStep.Delete>()
                )
            )
            .transitionScenario()
            .expectedNotChanged()
    }

    @Test
    fun `Given success, When tag long clicked, Then update by stateMachine result`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        val tag = genTag()
        genHomeReduce(
            environment = genHomeEnvironment(tagEditStateMachine = mockk {
                every { startEditing(currentTagEditStep, tag) } returns nextTagEditStep
            })
        ).test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(HomeAction.TagLongClicked(tag))
            .transitionScenario()
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given delete, When tag long clicked, Then don't update state`() = runTest {
        val deleteStep = genTagEditStepTypeOf<TagEditStep.Delete>()
        val tag = genTag()
        genHomeReduce(
            environment = genHomeEnvironment(tagEditStateMachine = mockk {
                every { startEditing(deleteStep, tag) } returns deleteStep
            })
        ).test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(deleteStep)))
            .actionToDispatch(HomeAction.TagLongClicked(tag))
            .transitionScenario()
            .expectedNotChanged()
    }

    @Test
    fun `Given success, rename starting success, When start rename, Then update state`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        val task = mockk<TagEditTask>()
        genHomeReduce(
            environment = genHomeEnvironment(
                tagEditStateMachine = mockk {
                    every { startRename(currentTagEditStep) } returns task
                },
                processTagEditTask = genProcessTagEditTaskUseCase(
                    task = task,
                    previous = currentTagEditStep,
                    updated = nextTagEditStep
                )
            )
        ).test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(HomeAction.TagRenameRequestClicked)
            .transitionScenario(dispatchWithEffect = true)
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given success, When rename input ready, Then update by stateMachine result`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        genHomeReduce(
            environment = genHomeEnvironment(tagEditStateMachine = mockk {
                every { readyRenameInput(currentTagEditStep) } returns nextTagEditStep
            })
        ).test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(HomeAction.TagRenameInputReady)
            .transitionScenario()
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given success, When rename inputted, Then update by stateMachine result`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        val input = genBothify()
        val tagEditStateMachine: TagEditStateMachine = mockk {
            every { changeRenameText(currentTagEditStep, input) } returns nextTagEditStep
        }
        genHomeReduce(environment = genHomeEnvironment(tagEditStateMachine = tagEditStateMachine)).test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(HomeAction.TagRenameInputted(input))
            .transitionScenario()
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given success, update name success, When confirm rename, Then update state`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        val compareTags = genTags().toList()
        val task = mockk<TagEditTask>()
        genHomeReduce(
            environment = genHomeEnvironment(
                tagEditStateMachine = mockk {
                    every { tryUpdateName(currentTagEditStep, compareTags) } returns task
                },
                processTagEditTask = genProcessTagEditTaskUseCase(
                    task = task,
                    previous = currentTagEditStep,
                    updated = nextTagEditStep
                )
            )
        ).test()
            .givenCurrent(genHomeUiStateSuccess(tags = compareTags, tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(HomeAction.TagRenameConfirmClicked)
            .transitionScenario(dispatchWithEffect = true)
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given success, merge success, When replace confirmed, Then update state`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        val task = mockk<TagEditTask>()
        genHomeReduce(
            environment = genHomeEnvironment(
                tagEditStateMachine = mockk {
                    every { merge(currentTagEditStep) } returns task
                },
                processTagEditTask = genProcessTagEditTaskUseCase(
                    task = task,
                    previous = currentTagEditStep,
                    updated = nextTagEditStep
                )
            )
        ).test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(HomeAction.TagReplaceConfirmClicked)
            .transitionScenario(dispatchWithEffect = true)
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given success, When replace canceled, Then update by stateMachine result`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        val tagEditStateMachine: TagEditStateMachine = mockk {
            every { cancelMerge(currentTagEditStep) } returns nextTagEditStep
        }
        genHomeReduce(environment = genHomeEnvironment(tagEditStateMachine = tagEditStateMachine)).test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(HomeAction.TagReplaceCancelClicked)
            .transitionScenario()
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given success, start delete success, When start delete, Then update state`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        val task = mockk<TagEditTask>()
        genHomeReduce(
            environment = genHomeEnvironment(
                tagEditStateMachine = mockk {
                    every { startDelete(currentTagEditStep) } returns task
                },
                processTagEditTask = genProcessTagEditTaskUseCase(
                    task = task,
                    previous = currentTagEditStep,
                    updated = nextTagEditStep
                )
            )
        ).test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(HomeAction.TagDeleteRequestClicked)
            .transitionScenario(dispatchWithEffect = true)
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given success, delete success, When confirm delete, Then update state`() = runTest {
        val (currentTagEditStep, nextTagEditStep) = genCurrentAndNextTagEditStep()
        val task = mockk<TagEditTask>()
        genHomeReduce(
            environment = genHomeEnvironment(
                tagEditStateMachine = mockk {
                    every { delete(currentTagEditStep) } returns task
                },
                processTagEditTask = genProcessTagEditTaskUseCase(
                    task = task,
                    previous = currentTagEditStep,
                    updated = nextTagEditStep
                )
            )
        ).test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(currentTagEditStep)))
            .actionToDispatch(HomeAction.TagDeleteConfirmClicked)
            .transitionScenario(dispatchWithEffect = true)
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { nextTagEditStep }) }
    }

    @Test
    fun `Given success, delete failed, When confirm delete, Then throw user err`() = runTest {
        val userMessageExceptionSource = genUserMessageExceptionSource()
        val expectedUserMessageException = UserMessageException(
            source = userMessageExceptionSource,
            origin = Throwable()
        )
        val task = mockk<TagEditTask>()
        val traces = genHomeReduce(
            environment = genHomeEnvironment(
                tagEditStateMachine = mockk {
                    every { delete(any()) } returns task
                },
                processTagEditTask = genProcessTagEditTaskUseCase(
                    task = task,
                    throwable = expectedUserMessageException,
                    exceptionSource = userMessageExceptionSource
                )
            ))
            .test()
            .givenCurrent(genHomeUiStateSuccess())
            .actionToDispatch(HomeAction.TagDeleteConfirmClicked)
            .effectScenario()
            .launchAndGetTrace()
        assertUserMessageException(
            actualTraces = traces,
            expectedUserMessageException = expectedUserMessageException,
        )
    }

    /**
     * Each transition must be dispatched when it is handed over. If they were dispatched after the task is processed, the
     * failure would discard the rollback.
     */
    @Test
    fun `Given success, task failed after transitions, When confirm delete, Then dispatch transitions`() = runTest {
        val delete = genTagEditStepTypeOf<TagEditStep.Delete>()
        val processing = genTagEditStepTypeOf<TagEditStep.Processing>()
        val task = mockk<TagEditTask>()
        val traces = genHomeReduce(
            environment = genHomeEnvironment(
                tagEditStateMachine = mockk {
                    every { delete(delete) } returns task
                },
                processTagEditTask = mockk {
                    val applyTransition = slot<suspend (TagEditStepTransition) -> Unit>()
                    coEvery { this@mockk(task, capture(applyTransition)) } coAnswers {
                        applyTransition.captured(TagEditStepTransition(previous = delete, updated = processing))
                        applyTransition.captured(TagEditStepTransition(previous = processing, updated = delete))
                        throw IllegalStateException()
                    }
                }
            )
        )
            .test()
            .givenCurrent(genHomeUiStateSuccess(tagEditState = genTagEditState(delete)))
            .actionToDispatch(HomeAction.TagDeleteConfirmClicked)
            .effectScenario()
            .launchAndGetTrace()

        assertThat(
            traces
                .filterIsInstance<LaunchedTrace.ActionDispatched<*, *, *, *>>()
                .mapNotNull { it.action as? HomeAction.CompareAndSetTagEditStep },
            equalTo(
                listOf(
                    HomeAction.CompareAndSetTagEditStep(expectedStep = delete, newStep = processing),
                    HomeAction.CompareAndSetTagEditStep(expectedStep = processing, newStep = delete)
                )
            )
        )
    }

    @Test
    fun `Given success with not none tagEditState, When tag Edit cancel clicked, Then update to none`() = runTest {
        genHomeReduce().test()
            .givenCurrent(
                genHomeUiStateSuccess(
                    tagEditState = genTagEditState(genTagEditStepExcludeTypeOf<TagEditStep.None>())
                )
            )
            .actionToDispatch(HomeAction.TagEditCancelClicked)
            .transitionScenario()
            .expectedNextState { current.copy(tagEditState = current.tagEditState.transition { TagEditStep.None }) }
    }
}

private fun genHomeReduce(environment: HomeEnvironment = genHomeEnvironment()): HomeReduce = HomeReduce(environment)

private fun genCurrentAndNextTagEditStep(): Pair<TagEditStep, TagEditStep> {
    val currentTagEditStep = genTagEditStepTypeOf<TagEditStep.None>()
    val nextTagEditStep = genTagEditStepExcludeTypeOf(currentTagEditStep::class)
    return currentTagEditStep to nextTagEditStep
}

private fun genProcessTagEditTaskUseCase(
    task: TagEditTask,
    previous: TagEditStep,
    updated: TagEditStep
): ProcessTagEditTaskUseCase = ProcessTagEditTaskUseCase(
    getTagEditTaskTransitionFlow = mockk {
        every { this@mockk(task) } returns flowOf(
            TagEditTaskEvent.ApplyTransition(
                TagEditStepTransition(previous, updated)
            ),
            TagEditTaskEvent.Finished(Result.success(Unit))
        )
    },
    userMessageFactory = mockk()
)

private fun genProcessTagEditTaskUseCase(
    task: TagEditTask,
    throwable: Throwable,
    exceptionSource: UserMessageExceptionSource
): ProcessTagEditTaskUseCase = ProcessTagEditTaskUseCase(
    getTagEditTaskTransitionFlow = mockk {
        every { this@mockk(task) } returns flowOf(TagEditTaskEvent.Finished(Result.failure(throwable)))
    },
    userMessageFactory = mockk {
        every { createExceptionSource() } returns exceptionSource
    }
)

private fun assertUserMessageException(
    actualTraces: List<LaunchedTrace<*, *, *, *>>,
    expectedUserMessageException: UserMessageException,
) {
    val actualUserMessageException = actualTraces
        .mapNotNull { it as? LaunchedTrace.Error }
        .firstNotNullOf { it.throwable as? UserMessageException }
    assertThat(
        actualUserMessageException.origin,
        sameInstance(expectedUserMessageException.origin)
    )
    assertThat(
        actualUserMessageException.userMessage,
        equalTo(expectedUserMessageException.userMessage)
    )
}
