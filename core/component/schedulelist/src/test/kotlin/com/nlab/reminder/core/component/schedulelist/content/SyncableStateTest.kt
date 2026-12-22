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

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * @author Thalys
 */
class SyncableStateTest {
    @Test
    fun `Given created, When state observed, Then initial value is emitted`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)
        runCurrent()

        assertThat(syncableState.state.value, equalTo(INITIAL))
    }

    @Test
    fun `Given nothing synced, When sync invoked, Then value is applied at once`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)

        syncableState.sync("A")
        runCurrent()

        assertThat(syncableState.state.value, equalTo("A"))
    }

    @Test
    fun `Given first sync applied, When sync invoked again, Then value is applied after sync delay`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)
        syncableState.sync("A")
        runCurrent()

        syncableState.sync("B")
        runCurrent()
        assertThat(syncableState.state.value, equalTo("A"))

        advanceTimeBy(SYNC_DELAY - 1.milliseconds)
        runCurrent()
        assertThat(syncableState.state.value, equalTo("A"))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(syncableState.state.value, equalTo("B"))
    }

    @Test
    fun `Given sync pending, When newer sync invoked, Then only newer value is applied after sync delay`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)
        val emittedValues = collectValues(syncableState)
        syncableState.sync("A")
        runCurrent()
        syncableState.sync("B")
        advanceTimeBy(100.milliseconds)

        syncableState.sync("C")
        advanceTimeBy(SYNC_DELAY - 1.milliseconds)
        runCurrent()
        assertThat(syncableState.state.value, equalTo("A"))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(emittedValues, equalTo(listOf(INITIAL, "A", "C")))
    }

    @Test
    fun `Given nothing synced, When set invoked, Then value is applied at once`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)

        syncableState.set("L")
        runCurrent()

        assertThat(syncableState.state.value, equalTo("L"))
    }

    @Test
    fun `Given local value applied, When sync invoked first time, Then value is applied at once`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)
        syncableState.set("L")
        runCurrent()

        syncableState.sync("A")
        runCurrent()

        assertThat(syncableState.state.value, equalTo("A"))
    }

    @Test
    fun `Given sync pending, When set invoked, Then local value is applied at once and sync after sync delay from set`() =
        runTest {
            val syncableState = createSyncableState(scope = backgroundScope)
            syncableState.sync("A")
            runCurrent()
            syncableState.sync("B")
            advanceTimeBy(100.milliseconds)

            syncableState.set("L")
            runCurrent()
            assertThat(syncableState.state.value, equalTo("L"))

            advanceTimeBy(SYNC_DELAY - 1.milliseconds)
            runCurrent()
            assertThat(syncableState.state.value, equalTo("L"))

            advanceTimeBy(1.milliseconds)
            runCurrent()
            assertThat(syncableState.state.value, equalTo("B"))
        }

    @Test
    fun `Given local value applied, When set invoked again at same time, Then both values are emitted`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)
        val emittedValues = collectValues(syncableState)
        syncableState.set("L1")
        runCurrent()

        syncableState.set("L2")
        runCurrent()

        assertThat(emittedValues, equalTo(listOf(INITIAL, "L1", "L2")))
    }

    @Test
    fun `Given set invoked, When state is being applied step by step, Then snapshot always returns local value`() {
        val dispatcher = StepDispatcher()
        val scope = CoroutineScope(dispatcher + Job())
        try {
            // Infinite delay never schedules a timer, so the test runs without a real clock.
            val syncableState = SyncableState(scope = scope, initialValue = INITIAL, syncDelay = Duration.INFINITE)
            dispatcher.runAll()

            syncableState.set("L")
            do {
                assertThat(syncableState.snapshot(), equalTo("L"))
            } while (dispatcher.step())
            assertThat(syncableState.state.value, equalTo("L"))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `Given synced value applied, When set invoked at same time, Then local value is applied`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)
        syncableState.sync("A")
        runCurrent()

        syncableState.set("L")
        runCurrent()

        assertThat(syncableState.state.value, equalTo("L"))
    }

    @Test
    fun `Given set invoked but not applied yet, When snapshot invoked, Then latest local value is returned`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)
        runCurrent()

        syncableState.set("L")

        assertThat(syncableState.state.value, equalTo(INITIAL))
        assertThat(syncableState.snapshot(), equalTo("L"))
    }

    @Test
    fun `Given synced value applied after local value, When snapshot invoked, Then synced value is returned`() =
        runTest {
            val syncableState = createSyncableState(scope = backgroundScope)
            syncableState.set("L")
            runCurrent()

            syncableState.sync("A")
            runCurrent()

            assertThat(syncableState.snapshot(), equalTo("A"))
        }

    @Test
    fun `Given first sync invoked but not collected yet, When snapshot invoked, Then synced value is returned`() =
        runTest {
            val syncableState = createSyncableState(scope = backgroundScope)
            runCurrent()

            syncableState.sync("A")

            assertThat(syncableState.state.value, equalTo(INITIAL))
            assertThat(syncableState.snapshot(), equalTo("A"))
        }

    @Test
    fun `Given a later sync waiting for its delay, When snapshot invoked, Then the applied value is returned`() =
        runTest {
            val syncableState = createSyncableState(scope = backgroundScope)
            syncableState.sync("A")
            runCurrent()

            syncableState.sync("B")
            runCurrent()

            assertThat(syncableState.snapshot(), equalTo("A"))
        }

    @Test
    fun `Given nothing changed, When snapshot invoked, Then initial value is returned`() = runTest {
        val syncableState = createSyncableState(scope = backgroundScope)

        assertThat(syncableState.snapshot(), equalTo(INITIAL))
    }

    @Test
    fun `Given custom sync delay, When sync invoked after first sync, Then value is applied after custom delay`() =
        runTest {
            val syncableState = SyncableState(scope = backgroundScope, initialValue = INITIAL, syncDelay = 50.milliseconds)
            syncableState.sync("A")
            runCurrent()

            syncableState.sync("B")
            advanceTimeBy(49.milliseconds)
            runCurrent()
            assertThat(syncableState.state.value, equalTo("A"))

            advanceTimeBy(1.milliseconds)
            runCurrent()
            assertThat(syncableState.state.value, equalTo("B"))
        }

    companion object {
        private const val INITIAL = "initial"
        private val SYNC_DELAY = 300.milliseconds
    }
}

private fun createSyncableState(scope: CoroutineScope): SyncableState<String> = SyncableState(
    scope = scope,
    initialValue = "initial",
)

/**
 * Runs queued coroutine steps one at a time, so a test can look at the state between them.
 */
private class StepDispatcher : CoroutineDispatcher() {
    private val queue = ArrayDeque<Runnable>()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        queue.addLast(block)
    }

    fun step(): Boolean {
        val block = queue.removeFirstOrNull() ?: return false
        block.run()
        return true
    }

    fun runAll() {
        while (step()) Unit
    }
}

private fun TestScope.collectValues(syncableState: SyncableState<String>): List<String> {
    val values = mutableListOf<String>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { syncableState.state.toList(values) }
    return values
}
