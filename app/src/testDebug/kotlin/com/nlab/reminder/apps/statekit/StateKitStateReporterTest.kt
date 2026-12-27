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
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * @author Doohyun
 */
class StateKitStateReporterTest {
    private val dashboards = mutableListOf<Map<String, String>>()
    private val histories = mutableListOf<StateHistory>()
    private var now = 0L
    private val reporter = createReporter()

    @Test
    fun `When store created, Then dashboard shows initial state without history`() {
        reporter.onStoreCreated(Screen.Loading)

        assertThat(dashboards, equalTo(listOf(mapOf("Screen" to formatState(Screen.Loading)))))
        assertThat(histories, equalTo(emptyList()))
    }

    @Test
    fun `Given sealed state changed, When action processed, Then same section shows new class`() {
        val before = Screen.Loading
        val after = Screen.Success(title = "title", count = 1)

        reporter.onStoreCreated(before)
        reporter.onActionProcessed(action = Mode.On, before = before, after = after, stateVersion = 1)

        assertThat(dashboards.last(), equalTo(mapOf("Screen" to formatState(after))))
        assertThat(
            histories,
            equalTo(
                listOf(
                    StateHistory(
                        store = "Screen",
                        action = formatState(Mode.On),
                        before = formatState(before),
                        after = formatState(after),
                        occurredAt = 0
                    )
                )
            )
        )
    }

    @Test
    fun `Given multiple stores, When reported, Then dashboard contains every store`() {
        reporter.onStoreCreated(Screen.Loading)
        reporter.onStoreCreated(PlainState(1))
        reporter.onActionProcessed(action = Mode.On, before = PlainState(1), after = PlainState(2), stateVersion = 1)

        assertThat(
            dashboards.last(),
            equalTo(mapOf("Screen" to formatState(Screen.Loading), "PlainState" to formatState(PlainState(2))))
        )
    }

    @Test
    fun `Given state not changed, When action processed, Then history is added`() {
        reporter.onActionProcessed(action = Mode.On, before = PlainState(1), after = PlainState(1), stateVersion = 0)

        assertThat(histories.size, equalTo(1))
    }

    @Test
    fun `Given older change reported later, When action processed, Then dashboard keeps newer state`() {
        reporter.onActionProcessed(Mode.On, before = PlainState(2), after = PlainState(3), stateVersion = 2)
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(2), stateVersion = 1)

        assertThat(dashboards.last(), equalTo(mapOf("PlainState" to formatState(PlainState(3)))))
        assertThat(histories.size, equalTo(2))
    }

    @Test
    fun `Given unchanged action reported later, When action processed, Then dashboard keeps newer state`() {
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(2), stateVersion = 1)
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(1), stateVersion = 0)

        assertThat(dashboards.last(), equalTo(mapOf("PlainState" to formatState(PlainState(2)))))
    }

    @Test
    fun `When reported, Then caller does not format or send`() {
        val tasks = mutableListOf<Runnable>()
        val reporter = createReporter(executor = { tasks += it })
        val before = CountingState()
        val after = CountingState()

        reporter.onStoreCreated(before)
        reporter.onActionProcessed(Mode.On, before, after, stateVersion = 1)

        assertThat(before.formatCount + after.formatCount, equalTo(0))
        assertThat(dashboards.size + histories.size, equalTo(0))

        tasks.forEach { it.run() }
        assertThat(dashboards.size, equalTo(2))
        assertThat(histories.size, equalTo(1))
    }

    @Test
    fun `Given same state instance, When reported consecutively, Then state is formatted once`() {
        val first = CountingState()
        val second = CountingState()

        reporter.onStoreCreated(first)
        reporter.onActionProcessed(Mode.On, before = first, after = second, stateVersion = 1)
        reporter.onActionProcessed(Mode.On, before = second, after = second, stateVersion = 0)

        assertThat(first.formatCount, equalTo(1))
        assertThat(second.formatCount, equalTo(1))
        assertThat(histories.size, equalTo(2))
    }

    @Test
    fun `When reported concurrently, Then every history is added`() {
        val executor = Executors.newSingleThreadExecutor()
        val reporter = createReporter(executor)
        val threads = List(8) {
            Thread {
                repeat(100) { reporter.onActionProcessed(Mode.On, PlainState(it), PlainState(it + 1), it + 1L) }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        executor.shutdown()

        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS), equalTo(true))
        assertThat(histories.size, equalTo(800))
    }

    @Test
    fun `Given disconnected, When reported, Then nothing is formatted or sent`() {
        val reporter = createReporter(connected = false)
        val before = CountingState()
        val after = CountingState()

        reporter.onStoreCreated(before)
        reporter.onActionProcessed(Mode.On, before, after, stateVersion = 1)

        assertThat(before.formatCount + after.formatCount, equalTo(0))
        assertThat(dashboards.size + histories.size, equalTo(0))
    }

    @Test
    fun `Given reported while disconnected, When connected, Then latest states and histories are sent once`() {
        val reporter = createReporter(connected = false)
        reporter.onStoreCreated(Screen.Loading)
        reporter.onStoreCreated(PlainState(1))
        now = 10
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(2), stateVersion = 1)
        now = 20
        reporter.onActionProcessed(Mode.On, before = PlainState(2), after = PlainState(3), stateVersion = 2)

        now = 100
        reporter.onConnectionChanged(true)

        assertThat(
            dashboards,
            equalTo(
                listOf(mapOf("Screen" to formatState(Screen.Loading), "PlainState" to formatState(PlainState(3))))
            )
        )
        assertThat(histories.map { it.after }, equalTo(listOf(2, 3).map { formatState(PlainState(it)) }))
        assertThat(histories.map { it.occurredAt }, equalTo(listOf(10L, 20L)))

        reporter.onConnectionChanged(false)
        reporter.onConnectionChanged(true)
        assertThat(histories.size, equalTo(2))
    }

    @Test
    fun `Given over 100 actions while disconnected, When connected, Then only the last 100 histories are sent`() {
        val reporter = createReporter(connected = false)
        repeat(101) {
            reporter.onActionProcessed(Mode.On, PlainState(it), PlainState(it + 1), stateVersion = it + 1L)
        }

        reporter.onConnectionChanged(true)

        assertThat(histories.map { it.after }, equalTo((2..101).map { formatState(PlainState(it)) }))
    }

    @Test
    fun `Given connection lost, When reported, Then it is sent after reconnected`() {
        reporter.onConnectionChanged(false)
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(2), stateVersion = 1)
        assertThat(dashboards.size + histories.size, equalTo(0))

        reporter.onConnectionChanged(true)
        assertThat(dashboards, equalTo(listOf(mapOf("PlainState" to formatState(PlainState(2))))))
        assertThat(histories.size, equalTo(1))
    }

    @Test
    fun `Given no store, When connected, Then dashboard is not shown`() {
        createReporter(connected = false).onConnectionChanged(true)

        assertThat(dashboards.size, equalTo(0))
    }

    private fun createReporter(
        executor: Executor = Executor { it.run() },
        connected: Boolean = true
    ) = StateKitStateReporter(
        executor = executor,
        showDashboard = { sections -> dashboards += sections },
        addHistory = { history -> histories += history },
        currentTimeMillis = { now }
    ).apply { onConnectionChanged(connected) }
}

private class CountingState {
    var formatCount = 0
        private set

    override fun toString(): String {
        formatCount++
        return "CountingState"
    }
}
