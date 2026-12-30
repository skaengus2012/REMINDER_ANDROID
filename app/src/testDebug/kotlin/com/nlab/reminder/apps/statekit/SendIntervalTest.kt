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
class SendIntervalTest {
    @Test
    fun `Given max refresh rate, When interval calculated, Then it is one frame in millis`() {
        assertThat(sendIntervalMillisOf(60f), equalTo(16L))
        assertThat(sendIntervalMillisOf(90f), equalTo(11L))
        assertThat(sendIntervalMillisOf(120f), equalTo(8L))
    }

    @Test
    fun `Given unknown refresh rate, When interval calculated, Then it is the one of 60Hz`() {
        assertThat(sendIntervalMillisOf(null), equalTo(16L))
        assertThat(sendIntervalMillisOf(0f), equalTo(16L))
    }
}
