/*
 * Copyright (C) 2024 The N's lab Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.nlab.reminder.core.component.tag.edit

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.not
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class TagEditStateTest {
    @Test
    fun `When created initially, Then none with initial revision`() {
        val state = TagEditState.initial()
        assertThat(state.step, equalTo(TagEditStep.None))
        assertThat(state.revision, equalTo(Revision.initial()))
    }

    @Test
    fun `Given state, When transition to another step, Then change step and advance revision`() {
        val state = TagEditState.initial()
        val step = genDeleteStep()
        val actualState = state.transition { step }
        assertThat(actualState.step, equalTo(step))
        assertThat(actualState.revision, equalTo(state.revision.next()))
    }

    @Test
    fun `Given state, When transition to equal step, Then return same state`() {
        val state = TagEditState.initial().transition { genRenameStep() }
        val actualState = state.transition { (it as TagEditStep.Rename).copy() }
        assertThat(actualState, sameInstance(state))
    }

    @Test
    fun `Given delete, When step comes back after processing, Then differs from the state before it`() {
        val step = genDeleteStep()
        val state = TagEditState.initial().transition { step }
        val restored = state
            .transition { TagEditStep.Processing(step) }
            .transition { step }
        assertThat(restored.step, equalTo(state.step))
        assertThat(restored, not(equalTo(state)))
    }
}
