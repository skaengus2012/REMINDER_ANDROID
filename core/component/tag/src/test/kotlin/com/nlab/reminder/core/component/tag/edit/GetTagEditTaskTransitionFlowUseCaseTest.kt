package com.nlab.reminder.core.component.tag.edit

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class GetTagEditTaskTransitionFlowUseCaseTest {
    @Test
    fun `Given not changed task, When invoke, Then emit success only`() = runTest {
        // given
        val step = genTagEditStep()
        val task = TagEditTask(step)
        val expectedEvents = listOf(TagEditTaskEvent.Finished(Result.success(Unit)))

        // when
        val actualEvents = collectEvents(task)

        // then
        assertThat(actualEvents, equalTo(expectedEvents))
    }

    @Test
    fun `Given task with next, When invoke, Then emit next and success`() = runTest {
        // given
        val current = genAwaitTaskSelectionStep()
        val next = TagEditStep.Processing(current)
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.success(next) }
        )
        val expectedEvents = listOf(
            TagEditTaskEvent.ApplyTransition(TagEditStepTransition(previous = current, updated = next)),
            TagEditTaskEvent.Finished(Result.success(Unit))
        )

        // when
        val actualEvents = collectEvents(task)

        // then
        assertThat(actualEvents, equalTo(expectedEvents))
    }

    @Test
    fun `Given task with next and updated, When invoke, Then emit next, updated and success`() = runTest {
        // given
        val current = genAwaitTaskSelectionStep()
        val next = TagEditStep.Processing(current)
        val updated = genDeleteStep()
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.success(updated) }
        )
        val expectedEvents = listOf(
            TagEditTaskEvent.ApplyTransition(TagEditStepTransition(previous = current, updated = next)),
            TagEditTaskEvent.ApplyTransition(TagEditStepTransition(previous = next, updated = updated)),
            TagEditTaskEvent.Finished(Result.success(Unit))
        )

        // when
        val actualEvents = collectEvents(task)

        // then
        assertThat(actualEvents, equalTo(expectedEvents))
    }

    @Test
    fun `Given not changed task with failure, When invoke, Then emit failure only`() = runTest {
        // given
        val step = genTagEditStep()
        val throwable = RuntimeException()
        val task = TagEditTask(
            current = step,
            next = step,
            processAndGet = { Result.failure(throwable) }
        )
        val expectedEvents = listOf(TagEditTaskEvent.Finished(Result.failure(throwable)))

        // when
        val actualEvents = collectEvents(task)

        // then
        assertThat(actualEvents, equalTo(expectedEvents))
    }

    @Test
    fun `Given changed task with failure, When invoke, Then emit rollback before failure`() = runTest {
        // given
        val current = genDeleteStep()
        val next = TagEditStep.Processing(current)
        val throwable = RuntimeException()
        val task = TagEditTask(
            current = current,
            next = next,
            processAndGet = { Result.failure(throwable) }
        )
        val expectedEvents = listOf(
            TagEditTaskEvent.ApplyTransition(TagEditStepTransition(previous = current, updated = next)),
            TagEditTaskEvent.ApplyTransition(TagEditStepTransition(previous = next, updated = current)),
            TagEditTaskEvent.Finished(Result.failure(throwable))
        )

        // when
        val actualEvents = collectEvents(task)

        // then
        assertThat(actualEvents, equalTo(expectedEvents))
    }

    private suspend fun collectEvents(task: TagEditTask): List<TagEditTaskEvent> {
        val getTagEditTaskTransitionFlow = GetTagEditTaskTransitionFlowUseCase()
        return getTagEditTaskTransitionFlow(task).toList()
    }
}
