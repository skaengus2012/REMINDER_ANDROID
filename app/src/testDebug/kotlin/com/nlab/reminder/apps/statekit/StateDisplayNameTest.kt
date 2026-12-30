/*
 * Copyright (C) 2026 The N's lab Open Source Project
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

package com.nlab.reminder.apps.statekit

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class StateDisplayNameTest {
    @Test
    fun `Given plain state, When get display name, Then class name`() {
        assertThat(stateDisplayName(PlainState(1)), equalTo("PlainState"))
    }

    @Test
    fun `Given sealed class state, When get display name, Then parent name`() {
        assertThat(stateDisplayName(Screen.Loading), equalTo("Screen"))
        assertThat(stateDisplayName(Screen.Success("", 0)), equalTo("Screen"))
    }

    @Test
    fun `Given sealed interface state, When get display name, Then root interface name`() {
        assertThat(stateDisplayName(Panel.Hidden), equalTo("Panel"))
        assertThat(stateDisplayName(Panel.Visible.Expanded(1)), equalTo("Panel"))
    }

    @Test
    fun `Given enum state, When get display name, Then enum class name`() {
        assertThat(stateDisplayName(Mode.On), equalTo("Mode"))
    }
}
