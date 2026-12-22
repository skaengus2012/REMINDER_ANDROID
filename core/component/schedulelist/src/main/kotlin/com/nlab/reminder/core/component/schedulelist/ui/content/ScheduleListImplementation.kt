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
 * Which list [ScheduleListContent] shows. The Compose list is built next to the View list (#932) and is chosen only
 * by a debug build for comparison; release builds use [View].
 *
 * @author Thalys
 */
enum class ScheduleListImplementation {
    View,
    Compose,
}

/**
 * Provides the [ScheduleListImplementation] that [ScheduleListContent] shows. Static, because the value changes only
 * when the Activity is recreated.
 *
 * @author Thalys
 */
val LocalScheduleListImplementation: ProvidableCompositionLocal<ScheduleListImplementation> =
    staticCompositionLocalOf { ScheduleListImplementation.View }
