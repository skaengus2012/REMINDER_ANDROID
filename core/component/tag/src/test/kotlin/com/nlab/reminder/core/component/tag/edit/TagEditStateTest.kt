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
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class TagEditStateTest {
    @Test
    fun `Given step, When created initially, Then given step with initial revision`() {
        val step = genTagEditStep()
        val state = TagEditState.initial(step)
        assertThat(state.step, equalTo(step))
        assertThat(state.revision, equalTo(Long.MIN_VALUE))
    }

    @Test
    fun `Given state, When transition to another step, Then change step and advance revision`() {
        val state = TagEditState.initial(TagEditStep.None)
        val step = genDeleteStep()
        val actualState = state.transition { step }
        assertThat(actualState.step, equalTo(step))
        assertThat(actualState.revision, equalTo(state.revision + 1))
    }

    @Test
    fun `Given state, When transition to equal step, Then keep step and advance revision`() {
        val state = TagEditState.initial(genTagEditStep())
        val actualState = state.transition { it }
        assertThat(actualState.step, equalTo(state.step))
        assertThat(actualState.revision, equalTo(state.revision + 1))
    }

    @Test
    fun `Given delete, When step comes back after processing, Then differs from the state before it`() {
        val step = genDeleteStep()
        val state = TagEditState.initial(step)
        val restored = state
            .transition { TagEditStep.Processing(step) }
            .transition { step }
        assertThat(restored.step, equalTo(state.step))
        assertThat(restored, not(equalTo(state)))
    }
}
