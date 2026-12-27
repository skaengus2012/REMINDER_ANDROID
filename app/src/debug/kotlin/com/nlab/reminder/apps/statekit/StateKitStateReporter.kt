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
import java.util.concurrent.Executor

private const val PENDING_HISTORY_MAX_COUNT = 100

/**
 * Keeps the latest state of each store, and reports the current states and the history of actions.
 *
 * Formatting a state costs as much as its size, so it runs on [executor] instead of the thread of the caller,
 * and only while connected. Until then only references are kept: the latest states and the last
 * [PENDING_HISTORY_MAX_COUNT] histories, which are reported once connected.
 * [executor] must run tasks one at a time in the order they were submitted.
 *
 * @author Doohyun
 */
internal class StateKitStateReporter(
    private val executor: Executor,
    private val showDashboard: (sections: Map<String, String>) -> Unit,
    private val addHistory: (StateHistory) -> Unit,
    private val currentTimeMillis: () -> Long = System::currentTimeMillis
) : GlobalStateObserver {
    private val currentStates = linkedMapOf<String, StateText>()
    private val stateVersions = mutableMapOf<String, Long>()
    private val pendingHistories = ArrayDeque<PendingHistory>()
    private var lastStateText: StateText? = null
    private var isConnected = false

    fun onConnectionChanged(connected: Boolean) = executor.execute {
        isConnected = connected
        if (connected) {
            if (currentStates.isNotEmpty()) sendDashboard()
            sendPendingHistories()
        }
    }

    override fun onStoreCreated(initState: Any) = executor.execute {
        updateCurrentState(store = stateDisplayName(initState), state = stateTextOf(initState))
    }

    override fun onActionProcessed(action: Any, before: Any, after: Any, stateVersion: Long) {
        val occurredAt = currentTimeMillis()
        executor.execute {
            val store = stateDisplayName(after)
            val beforeText = stateTextOf(before)
            val afterText = stateTextOf(after)
            // Calls can arrive out of order, so an older state must not replace a newer one.
            if (store !in currentStates || stateVersion > (stateVersions[store] ?: 0)) {
                stateVersions[store] = stateVersion
                updateCurrentState(store, afterText)
            }

            pendingHistories += PendingHistory(store, action, beforeText, afterText, occurredAt)
            if (isConnected) sendPendingHistories()
            else if (pendingHistories.size > PENDING_HISTORY_MAX_COUNT) pendingHistories.removeFirst()
        }
    }

    // The state after an action is usually the state before the next one, so its text is shared.
    private fun stateTextOf(state: Any): StateText =
        lastStateText?.takeIf { it.state === state } ?: StateText(state).also { lastStateText = it }

    private fun updateCurrentState(store: String, state: StateText) {
        currentStates[store] = state
        if (isConnected) sendDashboard()
    }

    private fun sendDashboard() {
        showDashboard(currentStates.mapValues { (_, state) -> state.text })
    }

    private fun sendPendingHistories() {
        while (pendingHistories.isNotEmpty()) {
            val history = pendingHistories.removeFirst()
            addHistory(
                StateHistory(
                    store = history.store,
                    action = formatState(history.action),
                    before = history.before.text,
                    after = history.after.text,
                    occurredAt = history.occurredAt
                )
            )
        }
    }

    private class StateText(val state: Any) {
        val text: String by lazy(LazyThreadSafetyMode.NONE) { formatState(state) }
    }

    private class PendingHistory(
        val store: String,
        val action: Any,
        val before: StateText,
        val after: StateText,
        val occurredAt: Long
    )
}

/**
 * @param occurredAt Epoch milliseconds when the action was processed, not when the history is sent.
 */
internal data class StateHistory(
    val store: String,
    val action: String,
    val before: String,
    val after: String,
    val occurredAt: Long
)
