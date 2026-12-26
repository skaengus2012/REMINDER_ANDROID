package com.nlab.reminder.core.component.tag.edit

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.unconfinedTestDispatcher
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class GetTagEditTaskTransitionFlowUseCaseTest {
    private val getTagEditTaskTransitionFlow = GetTagEditTaskTransitionFlowUseCase()

    @Test
    fun `Given not changed task, When invoke, Then emit never`() = runTest {
        // given
        val state = genTagEditState()
        val task = TagEditTask(state)
        val expectedTransitions = emptyList<TagEditTaskResult>()

        // when
        val actualTransitions = mutableListOf<TagEditTaskResult>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualTransitions)
        }

        // then
        assertThat(actualTransitions, equalTo(expectedTransitions))
    }

    @Test
    fun `Given task with next, When invoke, Then emit one with next`() = runTest {
        // given
        val current = genAwaitTaskSelectionState()
        val next = TagEditState.Processing(current)
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.success(next) }
        )
        val expectedTransitions = listOf(
            TagEditTaskResult.Changed(
                TagEditStateTransition(
                    previous = current,
                    updated = next
                )
            )
        )

        // when
        val actualTransitions = mutableListOf<TagEditTaskResult>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualTransitions)
        }

        // then
        assertThat(actualTransitions, equalTo(expectedTransitions))
    }

    @Test
    fun `Given task with next and updated, When invoke, Then emit twice with next and updated`() = runTest {
        // given
        val current = genAwaitTaskSelectionState()
        val next = TagEditState.Processing(current)
        val updated = TagEditState.None
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.success(updated) }
        )
        val expectedTransitions = listOf(
            TagEditTaskResult.Changed(
                TagEditStateTransition(
                    previous = current,
                    updated = next
                )
            ),
            TagEditTaskResult.Changed(
                TagEditStateTransition(
                    previous = next,
                    updated = updated
                )
            )
        )

        // when
        val actualTransitions = mutableListOf<TagEditTaskResult>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualTransitions)
        }

        // then
        assertThat(actualTransitions, equalTo(expectedTransitions))
    }

    /**
     * Changed: emits next, then the failure with the rollback to current.
     * Not changed: emits the failure without a rollback.
     */
    @Test
    fun `Given task with failure, When invoke, Then emit failure with rollback only if changed`() = runTest {
        val current = genAwaitTaskSelectionState()
        fun verify(next: TagEditState, expectedResults: (cause: Throwable) -> List<TagEditTaskResult>) {
            // given
            val throwable = RuntimeException()
            val task = TagEditTask(
                current = current,
                next = next,
                processAndGet = { Result.failure(throwable) }
            )

            // when
            val actualResults = mutableListOf<TagEditTaskResult>()
            backgroundScope.launch(unconfinedTestDispatcher()) {
                getTagEditTaskTransitionFlow(task).toList(actualResults)
            }

            // then
            assertThat(actualResults, equalTo(expectedResults(throwable)))
        }

        val next = TagEditState.Processing(current)
        verify(
            next = next,
            expectedResults = { cause ->
                listOf(
                    TagEditTaskResult.Changed(TagEditStateTransition(previous = current, updated = next)),
                    TagEditTaskResult.Failed(
                        rollback = TagEditStateTransition(previous = next, updated = current),
                        cause = cause
                    )
                )
            }
        )
        verify(
            next = current,
            expectedResults = { cause -> listOf(TagEditTaskResult.Failed(rollback = null, cause = cause)) }
        )
    }

    @Test
    fun `Given delete task, When failed, Then emit failure with rollback to delete with next revision`() = runTest {
        // given
        val current = genDeleteState()
        val next = TagEditState.Processing(current)
        val throwable = RuntimeException()
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.failure(throwable) }
        )
        val expectedResults = listOf(
            TagEditTaskResult.Changed(TagEditStateTransition(previous = current, updated = next)),
            TagEditTaskResult.Failed(
                rollback = TagEditStateTransition(
                    previous = next,
                    updated = current.copy(revision = current.revision + 1)
                ),
                cause = throwable
            )
        )

        // when
        val actualResults = mutableListOf<TagEditTaskResult>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualResults)
        }

        // then
        assertThat(actualResults, equalTo(expectedResults))
    }
}
