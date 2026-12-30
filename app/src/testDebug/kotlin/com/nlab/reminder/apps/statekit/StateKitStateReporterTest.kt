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
import java.time.ZoneOffset
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * @author Doohyun
 */
class StateKitStateReporterTest {
    private val events = mutableListOf<Event>()
    private val delayedTasks = ArrayDeque<Runnable>()
    private val dropReportTasks = ArrayDeque<Runnable>()
    private val droppedCounts = mutableListOf<Int>()
    private val failures = mutableListOf<String?>()
    private var now = 0L
    private val reporter = createReporter()

    @Test
    fun `When store created, Then created event has initial state`() {
        now = 3_723_004

        reporter.onStoreCreated(Screen.Loading)

        val params = listOf(
            "1. store" to "Screen",
            "2. occurredAt" to "01:02:03.004",
            "3. state" to formatState(Screen.Loading)
        )
        assertThat(
            events,
            equalTo(listOf(Event("created: Screen, current: Screen.Loading", params.toMap())))
        )
        assertThat(events.single().params.toList(), equalTo(params))
    }

    @Test
    fun `When action processed, Then action event has states and changed fields`() {
        val before = PlainState(1)
        val after = PlainState(2)

        reporter.onActionProcessed(Mode.On, before, after)

        val params = listOf(
            "1. changed" to "value: 1 → 2",
            "2. action" to formatState(Mode.On),
            "3. store" to "PlainState",
            "4. occurredAt" to "00:00:00.000",
            "5. before" to formatState(before),
            "6. after" to formatState(after)
        )
        val value = "action: Mode, current: PlainState"
        assertThat(events, equalTo(listOf(Event(value, params.toMap()))))
        assertThat(events.single().params.toList(), equalTo(params))
    }

    @Test
    fun `Given state not changed, When action processed, Then event is sent`() {
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(1))

