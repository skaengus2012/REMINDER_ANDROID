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

package com.nlab.reminder.core.component.usermessage

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class ShowUserMessageForDurationKtTest {
    @Test
    fun `Given show returning at once, When showUserMessageForDuration, Then message is shown and returns after the duration`() = runTest {
        // given
        var shownCount = 0
        var returned = false

        // when
        launch {
            showUserMessageForDuration(displayDurationMillis = DURATION) { shownCount++ }
            returned = true
        }
        runCurrent()
        val returnedBeforeDuration = returned
        advanceTimeBy(DURATION)
        runCurrent()

        // then
        assertThat(shownCount, equalTo(1))
        assertThat(returnedBeforeDuration, equalTo(false))
        assertThat(returned, equalTo(true))
    }

    @Test
    fun `Given messages shown one after another, When showUserMessageForDuration, Then next one is shown after the duration`() = runTest {
        // given
        val shownTimes = mutableListOf<Pair<String, Long>>()

        // when
        listOf("first", "second").forEach { message ->
            showUserMessageForDuration(displayDurationMillis = DURATION) { shownTimes += message to currentTime }
        }

        // then
        assertThat(shownTimes, equalTo(listOf("first" to 0L, "second" to DURATION)))
    }

    private companion object {
        const val DURATION = 2_000L
    }
}
