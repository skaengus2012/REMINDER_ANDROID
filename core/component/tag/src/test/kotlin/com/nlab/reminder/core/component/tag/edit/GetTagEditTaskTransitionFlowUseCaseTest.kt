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
    fun `Given not changed task, When invoke, Then emit success only`() = runTest {
        // given
        val state = genTagEditState()
        val task = TagEditTask(state)
        val expectedEvents = listOf(TagEditTaskEvent.Finished(Result.success(Unit)))

        // when
        val actualEvents = mutableListOf<TagEditTaskEvent>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualEvents)
        }

        // then
        assertThat(actualEvents, equalTo(expectedEvents))
    }

    @Test
    fun `Given task with next, When invoke, Then emit next and success`() = runTest {
        // given
        val current = genAwaitTaskSelectionState()
        val next = TagEditState.Processing(current)
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.success(next) }
        )
        val expectedEvents = listOf(
            TagEditTaskEvent.ApplyTransition(
                TagEditStateTransition(
                    previous = current,
                    updated = next
                )
            ),
            TagEditTaskEvent.Finished(Result.success(Unit))
        )

        // when
        val actualEvents = mutableListOf<TagEditTaskEvent>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualEvents)
        }

        // then
        assertThat(actualEvents, equalTo(expectedEvents))
    }

    @Test
    fun `Given task with next and updated, When invoke, Then emit next, updated and success`() = runTest {
        // given
        val current = genAwaitTaskSelectionState()
        val next = TagEditState.Processing(current)
        val updated = TagEditState.None
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.success(updated) }
        )
        val expectedEvents = listOf(
            TagEditTaskEvent.ApplyTransition(
                TagEditStateTransition(
                    previous = current,
                    updated = next
                )
            ),
            TagEditTaskEvent.ApplyTransition(
                TagEditStateTransition(
                    previous = next,
                    updated = updated
                )
            ),
            TagEditTaskEvent.Finished(Result.success(Unit))
        )

        // when
        val actualEvents = mutableListOf<TagEditTaskEvent>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualEvents)
        }

        // then
        assertThat(actualEvents, equalTo(expectedEvents))
    }

    /**
     * Changed: emits next, the rollback to current, then the failure.
     * Not changed: emits the failure only.
     */
    @Test
    fun `Given task with failure, When invoke, Then emit rollback before failure only if changed`() = runTest {
        val current = genAwaitTaskSelectionState()
        fun verify(next: TagEditState, expectedEvents: (cause: Throwable) -> List<TagEditTaskEvent>) {
            // given
            val throwable = RuntimeException()
            val task = TagEditTask(
                current = current,
                next = next,
                processAndGet = { Result.failure(throwable) }
            )

            // when
            val actualEvents = mutableListOf<TagEditTaskEvent>()
            backgroundScope.launch(unconfinedTestDispatcher()) {
                getTagEditTaskTransitionFlow(task).toList(actualEvents)
            }

            // then
            assertThat(actualEvents, equalTo(expectedEvents(throwable)))
        }

        val next = TagEditState.Processing(current)
        verify(
            next = next,
            expectedEvents = { cause ->
                listOf(
                    TagEditTaskEvent.ApplyTransition(TagEditStateTransition(previous = current, updated = next)),
                    TagEditTaskEvent.ApplyTransition(TagEditStateTransition(previous = next, updated = current)),
                    TagEditTaskEvent.Finished(Result.failure(cause))
                )
            }
        )
        verify(
            next = current,
            expectedEvents = { cause -> listOf(TagEditTaskEvent.Finished(Result.failure(cause))) }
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
            val expectedEvents = listOf(
                TagEditTaskEvent.ApplyTransition(TagEditStateTransition(previous = current, updated = next)),
                TagEditTaskEvent.ApplyTransition(TagEditStateTransition(previous = next, updated = expectedRestored)),
                TagEditTaskEvent.Finished(Result.failure(throwable))
            )

            // when
            val actualEvents = mutableListOf<TagEditTaskEvent>()
            backgroundScope.launch(unconfinedTestDispatcher()) {
                getTagEditTaskTransitionFlow(task).toList(actualEvents)
            }

            // then
            assertThat(actualEvents, equalTo(expectedEvents))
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
