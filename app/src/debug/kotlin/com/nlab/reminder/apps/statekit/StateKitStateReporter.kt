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

/**
 * Keeps the latest state of each store, and reports the current states and the history of actions.
 *
 * @author Doohyun
 */
internal class StateKitStateReporter(
    private val showDashboard: (sections: Map<String, String>) -> Unit,
    private val addHistory: (store: String, action: String, before: String, after: String) -> Unit
) : GlobalStateObserver {
    private val lock = Any()
    private val currentStates = linkedMapOf<String, String>()
    private val stateVersions = mutableMapOf<String, Long>()

    override fun onStoreCreated(initState: Any) = synchronized(lock) {
        updateDashboard(store = stateDisplayName(initState), state = formatState(initState))
    }

    override fun onActionProcessed(action: Any, before: Any, after: Any, stateVersion: Long) = synchronized(lock) {
        val store = stateDisplayName(after)
        val afterText = formatState(after)
        // Calls can arrive out of order, so an older state must not replace a newer one.
        if (store !in currentStates || stateVersion > (stateVersions[store] ?: 0)) {
            stateVersions[store] = stateVersion
            updateDashboard(store, afterText)
        }
        addHistory(store, formatState(action), formatState(before), afterText)
    }

    private fun updateDashboard(store: String, state: String) {
        currentStates[store] = state
        showDashboard(currentStates.toMap())
    }
}
