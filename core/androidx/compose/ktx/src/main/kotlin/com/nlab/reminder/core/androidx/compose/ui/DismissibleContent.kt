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

package com.nlab.reminder.core.androidx.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Composes [content] while [value] is not null, and keeps composing it with the last value
 * after [value] becomes null, so that the content can animate out.
 *
 * While [value] is null, `isDismissing` is true. The content must call `onDismissed`
 * when its exit animation ends, which removes it.
 *
 * @author Doohyun
 */
@Composable
fun <T : Any> DismissibleContent(
    value: T?,
    content: @Composable (value: T, isDismissing: Boolean, onDismissed: () -> Unit) -> Unit
) {
    var lastValue by remember { mutableStateOf<T?>(null) }
    SideEffect {
        if (value != null) {
            lastValue = value
        }
    }
    val displayValue = value ?: lastValue ?: return
    content(displayValue, value == null) { lastValue = null }
}
