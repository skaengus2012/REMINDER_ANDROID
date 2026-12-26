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
     * Changed: emits next, the rollback to current, then the failure.
     * Not changed: emits the failure only.
     */
    @Test
    fun `Given task with failure, When invoke, Then emit rollback before failure only if changed`() = runTest {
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
                    TagEditTaskResult.Changed(TagEditStateTransition(previous = next, updated = current)),
                    TagEditTaskResult.Failed(cause)
                )
            }
        )
        verify(
            next = current,
            expectedResults = { cause -> listOf(TagEditTaskResult.Failed(cause)) }
        )
    }

    @Test
    fun `Given failed task, When invoke, Then rollback depends on the current state`() = runTest {
        fun verify(current: TagEditState, next: TagEditState, expectedRestored: TagEditState) {
            // given
            val throwable = RuntimeException()
            val task = TagEditTask(
                current = current,
                next = next,
                processAndGet = { Result.failure(throwable) }
            )
            val expectedResults = listOf(
                TagEditTaskResult.Changed(TagEditStateTransition(previous = current, updated = next)),
                TagEditTaskResult.Changed(TagEditStateTransition(previous = next, updated = expectedRestored)),
                TagEditTaskResult.Failed(throwable)
            )

            // when
            val actualResults = mutableListOf<TagEditTaskResult>()
            backgroundScope.launch(unconfinedTestDispatcher()) {
                getTagEditTaskTransitionFlow(task).toList(actualResults)
            }

            // then
            assertThat(actualResults, equalTo(expectedResults))
        }

        val delete = genDeleteState()
        verify(
            current = delete,
            next = TagEditState.Processing(delete),
            expectedRestored = delete.copy(revision = delete.revision.next())
        )
        verify(current = TagEditState.None, next = genRenameState(), expectedRestored = TagEditState.None)
        listOf(
            genAwaitTaskSelectionState(),
            genRenameState(),
            genMergeState(),
            TagEditState.Processing(genRenameState())
        ).forEach { current -> verify(current = current, next = TagEditState.None, expectedRestored = current) }
    }
}
