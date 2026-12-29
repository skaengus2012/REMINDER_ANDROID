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

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * The swipe clamps of a list (#960), as `ScheduleListItemTouchCallback` keeps them.
 *
 * The animation is a fake in virtual time: it waits its delay, reaches the middle after half the duration and the
 * target after the whole of it, recording each start.
 *
 * @author Thalys
 */
class ScheduleListSwipeControllerTest {
    private val started = mutableListOf<Pair<Float, ScheduleListSwipeAnimation>>()

    private fun TestScope.controller() = ScheduleListSwipeController(
        scope = backgroundScope,
        animate = { from, to, animation, onValue ->
            started += to to animation
            if (animation == ScheduleListSwipeAnimation.Close) delay(ScheduleListSwipeRules.CLOSE_DELAY_MILLIS.toLong())
            delay(ScheduleListSwipeRules.ANIMATION_DURATION_MILLIS.toLong() / 2)
            onValue((from + to) / 2f)
            delay(ScheduleListSwipeRules.ANIMATION_DURATION_MILLIS.toLong() / 2)
            onValue(to)
        }
    )

    /** Runs the clamp animations, which live in `backgroundScope`, so `advanceUntilIdle` would not wait for them. */
    private fun TestScope.settle() {
        advanceTimeBy(1_000)
        runCurrent()
    }

    private fun ScheduleListSwipeController.swipe(key: String, dragX: Float) {
        start(key)
        swipeTo(key, dragX = dragX, clampWidth = CLAMP, isRtl = false)
    }

    @Test
    fun `Given a swipe past half the clamp, When released, Then the row opens`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -300f)
        assertThat(controller.offsetOf("a"), equalTo(-150f))

        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        assertThat(controller.offsetOf("a"), equalTo(-CLAMP))
        assertThat(started, equalTo(listOf(-CLAMP to ScheduleListSwipeAnimation.Open)))
        assertThat(controller.ownsGesture, equalTo(false))
    }

    @Test
    fun `Given a short swipe, When released, Then the row closes after the delay`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -100f)

        controller.release("a", clampWidth = CLAMP, isRtl = false)
        advanceTimeBy(ScheduleListSwipeRules.CLOSE_DELAY_MILLIS.toLong())
        runCurrent()
        assertThat(controller.offsetOf("a"), equalTo(-50f))
        settle()

        assertThat(controller.offsetOf("a"), equalTo(0f))
        assertThat(started, equalTo(listOf(0f to ScheduleListSwipeAnimation.Close)))
    }

    @Test
    fun `Given an open row, When a swipe starts on it again, Then it goes on from its offset`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        controller.swipe("a", dragX = 100f)

        assertThat(controller.offsetOf("a"), equalTo(-CLAMP + 50f))
    }

    @Test
    fun `Given a running open, When a swipe starts on the row, Then the animation stops and the swipe goes on from there`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        advanceTimeBy(ScheduleListSwipeRules.ANIMATION_DURATION_MILLIS.toLong() / 2)
        runCurrent()
        val midway = controller.offsetOf("a")

        controller.start("a")
        settle()

        assertThat(controller.offsetOf("a"), equalTo(midway))
        controller.swipeTo("a", dragX = 0f, clampWidth = CLAMP, isRtl = false)
        assertThat(controller.offsetOf("a"), equalTo(midway))
    }

    @Test
    fun `Given an open row, When another row is swiped, Then the open one closes`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        controller.swipe("b", dragX = -100f)
        settle()

        assertThat(controller.offsetOf("a"), equalTo(0f))
        assertThat(controller.offsetOf("b"), equalTo(-50f))
        assertThat(controller.swipingKey, equalTo("b"))
    }

    @Test
    fun `Given an open row, When a DOWN lands on its uncovered clamp, Then it stays open`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        controller.onDown("a", inClampArea = true)
        settle()

        assertThat(controller.offsetOf("a"), equalTo(-CLAMP))
    }

    @Test
    fun `Given an open row, When a DOWN lands on its content, Then it closes (a tap still closes)`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        controller.onDown("a", inClampArea = false)
        settle()

        assertThat(controller.offsetOf("a"), equalTo(0f))
        assertThat(controller.lastSwipedKey, nullValue())
    }

    @Test
    fun `Given an open row, When a DOWN lands on another row, Then it closes`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        controller.onDown("b", inClampArea = false)
        settle()

        assertThat(controller.offsetOf("a"), equalTo(0f))
    }

    @Test
    fun `Given an open row, When a DOWN lands where no row is, Then nothing changes`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        controller.onDown(null, inClampArea = false)
        settle()

        assertThat(controller.offsetOf("a"), equalTo(-CLAMP))
    }

    @Test
    fun `Given a closing row, When a DOWN lands on its clamp, Then the close goes on (no row was swiped last)`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()
        controller.closeAll()

        controller.onDown("a", inClampArea = true)
        settle()

        assertThat(controller.offsetOf("a"), equalTo(0f))
    }

    @Test
    fun `Given a running close, When closed again, Then the close is not started again`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        controller.closeAll()
        advanceTimeBy(50)
        controller.closeAll()
        settle()

        assertThat(
            started,
            equalTo(listOf(-CLAMP to ScheduleListSwipeAnimation.Open, 0f to ScheduleListSwipeAnimation.Close))
        )
        assertThat(controller.offsetOf("a"), equalTo(0f))
    }

    @Test
    fun `Given a running close, When a swipe starts on the row, Then the close is cancelled`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()
        controller.onDown("a", inClampArea = false)

        controller.start("a")
        settle()

        assertThat(controller.offsetOf("a"), equalTo(-CLAMP))
    }

    @Test
    fun `Given a swipe that follows a finger, When every clamp closes, Then the swipe stops following`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)

        controller.closeAll()
        controller.swipeTo("a", dragX = -600f, clampWidth = CLAMP, isRtl = false)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        assertThat(controller.ownsGesture, equalTo(false))
        assertThat(controller.offsetOf("a"), equalTo(0f))
        assertThat(started, equalTo(listOf(0f to ScheduleListSwipeAnimation.Close)))
    }

    @Test
    fun `Given an open row, When reset, Then it closes at once and its swipe ends`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.markDeleting("a")

        controller.reset("a")

        assertThat(controller.offsetOf("a"), equalTo(0f))
        assertThat(controller.ownsGesture, equalTo(false))
        assertThat(controller.deletingKeys, equalTo(emptySet()))
        assertThat(started, equalTo(emptyList()))
    }

    @Test
    fun `Given a reset during a close, When time passes, Then the old close does not write the offset`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()
        controller.closeAll()

        controller.reset("a")
        controller.swipe("a", dragX = -100f)
        settle()

        assertThat(controller.offsetOf("a"), equalTo(-50f))
    }

    @Test
    fun `Given a pressed delete, When marked, Then the row is deleting until reset`() = runTest {
        val controller = controller()

        controller.markDeleting("a")

        assertThat(controller.deletingKeys, equalTo(setOf("a")))
    }

    @Test
    fun `Given a release without movement, When released, Then nothing animates`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = 0f)

        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()

        assertThat(controller.offsetOf("a"), equalTo(0f))
        assertThat(started, equalTo(emptyList()))
    }

    @Test
    fun `Given another row's key, When moved or released, Then it is ignored`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -100f)

        controller.swipeTo("b", dragX = -400f, clampWidth = CLAMP, isRtl = false)
        controller.release("b", clampWidth = CLAMP, isRtl = false)

        assertThat(controller.offsetOf("b"), equalTo(0f))
        assertThat(controller.swipingKey, equalTo("a"))
    }

    @Test
    fun `Given open rows, When disposed, Then everything is dropped`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.markDeleting("a")

        controller.dispose()

        assertThat(controller.offsetOf("a"), equalTo(0f))
        assertThat(controller.deletingKeys, equalTo(emptySet()))
        assertThat(controller.ownsGesture, equalTo(false))
    }

    @Test
    fun `Given an open row that left the list, When every clamp closes, Then it drops at once`() = runTest {
        val controller = controller()
        controller.swipe("a", dragX = -400f)
        controller.release("a", clampWidth = CLAMP, isRtl = false)
        settle()
        controller.isShown = { key -> key != "a" }
        started.clear()

        controller.onDown("b", inClampArea = false)

        assertThat(controller.offsetOf("a"), equalTo(0f))
        assertThat(started, equalTo(emptyList()))
    }

    @Test
    fun `Given a DOWN that stopped a scroll, When reported, Then it is kept until the next DOWN`() = runTest {
        val controller = controller()

        controller.onDown(null, inClampArea = false, scrollingAtDown = true)
        assertThat(controller.downStoppedScroll, equalTo(true))
        controller.onDown("a", inClampArea = false)

        assertThat(controller.downStoppedScroll, equalTo(false))
    }

    private companion object {
        const val CLAMP = 300f
    }

    @Test
    fun `Given no clamp, When a delete is pressed and the row drops, Then hasClampOrDeleting follows both`() = runTest {
        val controller = controller()
        assertThat(controller.hasClampOrDeleting, equalTo(false))

        controller.swipe("a", dragX = -400f)
        assertThat(controller.hasClampOrDeleting, equalTo(true))

        controller.markDeleting("a")
        controller.reset("a")
        assertThat(controller.hasClampOrDeleting, equalTo(false))

        controller.markDeleting("b")
        assertThat(controller.hasClampOrDeleting, equalTo(true))
        assertThat(controller.clampedOrDeletingKeys, equalTo(setOf<Any>("b")))
    }
}
