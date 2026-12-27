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

/**
 * Keeps the latest state of each store, and reports the current states and the history of actions.
 *
 * Formatting a state costs as much as its size, so it runs on [executor] instead of the thread of the caller.
 * [executor] must run tasks one at a time in the order they were submitted.
 *
 * @author Doohyun
 */
internal class StateKitStateReporter(
    private val executor: Executor,
    private val showDashboard: (sections: Map<String, String>) -> Unit,
    private val addHistory: (store: String, action: String, before: String, after: String) -> Unit
) : GlobalStateObserver {
    private val currentStates = linkedMapOf<String, String>()
    private val stateVersions = mutableMapOf<String, Long>()
    private var lastFormatted: FormattedState? = null

    override fun onStoreCreated(initState: Any) = executor.execute {
        updateDashboard(store = stateDisplayName(initState), state = formatStateOnce(initState))
    }

    override fun onActionProcessed(action: Any, before: Any, after: Any, stateVersion: Long) = executor.execute {
        val store = stateDisplayName(after)
        val beforeText = formatStateOnce(before)
        val afterText = formatStateOnce(after)
        // Calls can arrive out of order, so an older state must not replace a newer one.
        if (store !in currentStates || stateVersion > (stateVersions[store] ?: 0)) {
            stateVersions[store] = stateVersion
            updateDashboard(store, afterText)
        }
        addHistory(store, formatState(action), beforeText, afterText)
    }

    // The state after an action is usually the state before the next one, so the last result is reused.
    private fun formatStateOnce(state: Any): String {
        lastFormatted?.let { if (it.state === state) return it.text }
        return formatState(state).also { lastFormatted = FormattedState(state, it) }
    }

    private fun updateDashboard(store: String, state: String) {
        currentStates[store] = state
        showDashboard(currentStates.toMap())
    }

    private class FormattedState(val state: Any, val text: String)
}
