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

package com.nlab.reminder.core.component.schedulelist.content

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.PI
import kotlin.math.cos

/**
 * The bottom app bar background alpha the list asks for: 1 while the list can scroll further down (the last rows are
 * behind the bar), otherwise 0. Null means unknown, and the current alpha is kept.
 *
 * @author Thalys
 */
internal fun scheduleListBottomAppbarTargetAlpha(
    display: ScheduleListDisplay,
    viewportHeight: Int,
    visibleItemCount: Int,
    canScrollForward: Boolean,
): Float? = when {
    display !is ScheduleListDisplay.Shown -> null
    viewportHeight <= 0 -> null
    display.items.isEmpty() -> 0f
    visibleItemCount <= 0 -> null
    canScrollForward -> 1f
    else -> 0f
}

/**
 * Applies [targets] to the bottom app bar alpha as the View list does: the first known target is set at once, and a
 * later different target is animated from the current alpha. A newer target cancels a running animation.
 *
 * @param animateAlpha animates from the first to the second value and reports each frame to the callback.
 * @author Thalys
 */
internal suspend fun driveScheduleListBottomAppbarAlpha(
    targets: Flow<Float?>,
    currentAlpha: () -> Float,
    setAlpha: (Float) -> Unit,
    animateAlpha: suspend (from: Float, to: Float, onValue: (Float) -> Unit) -> Unit,
) {
    var isFirst = true
    targets.filterNotNull().collectLatest { target ->
        if (isFirst) {
            isFirst = false
            setAlpha(target)
        } else {
            val current = currentAlpha()
            if (current != target) {
                animateAlpha(current, target, setAlpha)
            }
        }
    }
}

/**
 * The curve of the platform `AccelerateDecelerateInterpolator`, the default of `ValueAnimator` used by the View list.
 *
 * @author Thalys
 */
internal fun accelerateDecelerateEasing(fraction: Float): Float =
    (cos((fraction + 1) * PI) / 2.0).toFloat() + 0.5f
