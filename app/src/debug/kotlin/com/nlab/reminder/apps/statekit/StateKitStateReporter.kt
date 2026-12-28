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

private const val PENDING_EVENT_MAX_COUNT = 10
private const val STEP_MAX_LENGTH = 100_000

/**
 * Reports the creation of stores and the processed actions as events.
 *
 * Formatting a state costs as much as its size, so it runs on [executor] instead of the thread of the caller,
 * and only while connected. While disconnected only references are kept: the last [PENDING_EVENT_MAX_COUNT] events.
 * Once connected they are sent in order, in steps of about [stepMaxLength] characters, so that they do not
 * fill up the send queue at once.
 * [executor] must run tasks one at a time in the order they were submitted, and [delayedExecutor] must run
 * a task after a short delay on the same thread as [executor].
 *
 * States and actions are formatted later, so they must be immutable.
 *
 * @author Doohyun
 */
internal class StateKitStateReporter(
    private val executor: Executor,
    private val delayedExecutor: Executor,
    private val log: (value: String, params: Map<String, String>) -> Unit,
    zoneId: ZoneId = ZoneId.systemDefault(),
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
    private val stepMaxLength: Int = STEP_MAX_LENGTH
) : GlobalStateObserver {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.ROOT).withZone(zoneId)
    private val pendingEvents = ArrayDeque<PendingEvent>()
    private var lastStateText: StateText? = null
    private var isConnected = false

    // Whether the next step of sending is scheduled.
    private var isFlushing = false

    fun onConnectionChanged(connected: Boolean) = executor.execute {
        isConnected = connected
        if (!connected) dropOldEvents()
        else if (!isFlushing) sendNextEvents()
    }

    override fun onStoreCreated(initState: Any) {
        val occurredAt = currentTimeMillis()
        executor.execute {
            report(PendingEvent.StoreCreated(stateTextOf(initState), occurredAt))
        }
    }

    override fun onActionProcessed(action: Any, before: Any, after: Any) {
        val occurredAt = currentTimeMillis()
        executor.execute {
            report(PendingEvent.ActionProcessed(action, stateTextOf(before), stateTextOf(after), occurredAt))
        }
    }

    // The state after an action is usually the state before the next one, so its text is shared.
    private fun stateTextOf(state: Any): StateText =
        lastStateText?.takeIf { it.state === state } ?: StateText(state).also { lastStateText = it }

    private fun report(event: PendingEvent) {
        pendingEvents += event
        if (!isConnected) dropOldEvents()
        else if (!isFlushing) sendNextEvents()
    }

    private fun dropOldEvents() {
        while (pendingEvents.size > PENDING_EVENT_MAX_COUNT) pendingEvents.removeFirst()
    }

    private fun sendNextEvents() {
        isFlushing = false
        if (!isConnected) return

        var sentLength = 0
        while (sentLength < stepMaxLength) {
            val event = pendingEvents.removeFirstOrNull() ?: break
            sentLength += send(event)
        }
        if (pendingEvents.isNotEmpty()) {
            isFlushing = true
            delayedExecutor.execute { sendNextEvents() }
        }
    }

    // The desktop sorts params by key, so the keys are numbered in the order to read.
    // Returns the length of the sent texts.
    private fun send(event: PendingEvent): Int = when (event) {
        is PendingEvent.StoreCreated -> {
            val store = stateDisplayName(event.state.state)
            logged(
                "created: $store, current: ${event.state.state::class.qualifiedName}",
                mapOf(
                    "1. store" to store,
                    "2. occurredAt" to event.occurredAt.asTime(),
                    "3. state" to event.state.text
                )
            )
        }

        is PendingEvent.ActionProcessed -> {
            val actionName = event.action::class.qualifiedName
            val currentName = event.before.state::class.qualifiedName
            logged(
                "action: $actionName, current: $currentName",
                mapOf(
                    "1. changed" to formatChanged(event.before, event.after),
                    "2. action" to formatState(event.action),
                    "3. store" to stateDisplayName(event.after.state),
                    "4. occurredAt" to event.occurredAt.asTime(),
                    "5. before" to event.before.text,
                    "6. after" to event.after.text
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
        class StoreCreated(val state: StateText, val occurredAt: Long) : PendingEvent

        class ActionProcessed(
            val action: Any,
            val before: StateText,
            val after: StateText,
            val occurredAt: Long
        ) : PendingEvent
    }
}
