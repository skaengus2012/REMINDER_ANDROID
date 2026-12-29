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

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.withContext

/**
 * Calls [onFrame] once per frame with the length of that frame in milliseconds, for the list's auto scrolls (the
 * drag's, #958, and drag-to-select's, #959), until the coroutine is cancelled or a segment of 60 seconds has played
 * (callers that need longer loop).
 *
 * The time comes from a linear animation whose value is its played time, so the animation system keeps the clock and
 * no code reads a time stamp. It runs with a duration scale of 1: the View's auto scrolls measure real time, so the
 * developer animator scale does not change their speed. The first frame, of length 0, is not reported, so a caller
 * that restarts the clock (after another scroll stopped it) skips one frame each time.
 */
internal suspend fun awaitScheduleListFrames(onFrame: (frameMillis: Float) -> Unit) {
    withContext(UnscaledMotionDurationScale) {
        var playedMillis = 0f
        animate(
            initialValue = 0f,
            targetValue = FRAME_CLOCK_SEGMENT_MILLIS.toFloat(),
            animationSpec = FrameClockSpec
        ) { value, _ ->
            val frameMillis = value - playedMillis
            playedMillis = value
            if (frameMillis > 0f) onFrame(frameMillis)
        }
    }
}

/**
 * The length of one run of the clock's animation: 10 minutes, longer than any drag, so a run never ends while an auto
 * scroll goes on (a new run skips its first frame) (#958). Its float value stays exact well below 1 ms.
 */
private const val FRAME_CLOCK_SEGMENT_MILLIS = 600_000

/** A linear animation whose value is its played time in milliseconds. */
private val FrameClockSpec = tween<Float>(durationMillis = FRAME_CLOCK_SEGMENT_MILLIS, easing = LinearEasing)

/** Real-time animation, whatever the developer animator scale. */
private object UnscaledMotionDurationScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}
