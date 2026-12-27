package com.nlab.reminder.core.component.tag.edit

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.not
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class RevisionTest {
    @Test
    fun `When created initially, Then always equal`() {
        assertThat(Revision.initial(), equalTo(Revision.initial()))
    }

    @Test
    fun `Given revision, When next, Then differs from every previous one`() {
        val first = Revision.initial()
        val second = first.next()
        val third = second.next()
        assertThat(second, not(equalTo(first)))
        assertThat(third, not(equalTo(first)))
        assertThat(third, not(equalTo(second)))
    }

    @Test
    fun `Given equal revisions, When next, Then equal`() {
        assertThat(Revision.initial().next(), equalTo(Revision.initial().next()))
    }
}
