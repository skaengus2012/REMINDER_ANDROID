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

import android.content.Intent
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListDebugDummy

/**
 * Debug only: chooses the dummy rows that the schedule list adds, so rows that no screen shows yet can be compared
 * between the View list and the Compose list (#932, #967).
 *
 * Choose them with the string extra [EXTRA_KEY] (`groupHeaders`, any case; `none` or anything else turns them off),
 * for example:
 * ```
 * adb shell am start -S -n com.nlab.reminder.debug/com.nlab.reminder.apps.ui.MainActivity \
 *     --es scheduleListDummy groupHeaders
 * ```
 * Unlike the list implementation, the choice is not saved: it is read from the Activity intent, so it stays after a
 * rotation or a process restore, and a start from the launcher turns it off.
 * The Maestro flows pass the same extra (`maestro/id-contract.md`, Launch arguments).
 *
 * The release source set has an object with the same name that always returns [ScheduleListDebugDummy.None].
 *
 * @author Thalys
 */
internal object ScheduleListDebugDummySetting {
    const val EXTRA_KEY = "scheduleListDummy"

    /** The dummy rows that [intent] asks for. Call it with the Activity intent in every `onCreate`. */
    fun of(intent: Intent?): ScheduleListDebugDummy {
        val value = intent?.getStringExtra(EXTRA_KEY) ?: return ScheduleListDebugDummy.None
        return ScheduleListDebugDummy.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
            ?: ScheduleListDebugDummy.None
    }

    /**
     * Whether [newIntent] asks for other dummy rows than [currentIntent]. Call it before `setIntent`, so the caller
     * recreates the Activity only when the choice changed.
     */
    fun isChanged(currentIntent: Intent?, newIntent: Intent): Boolean = of(currentIntent) != of(newIntent)
}
