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
        val expectedTransitions = emptyList<TagEditStateTransition>()

        // when
        val actualTransitions = mutableListOf<Result<TagEditStateTransition>>()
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
            Result.success(
                TagEditStateTransition(
                    previous = current,
                    updated = next
                )
            )
        )

        // when
        val actualTransitions = mutableListOf<Result<TagEditStateTransition>>()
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
            Result.success(
                TagEditStateTransition(
                    previous = current,
                    updated = next
                )
            ),
            Result.success(
                TagEditStateTransition(
                    previous = next,
                    updated = updated
                )
            )
        )

        // when
        val actualTransitions = mutableListOf<Result<TagEditStateTransition>>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualTransitions)
        }

        // then
        assertThat(actualTransitions, equalTo(expectedTransitions))
    }

    /**
     * Changed: emits next, the rollback to current, then the failure.
     * Not changed: emits the failure only.
     */
    @Test
    fun `Given task with failure, When invoke, Then emit rollback before failure only if changed`() = runTest {
        val current = genAwaitTaskSelectionState()
        fun verify(next: TagEditState, expectedSuccessTransitions: List<TagEditStateTransition>) {
            // given
            val throwable = RuntimeException()
            val task = TagEditTask(
                current = current,
                next = next,
                processAndGet = { Result.failure(throwable) }
            )
            val expectedTransitions = expectedSuccessTransitions.map { Result.success(it) } +
                Result.failure<TagEditStateTransition>(throwable)

            // when
            val actualTransitions = mutableListOf<Result<TagEditStateTransition>>()
            backgroundScope.launch(unconfinedTestDispatcher()) {
                getTagEditTaskTransitionFlow(task).toList(actualTransitions)
            }

            // then
            assertThat(actualTransitions, equalTo(expectedTransitions))
        }

        val next = TagEditState.Processing(current)
        verify(
            next = next,
            expectedSuccessTransitions = listOf(
                TagEditStateTransition(previous = current, updated = next),
                TagEditStateTransition(previous = next, updated = current)
            )
        )
        verify(next = current, expectedSuccessTransitions = emptyList())
    }

    @Test
    fun `Given task with rollback, When failed, Then emit rollback target before failure`() = runTest {
        // given
        val current = genAwaitTaskSelectionState()
        val next = TagEditState.Processing(current)
        val rollback = TagEditState.None
        val throwable = RuntimeException()
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.failure(throwable) },
            rollback = rollback
        )
        val expectedTransitions = listOf(
            Result.success(TagEditStateTransition(previous = current, updated = next)),
            Result.success(TagEditStateTransition(previous = next, updated = rollback)),
            Result.failure(throwable)
        )

        // when
        val actualTransitions = mutableListOf<Result<TagEditStateTransition>>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualTransitions)
        }

        // then
        assertThat(actualTransitions, equalTo(expectedTransitions))
    }
}
