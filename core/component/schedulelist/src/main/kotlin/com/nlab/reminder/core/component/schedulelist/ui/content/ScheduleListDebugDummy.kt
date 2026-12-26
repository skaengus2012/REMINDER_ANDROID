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

package com.nlab.reminder.core.component.schedulelist.ui.content

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Debug only: rows that [ScheduleListContent] adds to the list it is given, so rows that no screen shows yet can be
 * compared between the View list and the Compose list on the device (#932). Both lists get the same rows.
 * Release builds always use [None].
 *
 * @author Thalys
 */
enum class ScheduleListDebugDummy {
    /** The list as given. */
    None,

    /** 8 group headers with 2 sub group headers each; the plans of the list are spread over the sub groups (#967). */
    GroupHeaders,
}

/**
 * Provides the [ScheduleListDebugDummy] that [ScheduleListContent] applies. Static, because the value changes only
 * when the Activity is recreated.
 *
 * @author Thalys
 */
val LocalScheduleListDebugDummy: ProvidableCompositionLocal<ScheduleListDebugDummy> =
    staticCompositionLocalOf { ScheduleListDebugDummy.None }
