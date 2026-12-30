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

private const val DEFAULT_REFRESH_RATE = 60f

/**
 * Interval between two steps of sending, which is one frame of [maxRefreshRate].
 *
 * @author Doohyun
 */
internal fun sendIntervalMillisOf(maxRefreshRate: Float?): Long {
    val refreshRate = maxRefreshRate?.takeIf { it > 0f } ?: DEFAULT_REFRESH_RATE
    return (1000 / refreshRate).toLong().coerceAtLeast(1)
}
