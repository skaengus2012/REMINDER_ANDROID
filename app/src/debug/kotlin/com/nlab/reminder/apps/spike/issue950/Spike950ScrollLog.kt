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

package com.nlab.reminder.apps.spike.issue950

import android.util.Log
import java.util.Locale
import kotlin.math.abs

/**
 * Log format shared by the Compose and View scroll loggers of the #950 spike, so a run can be filtered with
 * `adb logcat -s Spike950` and the two lists compared side by side:
 * ```
 * scroll impl=<compose|view> run=<n> cfg=<render,detector,disable,biv> f=<frame> t=<ms> row=<id> top=<px> bottom=<px> vpBottom=<px> ime=<px> dy=<px>
 * summary impl=<compose|view> run=<n> segments=<n> reversals=<n> totalDy=<px> gapBottom=<px>/<dp> gapTop=<px>/<dp>
 * ```
 * `top`/`bottom` are the focused row's edges in list viewport coordinates (`na` when the row is not laid out),
 * `vpBottom` the visible list bottom, `dy` the focused row's movement this frame, previous top minus top (positive
 * when the content moves up; 0 when the row is not laid out in this frame or the previous one). Both loggers
 * compute `dy` this way, so it also covers scrolls a scroll listener would not report.
 *
 * @author Thalys
 */
internal object Spike950ScrollLog {
    const val TAG = "Spike950"
    const val IMPL_COMPOSE = "compose"
    const val IMPL_VIEW = "view"

    /** How long a run logs after its last trigger (focus gain or IME inset change). */
    const val RUN_DURATION_MILLIS = 2_000L

    fun logFrame(
        impl: String,
        run: Int,
        cfg: String,
        frame: Int,
        timeMillis: Long,
        rowId: Int,
        top: Int?,
        bottom: Int?,
        viewportBottom: Int,
        ime: Int,
        dy: Int,
    ) {
        Log.d(
            TAG,
            "scroll impl=$impl run=$run cfg=$cfg f=$frame t=$timeMillis row=$rowId " +
                "top=${top ?: "na"} bottom=${bottom ?: "na"} vpBottom=$viewportBottom ime=$ime dy=$dy"
        )
    }

    /**
     * Logs the summary of a run and returns the line.
     * @param gapBottomPx viewport bottom minus row bottom at the last frame, or null when the row was not laid out.
     * @param gapTopPx row top minus viewport top at the last frame, or null when the row was not laid out.
     */
    fun logSummary(
        impl: String,
        run: Int,
        counter: Spike950ScrollSegmentCounter,
        gapBottomPx: Int?,
        gapTopPx: Int?,
        density: Float,
    ): String {
        val line = "summary impl=$impl run=$run segments=${counter.segments} reversals=${counter.reversals} " +
            "totalDy=${counter.totalDy} gapBottom=${formatGap(gapBottomPx, density)} " +
            "gapTop=${formatGap(gapTopPx, density)}"
        Log.d(TAG, line)
        return line
    }

    private fun formatGap(px: Int?, density: Float): String =
        if (px == null) "na/na"
        else "$px/" + "%.1f".format(Locale.US, px / density)
}

/**
 * Counts scroll segments of one run, frame by frame.
 * - A segment is a run of frames with scroll movement.
 * - A new segment starts after [STILL_FRAMES_TO_END_SEGMENT] frames without movement, or on a direction change,
 *   which is also counted as a reversal (also when the opposite movement comes after a pause).
 * - [totalDy] is the sum of the absolute scroll of every frame, so a scroll that goes and comes back is not 0.
 *
 * @author Thalys
 */
internal class Spike950ScrollSegmentCounter {
    var segments: Int = 0
        private set
    var reversals: Int = 0
        private set
    var totalDy: Int = 0
        private set

    private var direction: Int = 0
    private var stillFrames: Int = 0
    private var inSegment: Boolean = false

    fun onFrame(dy: Int) {
        if (dy == 0) {
            if (inSegment) {
                stillFrames++
                if (stillFrames >= STILL_FRAMES_TO_END_SEGMENT) {
                    inSegment = false
                }
            }
            return
        }
        val newDirection = if (dy > 0) 1 else -1
        val directionChanged = direction != 0 && newDirection != direction
        if (directionChanged) {
            reversals++
        }
        if (inSegment.not() || directionChanged) {
            segments++
        }
        inSegment = true
        stillFrames = 0
        direction = newDirection
        totalDy += abs(dy)
    }

    private companion object {
        const val STILL_FRAMES_TO_END_SEGMENT = 3
    }
}
