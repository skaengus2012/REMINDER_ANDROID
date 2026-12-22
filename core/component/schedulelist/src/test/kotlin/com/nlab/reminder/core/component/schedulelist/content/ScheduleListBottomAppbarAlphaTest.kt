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

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class ScheduleListBottomAppbarAlphaTest {
    private val items = listOf(genContentItem())

    @Test
    fun `Given list hidden, When target read, Then target is unknown`() {
        assertThat(
            scheduleListBottomAppbarTargetAlpha(
                display = ScheduleListDisplay.Hidden,
                viewportHeight = 100,
                visibleItemCount = 0,
                canScrollForward = false
            ),
            equalTo(null)
        )
    }

    @Test
    fun `Given viewport not measured, When target read, Then target is unknown`() {
        assertThat(
            scheduleListBottomAppbarTargetAlpha(
                display = shown(items),
                viewportHeight = 0,
                visibleItemCount = 1,
                canScrollForward = true
            ),
            equalTo(null)
        )
    }

    @Test
    fun `Given no items, When target read, Then target is 0`() {
        assertThat(
            scheduleListBottomAppbarTargetAlpha(
                display = shown(emptyList()),
                viewportHeight = 100,
                visibleItemCount = 0,
                canScrollForward = false
            ),
            equalTo(0f)
        )
    }

    @Test
    fun `Given items not laid out yet, When target read, Then target is unknown`() {
        assertThat(
            scheduleListBottomAppbarTargetAlpha(
                display = shown(items),
                viewportHeight = 100,
                visibleItemCount = 0,
                canScrollForward = false
            ),
            equalTo(null)
        )
    }

    @Test
    fun `Given list can scroll further down, When target read, Then target is 1`() {
        assertThat(
            scheduleListBottomAppbarTargetAlpha(
                display = shown(items),
                viewportHeight = 100,
                visibleItemCount = 1,
                canScrollForward = true
            ),
            equalTo(1f)
        )
    }

    @Test
    fun `Given list cannot scroll further down, When target read, Then target is 0`() {
        assertThat(
            scheduleListBottomAppbarTargetAlpha(
                display = shown(items),
                viewportHeight = 100,
                visibleItemCount = 1,
                canScrollForward = false
            ),
            equalTo(0f)
        )
    }

    @Test
    fun `Given first known target, When driven, Then alpha is set without animation`() = runTest {
        val targets = MutableSharedFlow<Float?>()
        var alpha = 0.3f
        val animations = mutableListOf<Pair<Float, Float>>()
        backgroundScope.launch {
            driveScheduleListBottomAppbarAlpha(
                targets = targets,
                currentAlpha = { alpha },
                setAlpha = { alpha = it },
                animateAlpha = { from, to, _ -> animations += from to to }
            )
        }
        runCurrent()

        targets.emit(null)
        targets.emit(1f)
        runCurrent()

        assertThat(alpha, equalTo(1f))
        assertThat(animations, equalTo(emptyList()))
    }

    @Test
    fun `Given first target set, When another target arrives, Then alpha animates from current value`() = runTest {
        val targets = MutableSharedFlow<Float?>()
        var alpha = 0f
        val animations = mutableListOf<Pair<Float, Float>>()
        backgroundScope.launch {
            driveScheduleListBottomAppbarAlpha(
                targets = targets,
                currentAlpha = { alpha },
                setAlpha = { alpha = it },
                animateAlpha = { from, to, onValue ->
                    animations += from to to
                    onValue(to)
                }
            )
        }
        runCurrent()

        targets.emit(1f)
        targets.emit(1f)
        targets.emit(0f)
        runCurrent()

        assertThat(animations, equalTo(listOf(1f to 0f)))
        assertThat(alpha, equalTo(0f))
    }

    @Test
    fun `Given animation running, When newer target arrives, Then running animation is cancelled`() = runTest {
        val targets = MutableSharedFlow<Float?>()
        var alpha = 0f
        val cancelled = CompletableDeferred<Unit>()
        val animations = mutableListOf<Pair<Float, Float>>()
        backgroundScope.launch {
            driveScheduleListBottomAppbarAlpha(
                targets = targets,
                currentAlpha = { alpha },
                setAlpha = { alpha = it },
                animateAlpha = { from, to, onValue ->
                    animations += from to to
                    if (to == 1f) {
                        onValue(0.4f)
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled.complete(Unit)
                        }
                    } else {
                        onValue(to)
                    }
                }
            )
        }
        runCurrent()

        targets.emit(0f)
        targets.emit(1f)
        runCurrent()
        targets.emit(0f)
        runCurrent()

        assertThat(cancelled.isCompleted, equalTo(true))
        assertThat(animations, equalTo(listOf(0f to 1f, 0.4f to 0f)))
        assertThat(alpha, equalTo(0f))
    }

    @Test
    fun `Given fractions, When accelerate decelerate easing applied, Then it matches the platform curve`() {
        assertThat(accelerateDecelerateEasing(0f), equalTo(0f))
        assertThat(accelerateDecelerateEasing(0.5f), equalTo(0.5f))
        assertThat(accelerateDecelerateEasing(1f), equalTo(1f))
        assertThat(Math.round(accelerateDecelerateEasing(0.25f) * 10_000), equalTo(1464))
    }

    private fun shown(items: List<com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem>) =
        ScheduleListDisplay.Shown(
            items = items,
            keys = scheduleListItemKeys(items),
            replayStamp = 0,
            restoreScrollPosition = false
        )
}
