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

package com.nlab.reminder.core.component.schedulelist.ui.content.compose

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * One focus group for the text fields of a list row (#961), reused by the forms of #963.
 *
 * [onFocusChanged] gets whether any field of the group has focus, so moving between the fields of one row is not a
 * loss (the View's combined focus of title, note and detail). The row's buttons are inside the group too, so a
 * hardware keyboard or D-pad that focuses one counts as the row being focused; touch never focuses them.
 */
internal fun Modifier.scheduleListEditFocusGroup(onFocusChanged: (hasFocus: Boolean) -> Unit): Modifier =
    onFocusChanged { state -> onFocusChanged(state.hasFocus) }.focusGroup()

/**
 * Keeps a row's fields from taking focus while a press on it could still become a long-press drag (#950 C4).
 *
 * The text field's long press fires on a timer, with no event the list's drag could consume first, and asks for
 * focus. While [setGuarded] is on, the row's `focusProperties` refuse it, so the row being edited keeps its focus.
 * Keep [shouldGuard] and [setGuarded] the same instances, or the gesture restarts. The guard is set on the DOWN
 * when [shouldGuard] says so and cleared when the last finger lifts or the gesture ends,
 * in the Initial pass, before the field handles the lift: a tap still focuses the field. Consumes nothing.
 */
internal fun Modifier.scheduleListEditPressGuard(
    shouldGuard: () -> Boolean,
    setGuarded: (Boolean) -> Unit,
): Modifier = pointerInput(shouldGuard, setGuarded) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (shouldGuard().not()) return@awaitEachGesture
        setGuarded(true)
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
            } while (event.changes.any { it.pressed })
        } finally {
            setGuarded(false)
        }
    }
}
