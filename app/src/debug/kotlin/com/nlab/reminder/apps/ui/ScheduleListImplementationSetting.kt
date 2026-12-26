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

package com.nlab.reminder.apps.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.content.edit
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListImplementation

/**
 * Debug only: chooses the schedule list implementation for comparison (#932 D8). The choice is saved, so it stays
 * after the app restarts, and applies when the Activity is recreated.
 *
 * Choose it with the string extra [EXTRA_KEY] (`view` or `compose`, any case), for example:
 * ```
 * adb shell am start -S -n com.nlab.reminder.debug/com.nlab.reminder.apps.ui.MainActivity \
 *     --es scheduleListImpl compose
 * ```
 * `-S` restarts the app, so the extra is read in `onCreate`. Clearing the app data also clears the choice.
 * The Maestro flows pass the same extra (`maestro/id-contract.md`, Launch arguments).
 *
 * The release source set has an object with the same name that always returns [ScheduleListImplementation.View].
 *
 * @author Thalys
 */
internal object ScheduleListImplementationSetting {
    const val EXTRA_KEY = "scheduleListImpl"
    private const val PREFERENCES_NAME = "debug_schedule_list_implementation"
    private const val PREFERENCE_KEY = "implementation"

    /**
     * Saves the choice from the launch intent and returns the saved choice. The launch intent is read only for a new
     * Activity: after `recreate()` it is still the old intent and would undo a newer choice.
     */
    fun onCreate(activity: Activity, savedInstanceState: Bundle?): ScheduleListImplementation {
        if (savedInstanceState == null) {
            activity.intent.toImplementationOrNull()?.let { save(activity, it) }
        }
        return load(activity)
    }

    /**
     * Saves the choice from a new intent. Returns true when the choice changed, so the caller recreates the Activity.
     */
    fun onNewIntent(activity: Activity, intent: Intent): Boolean {
        val implementation = intent.toImplementationOrNull() ?: return false
        if (implementation == load(activity)) return false
        save(activity, implementation)
        return true
    }

    /**
     * The choice of the launch intent, else the saved choice, without saving it, so a debug screen that reads it
     * (`ScheduleListFormDebugActivity`, #963) leaves MainActivity's choice as it was.
     */
    fun peek(activity: Activity): ScheduleListImplementation =
        activity.intent.toImplementationOrNull() ?: load(activity)

    private fun Intent.toImplementationOrNull(): ScheduleListImplementation? {
        val value = getStringExtra(EXTRA_KEY) ?: return null
        return ScheduleListImplementation.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }

    private fun load(context: Context): ScheduleListImplementation {
        val name = preferences(context).getString(PREFERENCE_KEY, null)
        return ScheduleListImplementation.entries.firstOrNull { it.name == name } ?: ScheduleListImplementation.View
    }

    private fun save(context: Context, implementation: ScheduleListImplementation) {
        // commit: the process may be killed right after (am start -S).
        preferences(context).edit(commit = true) { putString(PREFERENCE_KEY, implementation.name) }
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
