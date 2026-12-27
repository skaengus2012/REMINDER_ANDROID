package com.nlab.reminder.core.component.tag.edit

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class TagEditStateTest {
    @Test
    fun `Given different states, When transition, Then return target with next revision of the source`() {
        val current = genRenameState().copy(revision = Revision.initial().next())
        val expectedRevision = current.revision.next()
        val selection = genAwaitTaskSelectionState()
        val rename = genRenameState()
        val merge = genMergeState()
        val delete = genDeleteState()

        listOf(
            selection to selection.copy(revision = expectedRevision),
            rename to rename.copy(revision = expectedRevision),
            merge to merge.copy(revision = expectedRevision),
            delete to delete.copy(revision = expectedRevision),
            TagEditState.Processing(delete) to TagEditState.Processing(delete, revision = expectedRevision)
        ).forEach { (target, expected) ->
            assertThat(current.transitionTo(target), equalTo(expected))
        }
    }

    @Test
    fun `Given any state, When transition to none, Then return none with the initial revision`() {
        val actual = genDeleteState().copy(revision = Revision.initial().next()).transitionTo(TagEditState.None)
        assertThat(actual, equalTo(TagEditState.None))
        assertThat(actual.revision, equalTo(Revision.initial()))
    }

    @Test
    fun `Given same state, When transition, Then return the source`() {
        val current = genTagEditState()
        assertThat(current.transitionTo(current), sameInstance(current))
    }
}
