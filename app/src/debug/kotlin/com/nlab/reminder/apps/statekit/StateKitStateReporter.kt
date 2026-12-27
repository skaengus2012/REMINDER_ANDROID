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

/**
 * Reports the creation of stores and the processed actions as events.
 *
 * Formatting a state costs as much as its size, so it runs on [executor] instead of the thread of the caller,
 * and only while connected. Until then only references are kept: the last [PENDING_EVENT_MAX_COUNT] events,
 * which are sent in order once connected.
 * [executor] must run tasks one at a time in the order they were submitted.
 *
 * States and actions are formatted later, so they must be immutable.
 *
 * @author Doohyun
 */
internal class StateKitStateReporter(
    private val executor: Executor,
    private val log: (value: String, params: Map<String, String>) -> Unit,
    zoneId: ZoneId = ZoneId.systemDefault(),
    private val currentTimeMillis: () -> Long = System::currentTimeMillis
) : GlobalStateObserver {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.ROOT).withZone(zoneId)
    private val pendingEvents = ArrayDeque<PendingEvent>()
    private var lastStateText: StateText? = null
    private var isConnected = false

    fun onConnectionChanged(connected: Boolean) = executor.execute {
        isConnected = connected
        if (connected) sendPendingEvents()
    }

    override fun onStoreCreated(initState: Any) {
        val occurredAt = currentTimeMillis()
        executor.execute {
            report(PendingEvent.StoreCreated(stateTextOf(initState), occurredAt))
        }
    }

    override fun onActionProcessed(action: Any, before: Any, after: Any, stateVersion: Long) {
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
        if (isConnected) sendPendingEvents()
        else if (pendingEvents.size > PENDING_EVENT_MAX_COUNT) pendingEvents.removeFirst()
    }

    private fun sendPendingEvents() {
        while (pendingEvents.isNotEmpty()) {
            send(pendingEvents.removeFirst())
        }
    }

    private fun send(event: PendingEvent) = when (event) {
        is PendingEvent.StoreCreated -> {
            val store = stateDisplayName(event.state.state)
            log(
                "created: $store, current: ${event.state.state::class.qualifiedName}",
                mapOf(
                    "store" to store,
                    "state" to event.state.text,
                    "occurredAt" to event.occurredAt.asTime()
                )
            )
        }

        is PendingEvent.ActionProcessed -> {
            val actionName = event.action::class.qualifiedName
            val currentName = event.before.state::class.qualifiedName
            log(
                "action: $actionName, current: $currentName",
                mapOf(
                    "store" to stateDisplayName(event.after.state),
                    "action" to formatState(event.action),
                    "changed" to formatChanged(event.before, event.after),
                    "before" to event.before.text,
                    "after" to event.after.text,
                    "occurredAt" to event.occurredAt.asTime()
                )
            )
        }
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
