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
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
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

/**
 * A form field's press while the form is not focused, as the View's form (#963 device checks, item 18): a tap focuses
 * the field as before; a long press neither selects text nor focuses the field while it is held, and the lift after it
 * focuses the field ([onLongPressRelease]), as the View's `EditText` takes focus on the lift.
 *
 * On the DOWN, when [shouldGuard] says so, [setGuarded] turns on, so the fields' `focusProperties` refuse the focus the
 * field's own long press asks for. A lift within the long-press timeout is a tap: the guard clears in the Initial pass,
 * before the field handles the lift. After the timeout, the field's long press has run without focus (its selection
 * change is dropped by the form's accepted values; its haptic is muted by the row while the form is not focused) and
 * it consumes the lift, so the field takes no tap: the guard clears in the lift's Initial pass and [onLongPressRelease]
 * runs after its Final pass. A press that something else took before the timeout (the list scrolled) or a cancelled
 * one does nothing more, so the scroll still flings. [onLongPressLift] runs in the Initial pass of a lift that will
 * focus, before the field handles it; [onUnguardedLongPress] when a press that is not guarded (the form is focused)
 * outlasts the timeout. Only the timeout's delay is waited; no clock is read. Consumes nothing. Keep the lambdas the
 * same instances, or the gesture restarts.
 */
internal fun Modifier.scheduleListFormPressGuard(
    shouldGuard: () -> Boolean,
    setGuarded: (Boolean) -> Unit,
    onLongPressLift: () -> Unit,
    onLongPressRelease: () -> Unit,
    onUnguardedLongPress: () -> Unit,
): Modifier = pointerInput(shouldGuard, setGuarded, onLongPressLift, onLongPressRelease, onUnguardedLongPress) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (shouldGuard().not()) {
            val lifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { awaitAllUp(onTaken = {}) }
            if (lifted == null) onUnguardedLongPress()
            return@awaitEachGesture
        }
        setGuarded(true)
        var guarded = true
        try {
            var taken = false
            val tapped = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                awaitAllUp(onTaken = { taken = true })
            }
            if (tapped != null) return@awaitEachGesture
            // After the timeout the field's own long press consumes every move, so only a press taken before it (a
            // scroll) counts. A lift that is already consumed is a cancelled gesture.
            val up = awaitAllUp(onTaken = {})
            val focuses = taken.not() && up.changes.none { it.isConsumed }
            if (focuses) onLongPressLift()
            setGuarded(false)
            guarded = false
            awaitPointerEvent(PointerEventPass.Final)
            if (focuses) onLongPressRelease()
        } finally {
            if (guarded) setGuarded(false)
        }
    }
}

/**
 * Waits in the Initial pass for the event that lifts the last finger and returns it before the other handlers see it.
 * [onTaken] is called when another handler consumed an event of the press before (the Final pass of each earlier one).
 */
private suspend fun AwaitPointerEventScope.awaitAllUp(onTaken: () -> Unit): PointerEvent {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        if (event.changes.none { it.pressed }) return event
        if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) onTaken()
    }
}
