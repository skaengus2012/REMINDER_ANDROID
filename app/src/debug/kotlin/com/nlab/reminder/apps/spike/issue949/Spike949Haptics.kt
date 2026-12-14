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

package com.nlab.reminder.apps.spike.issue949

import android.os.Handler
import android.os.Looper
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.TextRange

/**
 * Haptic filter of one spike field, provided as `LocalHapticFeedback` around its `BasicTextField` (Q-5, OQ-9).
 * Never merged.
 * - `Haptic: OQ9`: `LongPress` always passes. Any other type (the text field sends `TextHandleMove` for handle and
 *   cursor moves) is dropped when the handle that moved lands at or before the prefix boundary (`base`), which is a
 *   snap caused by the prefix.
 * - `Haptic: View`: every type is dropped while the selection starts at or before the boundary, like
 *   `isHapticFeedbackEnabled = selStart > prefixLength` (`ScheduleDetailsEditText.kt:256-261`).
 * - `Haptic: Off`: no filter (the control).
 *
 * The text field calls this before it commits the selection the haptic belongs to, so the OQ9 and View decisions are
 * taken one main-thread post later, against the committed selection. The selection at call time is kept to tell which
 * end moved. Touches on the prefix itself never reach the field (the tap blocker), so they need no filter here.
 *
 * @author Thalys
 */
internal class Spike949HapticFeedback(
    private val delegate: HapticFeedback,
    private val field: Spike949FieldState,
    private val state: Spike949State,
) : HapticFeedback {
    private val handler = Handler(Looper.getMainLooper())

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        val mode = state.hapticMode
        val before = field.textFieldState.selection
        when {
            mode == Spike949HapticMode.OFF -> pass(hapticFeedbackType, mode, before, after = null, reason = "off")
            mode == Spike949HapticMode.OQ9 && hapticFeedbackType == HapticFeedbackType.LongPress -> {
                pass(hapticFeedbackType, mode, before, after = null, reason = "long-press")
            }

            else -> handler.post { decide(hapticFeedbackType, mode, before) }
        }
    }

    private fun decide(type: HapticFeedbackType, mode: Spike949HapticMode, before: TextRange) {
        val after = field.textFieldState.selection
        val boundary = field.base
        when (mode) {
            Spike949HapticMode.OQ9 -> {
                val moved = movedOffset(before = before, after = after)
                if (moved <= boundary) drop(type, mode, before, after, reason = "moved=$moved<=boundary=$boundary")
                else pass(type, mode, before, after, reason = "moved=$moved")
            }

            Spike949HapticMode.VIEW -> {
                if (after.min <= boundary) drop(type, mode, before, after, reason = "start=${after.min}<=boundary=$boundary")
                else pass(type, mode, before, after, reason = "start=${after.min}")
            }

            Spike949HapticMode.OFF -> pass(type, mode, before, after, reason = "off")
        }
    }

    /**
     * The offset of the handle that moved: the start when it changed, else the end when it changed, else the start
     * (no change means the move was snapped back, which here only the prefix boundary does).
     */
    private fun movedOffset(before: TextRange, after: TextRange): Int = when {
        after.min != before.min -> after.min
        after.max != before.max -> after.max
        else -> after.min
    }

    private fun pass(
        type: HapticFeedbackType,
        mode: Spike949HapticMode,
        before: TextRange,
        after: TextRange?,
        reason: String,
    ) {
        delegate.performHapticFeedback(type)
        report(decision = "passed", type = type, mode = mode, before = before, after = after, reason = reason)
    }

    private fun drop(
        type: HapticFeedbackType,
        mode: Spike949HapticMode,
        before: TextRange,
        after: TextRange?,
        reason: String,
    ) {
        report(decision = "dropped", type = type, mode = mode, before = before, after = after, reason = reason)
    }

    private fun report(
        decision: String,
        type: HapticFeedbackType,
        mode: Spike949HapticMode,
        before: TextRange,
        after: TextRange?,
        reason: String,
    ) {
        state.onHaptic(
            "haptic field=${field.label} type=$type mode=${mode.label} $decision " +
                "before=${before.describe()} after=${after?.describe() ?: "-"} $reason"
        )
    }
}
