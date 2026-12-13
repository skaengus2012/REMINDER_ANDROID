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

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.first

private const val NANOS_PER_MILLI = 1_000_000L

/**
 * Per-frame scroll log of the spike list (`impl=compose`).
 *
 * On each focus gain of a title or note, and on each IME inset change while a field is focused, it logs every
 * frame for [Spike950ScrollLog.RUN_DURATION_MILLIS]; an IME inset change during a run extends it, so a run covers
 * the whole keyboard animation. A new focus gain ends the run and starts a new one. Between runs it requests no
 * frames, so it does not affect the frame stats of a fling.
 *
 * @author Thalys
 */
@Composable
internal fun Spike950ComposeScrollLogger(
    state: Spike950State,
    listState: LazyListState,
) {
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    LaunchedEffect(state, listState, density, imeInsets) {
        var handledFocusGeneration = state.focusGeneration
        var lastIme = imeInsets.getBottom(density)
        while (true) {
            snapshotFlow {
                ComposeScrollLogTrigger(
                    focusGeneration = state.focusGeneration,
                    hasFocus = state.focusedRowId != null,
                    ime = imeInsets.getBottom(density),
                )
            }.first { trigger ->
                trigger.hasFocus && (trigger.focusGeneration != handledFocusGeneration || trigger.ime != lastIme)
            }

            val run = state.nextScrollRun()
            val cfg = state.configLabel
            val counter = Spike950ScrollSegmentCounter()
            handledFocusGeneration = state.focusGeneration
            lastIme = imeInsets.getBottom(density)
            // Seeded when the trigger fires, so frame 0's dy includes movement applied before the first frame.
            var previousTop: Int? = focusedItemTop(listState, state.focusedRowId)

            val startNanos = withFrameNanos { it }
            var frameNanos = startNanos
            var deadlineNanos = startNanos + Spike950ScrollLog.RUN_DURATION_MILLIS * NANOS_PER_MILLI
            var frame = 0
            var lastTop: Int? = null
            var lastBottom: Int? = null
            var lastViewportBottom = 0
            while (frameNanos < deadlineNanos && state.focusGeneration == handledFocusGeneration) {
                val rowId = state.focusedRowId
                val layoutInfo = listState.layoutInfo
                val itemInfo = rowId?.let { id -> layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } }
                val top = itemInfo?.let { it.offset - layoutInfo.viewportStartOffset }
                val bottom = itemInfo?.let { it.offset + it.size - layoutInfo.viewportStartOffset }
                val viewportBottom = layoutInfo.viewportSize.height
                val ime = imeInsets.getBottom(density)
                if (ime != lastIme) {
                    lastIme = ime
                    deadlineNanos = frameNanos + Spike950ScrollLog.RUN_DURATION_MILLIS * NANOS_PER_MILLI
                }
                val dy = if (top != null && previousTop != null) previousTop - top else 0
                previousTop = top
                counter.onFrame(dy)
                Spike950ScrollLog.logFrame(
                    impl = Spike950ScrollLog.IMPL_COMPOSE,
                    run = run,
                    cfg = cfg,
                    frame = frame,
                    timeMillis = (frameNanos - startNanos) / NANOS_PER_MILLI,
                    rowId = rowId ?: -1,
                    top = top,
                    bottom = bottom,
                    viewportBottom = viewportBottom,
                    ime = ime,
                    dy = dy,
                )
                lastTop = top
                lastBottom = bottom
                lastViewportBottom = viewportBottom
                frame++
                frameNanos = withFrameNanos { it }
            }
            state.lastScrollSummary = Spike950ScrollLog.logSummary(
                impl = Spike950ScrollLog.IMPL_COMPOSE,
                run = run,
                counter = counter,
                gapBottomPx = lastBottom?.let { lastViewportBottom - it },
                gapTopPx = lastTop,
                density = density.density,
            )
        }
    }
}

/** The focused item's top in list viewport coordinates, or null when it is not laid out. */
private fun focusedItemTop(listState: LazyListState, rowId: Int?): Int? {
    val layoutInfo = listState.layoutInfo
    val itemInfo = rowId?.let { id -> layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } }
    return itemInfo?.let { it.offset - layoutInfo.viewportStartOffset }
}

private data class ComposeScrollLogTrigger(
    val focusGeneration: Int,
    val hasFocus: Boolean,
    val ime: Int,
)
