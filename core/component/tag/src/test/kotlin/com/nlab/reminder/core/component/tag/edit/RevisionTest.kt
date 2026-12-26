package com.nlab.reminder.core.component.tag.edit

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class RevisionTest {
    @Test
    fun `When created without value, Then starts from the minimum`() {
        assertThat(Revision(), equalTo(Revision(Long.MIN_VALUE)))
    }

    @Test
    fun `Given revision, When next, Then increased by one`() {
        // beyond the Int range
        val value = Int.MAX_VALUE.toLong()
        assertThat(Revision(value).next(), equalTo(Revision(value + 1)))
    }
}
