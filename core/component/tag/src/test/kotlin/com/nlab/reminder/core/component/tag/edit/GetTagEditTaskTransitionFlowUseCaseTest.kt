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
        val next = TagEditState.Processing(current, revision = current.revision.next())
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.success(next) }
        )
        val expectedEvents = listOf(
            TagEditTaskEvent.ApplyTransition(TagEditStateTransition(previous = current, updated = next)),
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
        val next = TagEditState.Processing(current, revision = current.revision.next())
        val updated = genDeleteState()
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.success(updated) }
        )
        val expectedEvents = listOf(
            TagEditTaskEvent.ApplyTransition(TagEditStateTransition(previous = current, updated = next)),
            TagEditTaskEvent.ApplyTransition(TagEditStateTransition(previous = next, updated = updated)),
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
    fun `Given not changed task with failure, When invoke, Then emit failure only`() = runTest {
        // given
        val state = genTagEditState()
        val throwable = RuntimeException()
        val task = TagEditTask(
            current = state,
            next = state,
            processAndGet = { Result.failure(throwable) }
        )

        // when
        val actualEvents = mutableListOf<TagEditTaskEvent>()
        backgroundScope.launch(unconfinedTestDispatcher()) {
            getTagEditTaskTransitionFlow(task).toList(actualEvents)
        }

        // then
        assertThat(actualEvents, equalTo(listOf(TagEditTaskEvent.Finished(Result.failure(throwable)))))
    }

    @Test
    fun `Given changed task with failure, When invoke, Then emit rollback with next revision before failure`() = runTest {
        fun <T : TagEditState> verify(current: T, copyWith: T.(Revision) -> TagEditState) {
            // given
            val throwable = RuntimeException()
            val next = TagEditState.Processing(genRenameState(), revision = current.revision.next())
            val task = TagEditTask(
                current = current,
                next = next,
                processAndGet = { Result.failure(throwable) }
            )
            val expectedRestored = current.copyWith(next.revision.next())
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

        verify(genNoneState()) { copy(revision = it) }
        verify(genAwaitTaskSelectionState()) { copy(revision = it) }
        verify(genRenameState()) { copy(revision = it) }
        verify(genMergeState()) { copy(revision = it) }
        verify(genDeleteState()) { copy(revision = it) }
        genMergeState().let { merge ->
            verify(TagEditState.Processing(merge, revision = genRevision())) { TagEditState.Processing(merge, revision = it) }
        }
    }
}