        assertThat(events.single().params["1. changed"], equalTo("(no change)"))
    }

    @Test
    fun `Given sealed state changed, When action processed, Then store is root type and classes are shown`() {
        val before = Screen.Loading
        val after = Screen.Success(title = "title", count = 1)

        reporter.onActionProcessed(Mode.On, before, after)

        val event = events.single()
        assertThat(event.value.endsWith("current: Screen.Loading"), equalTo(true))
        assertThat(event.params["3. store"], equalTo("Screen"))
        assertThat(event.params["5. before"], equalTo(formatState(before)))
        assertThat(event.params["6. after"], equalTo(formatState(after)))
    }

    @Test
    fun `When reported, Then caller does not format or send`() {
        val tasks = mutableListOf<Runnable>()
        val reporter = createReporter(executor = { tasks += it })
        val before = CountingState()
        val after = CountingState()

        reporter.onStoreCreated(before)
        reporter.onActionProcessed(Mode.On, before, after)

        assertThat(before.formatCount + after.formatCount, equalTo(0))
        assertThat(events.size, equalTo(0))

        tasks.forEach { it.run() }
        runDelayedTasks()
        assertThat(events.size, equalTo(2))
    }

    @Test
    fun `Given executed later, When reported, Then occurred time is the time of the call`() {
        val tasks = mutableListOf<Runnable>()
        val reporter = createReporter(executor = { tasks += it })

        now = 1
        reporter.onStoreCreated(PlainState(1))
        now = 2
        reporter.onActionProcessed(Mode.On, PlainState(1), PlainState(2))
        now = 100
        tasks.forEach { it.run() }
        runDelayedTasks()

        assertThat(events.map { it.params.occurredAt() }, equalTo(listOf("00:00:00.001", "00:00:00.002")))
    }

    @Test
    fun `Given same state instance, When reported consecutively, Then state is formatted once`() {
        val first = CountingState()
        val second = CountingState()

        reporter.onStoreCreated(first)
        reporter.onActionProcessed(Mode.On, before = first, after = second)
        reporter.onActionProcessed(Mode.On, before = second, after = second)

        assertThat(first.formatCount, equalTo(1))
        assertThat(second.formatCount, equalTo(1))
        assertThat(events.size, equalTo(3))
    }

    @Test
    fun `When reported concurrently, Then every event is sent`() {
        val executor = Executors.newSingleThreadExecutor()
        val reporter = createReporter(executor, stepMaxLength = Int.MAX_VALUE)
        val threads = List(8) { thread ->
            Thread {
                repeat(10) { reporter.report(thread * 10 + it) }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        executor.shutdown()

        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS), equalTo(true))
        assertThat(sentValues().sorted(), equalTo((0..79).toList()))
        assertThat(droppedCounts, equalTo(emptyList()))
    }

    @Test
    fun `Given disconnected, When reported, Then nothing is formatted or sent`() {
        val reporter = createReporter(connected = false)
        val before = CountingState()
        val after = CountingState()

        reporter.onStoreCreated(before)
        reporter.onActionProcessed(Mode.On, before, after)

        assertThat(before.formatCount + after.formatCount, equalTo(0))
        assertThat(events.size, equalTo(0))
    }

    @Test
    fun `Given reported while disconnected, When connected, Then events are sent once in order`() {
        val reporter = createReporter(connected = false)
        reporter.onStoreCreated(PlainState(1))
        now = 10
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(2))

        now = 100
        reporter.onConnectionChanged(true)
        runDelayedTasks()

        assertThat(
            events.map { it.value.substringBefore(':') to it.params.occurredAt() },
            equalTo(listOf("created" to "00:00:00.000", "action" to "00:00:00.010"))
        )

        reporter.onConnectionChanged(false)
        reporter.onConnectionChanged(true)
        assertThat(events.size, equalTo(2))
    }

    @Test
    fun `Given 11 events while disconnected, When connected, Then the oldest is dropped`() {
        val reporter = createReporter(connected = false)
        reporter.onStoreCreated(PlainState(0))
        repeat(10) {
            reporter.onActionProcessed(Mode.On, PlainState(it), PlainState(it + 1))
        }

        reporter.onConnectionChanged(true)
        runDelayedTasks()

        assertThat(events.map { it.params["6. after"] }, equalTo((1..10).map { formatState(PlainState(it)) }))
    }

    @Test
    fun `Given connection lost, When reported, Then it is sent after reconnected`() {
        reporter.onConnectionChanged(false)
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(2))
        assertThat(events.size, equalTo(0))

        reporter.onConnectionChanged(true)
        assertThat(events.size, equalTo(1))
    }

    @Test
    fun `Given pending events, When connected, Then an event over the step length is sent alone`() {
        val reporter = createReporterWithPendingEvents(count = 3)

        reporter.onConnectionChanged(true)
        assertThat(sentValues(), equalTo(listOf(1)))

        runDelayedTask()
        assertThat(sentValues(), equalTo(listOf(1, 2)))

        runDelayedTask()
        assertThat(sentValues(), equalTo(listOf(1, 2, 3)))
        assertThat(delayedTasks.size, equalTo(0))
    }

    @Test
    fun `Given small pending events, When connected, Then events are sent together up to the step length`() {
        val eventLength = sentLengthOfOneEvent()
        val reporter = createReporterWithPendingEvents(count = 5, stepMaxLength = eventLength * 2)

        reporter.onConnectionChanged(true)
        assertThat(sentValues(), equalTo(listOf(1, 2)))

        runDelayedTask()
        assertThat(sentValues(), equalTo(listOf(1, 2, 3, 4)))

        runDelayedTask()
        assertThat(sentValues(), equalTo(listOf(1, 2, 3, 4, 5)))
        assertThat(delayedTasks.size, equalTo(0))
    }

    @Test
    fun `Given flushing, When reported, Then it is sent after pending events`() {
        val reporter = createReporterWithPendingEvents(count = 2)
        reporter.onConnectionChanged(true)

        reporter.report(3)
        assertThat(sentValues(), equalTo(listOf(1)))

        runDelayedTasks()
        assertThat(sentValues(), equalTo(listOf(1, 2, 3)))
    }

    @Test
    fun `Given flushing, When reported over 10 events, Then nothing is dropped`() {
        val reporter = createReporterWithPendingEvents(count = 10)
        reporter.onConnectionChanged(true)

        (11..25).forEach { reporter.report(it) }
        runDelayedTasks()

        assertThat(sentValues(), equalTo((1..25).toList()))
    }

    @Test
    fun `Given flushing, When connection lost, Then sending stops and the last 10 events are kept`() {
        val reporter = createReporterWithPendingEvents(count = 10)
        reporter.onConnectionChanged(true)
        (11..15).forEach { reporter.report(it) }

        reporter.onConnectionChanged(false)
        runDelayedTasks()
        assertThat(sentValues(), equalTo(listOf(1)))

        reporter.onConnectionChanged(true)
        runDelayedTasks()
        assertThat(sentValues(), equalTo(listOf(1) + (6..15)))
    }

    @Test
    fun `Given scheduled step, When reconnected, Then only one flow sends`() {
        val reporter = createReporterWithPendingEvents(count = 3)
        reporter.onConnectionChanged(true)

        reporter.onConnectionChanged(false)
        reporter.onConnectionChanged(true)

        assertThat(sentValues(), equalTo(listOf(1)))
        assertThat(delayedTasks.size, equalTo(1))
        runDelayedTasks()
        assertThat(sentValues(), equalTo(listOf(1, 2, 3)))
    }

    @Test
    fun `Given flushed all, When reported, Then it is sent immediately`() {
        val reporter = createReporterWithPendingEvents(count = 2)
        reporter.onConnectionChanged(true)
        runDelayedTasks()

        reporter.report(3)

        assertThat(sentValues(), equalTo(listOf(1, 2, 3)))
        assertThat(delayedTasks.size, equalTo(0))
    }

    @Test
    fun `Given over 100 events waiting, When sent, Then the oldest are dropped and order is kept`() {
        val tasks = mutableListOf<Runnable>()
        val reporter = createReporter(executor = { tasks += it }, stepMaxLength = Int.MAX_VALUE)
        (1..105).forEach { reporter.report(it) }
        tasks.forEach { it.run() }

        assertThat(sentValues(), equalTo((6..105).toList()))
    }

    @Test
    fun `Given events dropped, When the report time comes, Then dropped count is logged once`() {
        val tasks = mutableListOf<Runnable>()
        val reporter = createReporter(executor = { tasks += it })
        (1..103).forEach { reporter.report(it) }

        assertThat(dropReportTasks.size, equalTo(1))
        assertThat(droppedCounts, equalTo(emptyList()))

        dropReportTasks.removeFirst().run()
        assertThat(droppedCounts, equalTo(listOf(3)))

        (104..105).forEach { reporter.report(it) }
        assertThat(dropReportTasks.size, equalTo(1))
        dropReportTasks.removeFirst().run()
        assertThat(droppedCounts, equalTo(listOf(3, 2)))
    }

    @Test
    fun `Given disconnected, When old events are dropped, Then nothing is logged`() {
        val reporter = createReporter(connected = false)

        (1..30).forEach { reporter.report(it) }

        assertThat(dropReportTasks.size, equalTo(0))
    }

    @Test
    fun `Given formatting failed, When reported again, Then the next event is sent`() {
        val failing = object {
            override fun toString(): String = error("broken")
        }

        reporter.onStoreCreated(failing)
        reporter.report(1)

        assertThat(sentValues(), equalTo(listOf(1)))
        assertThat(failures, equalTo(listOf("broken")))
    }

    private fun createReporterWithPendingEvents(count: Int, stepMaxLength: Int = 1) =
        createReporter(connected = false, stepMaxLength = stepMaxLength).apply {
            (1..count).forEach { report(it) }
        }

    // Events of single digit values have the same length.
    private fun sentLengthOfOneEvent(): Int {
        createReporter().report(1)
        return events.removeLast().params.values.sumOf { it.length }
    }

    private fun StateKitStateReporter.report(value: Int) {
        onActionProcessed(Mode.On, PlainState(value), PlainState(value))
    }

    private fun sentValues(): List<Int> = events.map {
        it.params.getValue("6. after").substringAfter("value=").toInt()
    }

    private fun runDelayedTask() {
        delayedTasks.removeFirst().run()
    }

    private fun runDelayedTasks() {
        while (delayedTasks.isNotEmpty()) runDelayedTask()
    }

    private fun createReporter(
        executor: Executor = Executor { it.run() },
        connected: Boolean = true,
        stepMaxLength: Int = 1
    ) = StateKitStateReporter(
        executor = executor,
        delayedExecutor = { delayedTasks += it },
        dropReportExecutor = { dropReportTasks += it },
        logDropped = { droppedCounts += it },
        logFailure = { failures += it.message },
        log = { value, params -> events += Event(value, params) },
        zoneId = ZoneOffset.UTC,
        stepMaxLength = stepMaxLength,
        currentTimeMillis = { now }
    ).apply { onConnectionChanged(connected) }
}

private data class Event(val value: String, val params: Map<String, String>)

private class CountingState {
    var formatCount = 0
        private set

    override fun toString(): String {
        formatCount++
        return "CountingState"
    }
}

// Creation and action events number the key differently.
private fun Map<String, String>.occurredAt(): String? = get("2. occurredAt") ?: get("4. occurredAt")
