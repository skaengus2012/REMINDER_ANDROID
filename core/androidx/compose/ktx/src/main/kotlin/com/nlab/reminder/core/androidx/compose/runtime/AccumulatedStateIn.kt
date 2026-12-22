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

package com.nlab.reminder.core.androidx.compose.runtime

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn

/**
 * Accumulates the values of this [StateFlow] with [accumulator] and shares the result as a [StateFlow].
 *
 * The first value is [initialValueTransform] applied to the current value.
 *
 * @author Thalys
 */
internal fun <T, R> StateFlow<T>.accumulatedStateIn(
    scope: CoroutineScope,
    started: SharingStarted,
    accumulator: (prev: R, next: T) -> R,
    initialValueTransform: (T) -> R,
): StateFlow<R> {
    val initialValue = initialValueTransform(value)
    return scan(initial = initialValue, operation = accumulator).stateIn(
        scope = scope,
        started = started,
        initialValue = initialValue
    )
}
