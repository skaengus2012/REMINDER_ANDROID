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

package com.nlab.reminder.core.component.schedulelist.content

import com.nlab.reminder.core.component.schedulelist.ui.content.CompletionUpdate
import com.nlab.reminder.core.data.model.ScheduleId
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

/**
 * @author Thalys
 */
class ScheduleListCompletionToggleTest {
    @Test
    fun `Given an open key, When passed, Then it passes and the key closes`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)

        assertThat(gate.tryPass(ID_1), equalTo(true))
        assertThat(gate.tryPass(ID_1), equalTo(false))
    }

    @Test
    fun `Given a passed key, When the window is not over, Then it stays closed`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)
        gate.tryPass(ID_1)

        advanceTimeBy(WINDOW - 1.milliseconds)
        runCurrent()

        assertThat(gate.tryPass(ID_1), equalTo(false))
    }

    @Test
    fun `Given a passed key, When the window is over, Then it passes again`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)
        gate.tryPass(ID_1)

        advanceTimeBy(WINDOW)
        runCurrent()

        assertThat(gate.tryPass(ID_1), equalTo(true))
    }

    @Test
    fun `Given a dropped pass in the window, When the first window is over, Then it passes`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)
        gate.tryPass(ID_1)
        advanceTimeBy(400.milliseconds)
        runCurrent()
        gate.tryPass(ID_1)

        advanceTimeBy(100.milliseconds)
        runCurrent()

        assertThat(gate.tryPass(ID_1), equalTo(true))
    }

    @Test
    fun `Given a closed key, When another key passed, Then the other key passes`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)
        gate.tryPass(ID_1)

        assertThat(gate.tryPass(ID_2), equalTo(true))
    }

    @Test
    fun `Given a custom window, When the window is over, Then it passes again`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope, window = 50.milliseconds)
        gate.tryPass(ID_1)

        advanceTimeBy(50.milliseconds)
        runCurrent()

        assertThat(gate.tryPass(ID_1), equalTo(true))
    }

    @Test
    fun `Given a closed key, When the scope is cancelled, Then the key opens again`() = runTest {
        val scope = CoroutineScope(coroutineContext + Job())
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = scope)
        gate.tryPass(ID_1)

        scope.cancel()
        runCurrent()

        assertThat(gate.tryPass(ID_1), equalTo(true))
    }

    @Test
    fun `Given a cancelled scope, When passed, Then it passes and the key stays open`() = runTest {
        val scope = CoroutineScope(coroutineContext + Job())
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = scope)
        scope.cancel()

        assertThat(gate.tryPass(ID_1), equalTo(true))
        assertThat(gate.tryPass(ID_1), equalTo(true))
    }

    @Test
    fun `Given not in selection mode, When toggled, Then the update is sent`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)
        val sent = mutableListOf<CompletionUpdate>()
        val update = CompletionUpdate(id = ID_1, targetCompleted = true)

        toggleScheduleListCompletion(update, selectionMode = false, gate = gate, updateCompletion = { sent += it })

        assertThat(sent, equalTo(listOf(update)))
    }

    @Test
    fun `Given selection mode, When toggled, Then nothing is sent and the window is not used`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)
        val sent = mutableListOf<CompletionUpdate>()
        val update = CompletionUpdate(id = ID_1, targetCompleted = true)

        toggleScheduleListCompletion(update, selectionMode = true, gate = gate, updateCompletion = { sent += it })
        assertThat(sent, equalTo(emptyList()))

        toggleScheduleListCompletion(update, selectionMode = false, gate = gate, updateCompletion = { sent += it })
        assertThat(sent, equalTo(listOf(update)))
    }

    @Test
    fun `Given two toggles within the window, When toggled, Then only the first is sent`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)
        val sent = mutableListOf<CompletionUpdate>()
        val first = CompletionUpdate(id = ID_1, targetCompleted = true)
        val second = CompletionUpdate(id = ID_1, targetCompleted = false)

        toggleScheduleListCompletion(first, selectionMode = false, gate = gate, updateCompletion = { sent += it })
        advanceTimeBy(WINDOW - 1.milliseconds)
        runCurrent()
        toggleScheduleListCompletion(second, selectionMode = false, gate = gate, updateCompletion = { sent += it })

        assertThat(sent, equalTo(listOf(first)))
    }

    @Test
    fun `Given toggles on two rows within the window, When toggled, Then both are sent`() = runTest {
        val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)
        val sent = mutableListOf<CompletionUpdate>()
        val first = CompletionUpdate(id = ID_1, targetCompleted = true)
        val second = CompletionUpdate(id = ID_2, targetCompleted = false)

        toggleScheduleListCompletion(first, selectionMode = false, gate = gate, updateCompletion = { sent += it })
        toggleScheduleListCompletion(second, selectionMode = false, gate = gate, updateCompletion = { sent += it })

        assertThat(sent, equalTo(listOf(first, second)))
    }

    @Test
    fun `Given a synced list, When toggled, Then the row shows it at once and a later external value 300 ms late`() =
        runTest {
            val sync = ScheduleListUserInteractionSync(scope = backgroundScope)
            val gate = ScheduleListThrottleGate<ScheduleId>(scope = backgroundScope)
            val forwarded = mutableListOf<CompletionUpdate>()
            backgroundScope.launch {
                sync.forwardCompletionUpdates(consumers = MutableStateFlow { forwarded += it })
            }
            sync.syncCompletionChecked(persistentSetOf())
            runCurrent()
            val update = CompletionUpdate(id = ID_1, targetCompleted = true)

            toggleScheduleListCompletion(
                update,
                selectionMode = false,
                gate = gate,
                updateCompletion = sync::updateCompletion
            )
            runCurrent()
            assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_1)))
            assertThat(forwarded, equalTo(listOf(update)))

            sync.syncCompletionChecked(persistentSetOf(ID_1, ID_2))
            advanceTimeBy(SYNC_DELAY - 1.milliseconds)
            runCurrent()
            assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_1)))
            advanceTimeBy(1.milliseconds)
            runCurrent()
            assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_1, ID_2)))
        }

    @Test
    fun `Given shown and saved completion, When pending read, Then it is pending only when they differ`() {
        listOf(
            Triple(false, false, false),
            Triple(true, true, false),
            Triple(true, false, true),
            Triple(false, true, true),
        ).forEach { (completionChecked, savedComplete, expected) ->
            assertThat(
                scheduleListContentCompletionPending(
                    completionChecked = completionChecked,
                    savedComplete = savedComplete
                ),
                equalTo(expected)
            )
        }
    }

    companion object {
        private val ID_1 = ScheduleId(rawId = 1)
        private val ID_2 = ScheduleId(rawId = 2)
        private val WINDOW = 500.milliseconds
        private val SYNC_DELAY = 300.milliseconds
    }
}
