package com.nlab.reminder.core.component.tag.edit

import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class TagEditTaskKtTest {
    @Test
    fun `Given any state, When create task, Then return not changed task`() = runTest {
        val step = genTagEditStep()
        val actualTask = TagEditTask(step)
        assertThat(actualTask.current, sameInstance(step))
        assertThat(actualTask.next, equalTo(step))
        assertThat(actualTask.processAndGet(), equalTo(Result.success(step)))
    }

    @Test
    fun `Given await task selection, When create task with rename, Then return not changed task`() = runTest {
        val expectedStep = genAwaitTaskSelectionStep()
        val actualTask = TagEditTask<TagEditStep.Rename>(expectedStep) { error("That should not be called") }

        assertThat(actualTask.current, sameInstance(expectedStep))
        assertThat(actualTask.next, equalTo(expectedStep))
        assertThat(actualTask.processAndGet(), equalTo(Result.success(expectedStep)))
    }

    @Test
    fun `Given rename task selection, When create task with rename, Then return matching step`() = runTest {
        val inputStep = genRenameStep()
        val expectedAfterProcessStep = TagEditStep.None
        val actualTask = TagEditTask<TagEditStep.Rename>(inputStep) {
            Result.success(expectedAfterProcessStep)
        }
        assertThat(actualTask.next, equalTo(TagEditStep.Processing(inputStep)))
        assertThat(actualTask.processAndGet(), equalTo(Result.success(expectedAfterProcessStep)))
    }
}
