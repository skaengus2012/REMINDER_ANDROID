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
        val state = genTagEditState()
        val actualTask = TagEditTask(state)
        assertThat(actualTask.current, sameInstance(state))
        assertThat(actualTask.next, equalTo(state))
        assertThat(actualTask.processAndGet(), equalTo(Result.success(state)))
    }

    @Test
    fun `Given await task selection, When create task with rename, Then return not changed task`() = runTest {
        val expectedState = genAwaitTaskSelectionState()
        val actualTask = TagEditTask<TagEditState.Rename>(expectedState) { _, _ -> error("That should not be called") }

        assertThat(actualTask.current, sameInstance(expectedState))
        assertThat(actualTask.next, equalTo(expectedState))
        assertThat(actualTask.processAndGet(), equalTo(Result.success(expectedState)))
    }

    @Test
    fun `Given rename task selection, When create task with rename, Then return matching state`() = runTest {
        val inputState = genRenameState()
        val expectedProcessing = TagEditState.Processing(inputState, revision = inputState.revision.next())
        val expectedAfterProcessState = inputState.copy(revision = expectedProcessing.revision.next())
        val actualTask = TagEditTask<TagEditState.Rename>(inputState) { state, revision ->
            Result.success(state.copy(revision = revision))
        }
        assertThat(actualTask.next, equalTo(expectedProcessing))
        assertThat(actualTask.processAndGet(), equalTo(Result.success(expectedAfterProcessState)))
    }
}
