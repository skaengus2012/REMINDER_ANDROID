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
                    updated = TagEditState.Processing(current, revision = current.revision.next())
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
        val updated = genDeleteState()
        val task = TagEditTask(
            current = current,
            next = TagEditState.Processing(current),
            processAndGet = { Result.success(updated) }
        )
        val expectedNext = TagEditState.Processing(current, revision = current.revision.next())
        val expectedEvents = listOf(
            TagEditTaskEvent.ApplyTransition(
                TagEditStateTransition(
                    previous = current,
                    updated = expectedNext
                )
            ),
            TagEditTaskEvent.ApplyTransition(
                TagEditStateTransition(
                    previous = expectedNext,
                    updated = updated.copy(revision = expectedNext.revision.next())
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
     * Changed: emits next, the rollback to current with a new revision, then the failure.
     * Not changed: emits the failure only.
     */
    @Test
    fun `Given task with failure, When invoke, Then emit rollback before failure only if changed`() = runTest {
        val current = genDeleteState()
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

        val expectedNext = TagEditState.Processing(current, revision = current.revision.next())
        val expectedRestored = current.copy(revision = expectedNext.revision.next())
        verify(
            next = TagEditState.Processing(current),
            expectedEvents = { cause ->
                listOf(
                    TagEditTaskEvent.ApplyTransition(TagEditStateTransition(current, expectedNext)),
                    TagEditTaskEvent.ApplyTransition(TagEditStateTransition(expectedNext, expectedRestored)),
                    TagEditTaskEvent.Finished(Result.failure(cause))
                )
            }
        )
        verify(
            next = current,
            expectedEvents = { cause -> listOf(TagEditTaskEvent.Finished(Result.failure(cause))) }
        )
    }
}
