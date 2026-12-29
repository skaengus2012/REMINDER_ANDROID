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
import android.content.Intent
import android.os.Bundle
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListImplementation

/**
 * Release: the schedule list is always the View list. The debug source set has an object with the same name that
 * lets a debug build choose the Compose list (#932 D8).
 *
 * @author Thalys
 */
@Suppress("UNUSED_PARAMETER")
internal object ScheduleListImplementationSetting {
    fun onCreate(activity: Activity, savedInstanceState: Bundle?): ScheduleListImplementation =
        ScheduleListImplementation.View

    fun onNewIntent(activity: Activity, intent: Intent): Boolean = false
}
