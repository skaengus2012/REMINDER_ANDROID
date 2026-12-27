/*
 * Copyright (C) 2025 The N's lab Open Source Project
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

package com.nlab.reminder.apps.startup.init

import android.content.Context
import androidx.startup.Initializer
import com.nlab.reminder.apps.statekit.StateHistory
import com.nlab.reminder.apps.statekit.StateKitStateReporter
import com.nlab.statekit.foundation.plugins.GlobalEffect
import com.nlab.statekit.foundation.plugins.StateKitPlugin
import io.github.openflocon.flocon.Flocon
import io.github.openflocon.flocon.FloconConnectionState
import io.github.openflocon.flocon.connectionState
import io.github.openflocon.flocon.plugins.dashboard.dashboardPlugin
import io.github.openflocon.flocon.plugins.dashboard.dsl.plainText
import io.github.openflocon.flocon.plugins.dashboard.dsl.registerDashboard
import io.github.openflocon.flocon.plugins.dashboard.dsl.section
import io.github.openflocon.flocon.tables.model.TableColumnConfig
import io.github.openflocon.flocon.tables.model.TableItem
import io.github.openflocon.flocon.tables.tablePlugin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import java.util.concurrent.Executors

/**
 * @author Doohyun
 */
internal class StateKitPluginDebugBuildInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        StateKitPlugin.configGlobalStore { currentConfiguration ->
            val defaultEffects = currentConfiguration.defaultEffects + GlobalEffect { action, current ->
                Timber.tag(tag = "reduce.trace").d(
                    message = "action: ${action::class.qualifiedName}, current: ${current::class.qualifiedName}"
                )
            }
            currentConfiguration.copy(
                defaultEffects = defaultEffects,
                defaultStateObservers = currentConfiguration.defaultStateObservers + createFloconStateReporter()
            )
        }
    }

    override fun dependencies() = listOf(
        StateKitPluginInitializer::class.java
    )
}

private const val FLOCON_STATE_KEY = "StateKit"

private fun createFloconStateReporter(): StateKitStateReporter {
    // A single thread keeps the order of the reports.
    val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "StateKitStateReporter").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }
    val reporter = StateKitStateReporter(
        executor = executor,
        showDashboard = { sections ->
            Flocon.dashboardPlugin.registerDashboard(id = FLOCON_STATE_KEY) {
                sections.forEach { (store, state) ->
                    section(name = store) { plainText(label = "state", value = state) }
                }
            }
        },
        addHistory = { history -> Flocon.tablePlugin.registerItems(listOf(history.toTableItem())) }
    )
    CoroutineScope(executor.asCoroutineDispatcher()).launch {
        Flocon.connectionState
            .map { it is FloconConnectionState.Connected }
            .distinctUntilChanged()
            .collect { connected -> reporter.onConnectionChanged(connected) }
    }
    return reporter
}

// The table DSL uses the time of sending, but a history can be sent long after it occurred.
private fun StateHistory.toTableItem() = TableItem(
    id = UUID.randomUUID().toString(),
    name = FLOCON_STATE_KEY,
    createdAt = occurredAt,
    columns = listOf(
        TableColumnConfig(columnName = "store", value = store),
        TableColumnConfig(columnName = "action", value = action),
        TableColumnConfig(columnName = "before", value = before),
        TableColumnConfig(columnName = "after", value = after)
    )
)
