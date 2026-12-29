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

import com.nlab.reminder.core.component.schedulelist.ui.content.CompletionUpdate
import com.nlab.reminder.core.data.model.ScheduleId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Lets one pass through per key, then keeps that key closed for [window].
 *
 * The window starts at the pass and is waited with [delay] in [scope], so no clock is read and tests run in virtual
 * time. When [scope] is cancelled, the waiting ends and the key opens again.
 * Call [tryPass] on the thread of [scope]'s dispatcher (the main thread for a UI scope).
 *
 * @author Thalys
 */
internal class ScheduleListThrottleGate<K>(
    private val scope: CoroutineScope,
    private val window: Duration = DEFAULT_WINDOW,
) {
    private val closedKeys = hashSetOf<K>()

    /** True when [key] is open; the key is then closed for [window]. */
    fun tryPass(key: K): Boolean {
        if (closedKeys.add(key).not()) return false
        // Undispatched, so the window starts at the pass and not after the next dispatch.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                delay(window)
            } finally {
                closedKeys.remove(key)
            }
        }
        return true
    }

    companion object {
        /** The View list's click throttle (`throttleClicks()`). */
        val DEFAULT_WINDOW: Duration = 500.milliseconds
    }
}

/**
 * A tap on the complete button of a Content row (#965).
 *
 * Dropped in selection mode, before [gate] is used, and while [gate] is closed for the schedule; otherwise
 * [updateCompletion] gets [update]. The caller builds [update] with the opposite of the completion the row shows.
 */
internal fun toggleScheduleListCompletion(
    update: CompletionUpdate,
    selectionMode: Boolean,
    gate: ScheduleListThrottleGate<ScheduleId>,
    updateCompletion: (CompletionUpdate) -> Unit,
) {
    if (selectionMode) return
    if (gate.tryPass(update.id).not()) return
    updateCompletion(update)
}

/**
 * The completion toggle is waiting to apply (#822 in the #932 contract): the row shows a completion that differs from
 * the one saved on the schedule. That is from a tap until the completion work saves it and the row may move, and also
 * for the sync delay (300 ms) after a completion changed elsewhere or a completed row newly shown, because later syncs
 * apply late.
 */
internal fun scheduleListContentCompletionPending(completionChecked: Boolean, savedComplete: Boolean): Boolean =
    completionChecked != savedComplete
