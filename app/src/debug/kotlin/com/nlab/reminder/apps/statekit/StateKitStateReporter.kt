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

import com.nlab.statekit.foundation.plugins.GlobalStateObserver
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executor

private const val DISCONNECTED_EVENT_MAX_COUNT = 10
internal const val CONNECTED_EVENT_MAX_COUNT = 100
private const val STEP_MAX_LENGTH = 100_000

/**
 * Reports the creation of stores and the processed actions as events.
 *
 * Formatting a state costs as much as its size, so the caller only puts references into a bounded queue,
 * and [executor] formats and sends them, only while connected. The oldest events are dropped when more than
 * [CONNECTED_EVENT_MAX_COUNT] are waiting, or [DISCONNECTED_EVENT_MAX_COUNT] while disconnected.
 * Waiting events are sent in order, in steps of about [stepMaxLength] characters, so that they do not
 * fill up the send queue at once.
 * [executor] must run tasks one at a time in the order they were submitted, and [delayedExecutor] must run
 * a task after a short delay on the same thread as [executor].
 * An event which fails to be formatted or sent is skipped and passed to [logFailure].
 * The count of events dropped while connected is passed to [logDropped] by [dropReportExecutor],
 * which must run a task after the minimum interval between two reports.
 *
 * States and actions are formatted later, so they must be immutable.
 *
 * @author Doohyun
 */
internal class StateKitStateReporter(
    private val executor: Executor,
    private val delayedExecutor: Executor,
    private val dropReportExecutor: Executor,
    private val log: (value: String, params: Map<String, String>) -> Unit,
    private val logDropped: (count: Int) -> Unit,
    private val logFailure: (Throwable) -> Unit,
    zoneId: ZoneId = ZoneId.systemDefault(),
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
    private val stepMaxLength: Int = STEP_MAX_LENGTH
) : GlobalStateObserver {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.ROOT).withZone(zoneId)

    // Used only on the executor.
    private var lastStateText: StateText? = null

    // The following are shared with the callers, so they are guarded by lock.
    private val lock = Any()
    private val pendingEvents = ArrayDeque<PendingEvent>()
    private var isConnected = false

    // Whether a step of sending is submitted or scheduled.
    private var isSending = false
    private var droppedCount = 0

    fun onConnectionChanged(connected: Boolean) = synchronized(lock) {
        isConnected = connected
        if (connected) startSending() else dropOldEvents()
    }

    override fun onStoreCreated(initState: Any) =
        report(PendingEvent.StoreCreated(initState, currentTimeMillis()))

    override fun onActionProcessed(action: Any, before: Any, after: Any) =
        report(PendingEvent.ActionProcessed(action, before, after, currentTimeMillis()))

    private fun report(event: PendingEvent) = synchronized(lock) {
        pendingEvents.addLast(event)
        dropOldEvents()
        if (isConnected) startSending()
    }

    private fun dropOldEvents() {
        val maxCount = if (isConnected) CONNECTED_EVENT_MAX_COUNT else DISCONNECTED_EVENT_MAX_COUNT
        var count = 0
        while (pendingEvents.size > maxCount) {
            pendingEvents.removeFirst()
            count++
        }
        // Dropping while disconnected is intended, so it is not reported.
        if (!isConnected || count == 0) return

        if (droppedCount == 0) dropReportExecutor.execute { reportDropped() }
        droppedCount += count
    }

    private fun reportDropped() {
        val count = synchronized(lock) { droppedCount.also { droppedCount = 0 } }
        logDropped(count)
    }

    private fun startSending() {
        if (isSending || pendingEvents.isEmpty()) return

        isSending = true
        executor.execute { sendStep() }
    }

    private fun sendStep() {
        var sentLength = 0
        while (true) {
            val event = synchronized(lock) {
                if (!isConnected || pendingEvents.isEmpty()) {
                    isSending = false
                    return
                }
                if (sentLength < stepMaxLength) pendingEvents.removeFirst() else null
            } ?: break
            // A failure must not stop the following steps, so the event is skipped.
            sentLength += runCatching { send(event) }.onFailure(logFailure).getOrDefault(0)
        }
        delayedExecutor.execute { sendStep() }
    }

    // The state after an action is usually the state before the next one, so its text is shared.
    private fun stateTextOf(state: Any): StateText =
        lastStateText?.takeIf { it.state === state } ?: StateText(state).also { lastStateText = it }

    // The desktop sorts params by key, so the keys are numbered in the order to read.
    // Returns the length of the sent texts.
    private fun send(event: PendingEvent): Int = when (event) {
        is PendingEvent.StoreCreated -> {
            val state = stateTextOf(event.state)
            val store = stateDisplayName(state.state)
            logged(
                "created: $store, current: ${classDisplayName(state.state)}",
                mapOf(
                    "1. store" to store,
                    "2. occurredAt" to event.occurredAt.asTime(),
                    "3. state" to state.text
                )
            )
        }

        is PendingEvent.ActionProcessed -> {
            val before = stateTextOf(event.before)
            val after = stateTextOf(event.after)
            val actionName = classDisplayName(event.action)
            val currentName = classDisplayName(before.state)
            logged(
                "action: $actionName, current: $currentName",
                mapOf(
                    "1. changed" to formatChanged(before, after),
                    "2. action" to formatState(event.action),
                    "3. store" to stateDisplayName(after.state),
                    "4. occurredAt" to event.occurredAt.asTime(),
                    "5. before" to before.text,
                    "6. after" to after.text
                )
            )
        }
    }

    private fun logged(value: String, params: Map<String, String>): Int {
        log(value, params)
        return params.values.sumOf { it.length }
    }

    private fun Long.asTime(): String = timeFormatter.format(Instant.ofEpochMilli(this))

    private sealed interface PendingEvent {
        class StoreCreated(val state: Any, val occurredAt: Long) : PendingEvent

        class ActionProcessed(
            val action: Any,
            val before: Any,
            val after: Any,
            val occurredAt: Long
        ) : PendingEvent
    }
}
