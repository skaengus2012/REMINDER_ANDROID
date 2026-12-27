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
import com.nlab.reminder.apps.statekit.StateKitStateReporter
import com.nlab.statekit.foundation.plugins.GlobalEffect
import com.nlab.statekit.foundation.plugins.StateKitPlugin
import io.github.openflocon.flocon.Flocon
import io.github.openflocon.flocon.plugins.dashboard.dashboardPlugin
import io.github.openflocon.flocon.plugins.dashboard.dsl.plainText
import io.github.openflocon.flocon.plugins.dashboard.dsl.registerDashboard
import io.github.openflocon.flocon.plugins.dashboard.dsl.section
import io.github.openflocon.flocon.tables.dsl.table
import io.github.openflocon.flocon.tables.tablePlugin
import timber.log.Timber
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

private fun createFloconStateReporter() = StateKitStateReporter(
    // A single thread keeps the order of the reports.
    executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "StateKitStateReporter").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    },
    showDashboard = { sections ->
        Flocon.dashboardPlugin.registerDashboard(id = FLOCON_STATE_KEY) {
            sections.forEach { (store, state) ->
                section(name = store) { plainText(label = "state", value = state) }
            }
        }
    },
    addHistory = { store, action, before, after ->
        Flocon.tablePlugin.table(tableName = FLOCON_STATE_KEY) {
            column(name = "store", value = store)
            column(name = "action", value = action)
            column(name = "before", value = before)
            column(name = "after", value = after)
        }
    }
)
