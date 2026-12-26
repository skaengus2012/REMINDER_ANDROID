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

import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItemsAdaptation
import com.nlab.reminder.core.kotlin.collections.toIdentityList
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

/**
 * @author Thalys
 */
class ScheduleListDisplaysTest {
    @Test
    fun `Given absent, When collected, Then list is hidden`() = runTest {
        val (input, displays) = collectDisplays()

        input.emit(ScheduleListItemsAdaptation.Absent)
        runCurrent()

        assertThat(displays, equalTo(listOf(ScheduleListDisplay.Hidden)))
    }

    @Test
    fun `Given nothing shown, When items without stamp arrive, Then they are shown at once without restore`() = runTest {
        val (input, displays) = collectDisplays()
        val adaptation = exist(stamp = 0)

        input.emit(adaptation)
        runCurrent()

        assertThat(displays, equalTo(listOf(shown(adaptation, restore = false))))
    }

    @Test
    fun `Given nothing shown, When items with replay stamp arrive, Then they are shown at once without restore`() = runTest {
        val (input, displays) = collectDisplays()
        val adaptation = exist(stamp = 3)

        input.emit(adaptation)
        runCurrent()

        assertThat(displays, equalTo(listOf(shown(adaptation, restore = false))))
    }

    @Test
    fun `Given items shown, When replay arrives, Then it is shown after the replay delay with restore`() = runTest {
        val (input, displays) = collectDisplays()
        val first = exist(stamp = 0)
        val replay = exist(stamp = 1)
        input.emit(first)
        runCurrent()

        input.emit(replay)
        advanceTimeBy(REPLAY_DELAY - 1.milliseconds)
        runCurrent()
        assertThat(displays, equalTo(listOf(shown(first, restore = false))))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(displays, equalTo(listOf(shown(first, restore = false), shown(replay, restore = true))))
    }

    @Test
    fun `Given replay waiting, When newer items arrive, Then only newer items are shown`() = runTest {
        val (input, displays) = collectDisplays()
        val first = exist(stamp = 0)
        val replay = exist(stamp = 1)
        val newer = exist(stamp = 0)
        input.emit(first)
        runCurrent()

        input.emit(replay)
        advanceTimeBy(REPLAY_DELAY / 2)
        input.emit(newer)
        advanceTimeBy(REPLAY_DELAY)
        runCurrent()

        assertThat(displays, equalTo(listOf(shown(first, restore = false), shown(newer, restore = false))))
    }

    @Test
    fun `Given items shown, When same stamp and equal items arrive, Then nothing new is shown`() = runTest {
        val (input, displays) = collectDisplays()
        val first = exist(stamp = 2)
        input.emit(first)
        runCurrent()

        input.emit(first.copy())
        advanceTimeBy(REPLAY_DELAY * 2)
        runCurrent()

        assertThat(displays, equalTo(listOf(shown(first, restore = false))))
    }

    @Test
    fun `Given list hidden after items, When replay arrives, Then it is shown at once without restore`() = runTest {
        val (input, displays) = collectDisplays()
        val first = exist(stamp = 0)
        val replay = exist(stamp = 4)
        input.emit(first)
        runCurrent()

        input.emit(ScheduleListItemsAdaptation.Absent)
        runCurrent()
        input.emit(replay)
        runCurrent()

        assertThat(
            displays,
            equalTo(listOf(shown(first, restore = false), ScheduleListDisplay.Hidden, shown(replay, restore = false)))
        )
    }

    @Test
    fun `Given the caller already shows items, When the flow is collected again and a replay arrives, Then it waits and restores`() = runTest {
        val input = MutableSharedFlow<ScheduleListItemsAdaptation>()
        val displays = mutableListOf<ScheduleListDisplay>()
        val replay = exist(stamp = 5)
        backgroundScope.launch {
            input
                .toScheduleListDisplays(isShown = { true }, replayDelay = REPLAY_DELAY)
                .collect(displays::add)
        }
        runCurrent()

        input.emit(replay)
        runCurrent()
        assertThat(displays, equalTo(emptyList()))

        advanceTimeBy(REPLAY_DELAY)
        runCurrent()
        assertThat(displays, equalTo(listOf(shown(replay, restore = true))))
    }

    @Test
    fun `Given items shown, When same stamp with different items arrives, Then the new items are shown`() = runTest {
        val (input, displays) = collectDisplays()
        val first = exist(stamp = 0)
        val changed = exist(stamp = 0)
        input.emit(first)
        runCurrent()

        input.emit(changed)
        runCurrent()

        assertThat(displays, equalTo(listOf(shown(first, restore = false), shown(changed, restore = false))))
    }

    @Test
    fun `Given default replay delay, When replay arrives while shown, Then it is shown after 500 ms`() = runTest {
        val input = MutableSharedFlow<ScheduleListItemsAdaptation>()
        val displays = mutableListOf<ScheduleListDisplay>()
        backgroundScope.launch { input.toScheduleListDisplays(isShown = { true }).collect(displays::add) }
        runCurrent()
        val replay = exist(stamp = 1)

        input.emit(replay)
        advanceTimeBy(499.milliseconds)
        runCurrent()
        assertThat(displays, equalTo(emptyList()))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(displays, equalTo(listOf(shown(replay, restore = true))))
    }

    @Test
    fun `Given items shown, When replay brings the same items instance, Then it waits and restores`() = runTest {
        val (input, displays) = collectDisplays()
        val first = exist(stamp = 0)
        val replay = first.copy(replayStamp = 1)
        input.emit(first)
        runCurrent()

        input.emit(replay)
        advanceTimeBy(REPLAY_DELAY)
        runCurrent()

        assertThat(displays.last(), equalTo(shown(replay, restore = true)))
    }

    private fun TestScope.collectDisplays(): Pair<MutableSharedFlow<ScheduleListItemsAdaptation>, List<ScheduleListDisplay>> {
        val input = MutableSharedFlow<ScheduleListItemsAdaptation>()
        val displays = mutableListOf<ScheduleListDisplay>()
        backgroundScope.launch {
            input
                .toScheduleListDisplays(
                    isShown = { displays.lastOrNull() is ScheduleListDisplay.Shown },
                    replayDelay = REPLAY_DELAY
                )
                .collect(displays::add)
        }
        runCurrent()
        return input to displays
    }

    private fun exist(stamp: Long) = ScheduleListItemsAdaptation.Exist(
        items = listOf<ScheduleListItem>(genContentItem()).toIdentityList(),
        replayStamp = stamp
    )

    private fun shown(adaptation: ScheduleListItemsAdaptation.Exist, restore: Boolean) = ScheduleListDisplay.Shown(
        items = adaptation.items,
        keys = scheduleListItemKeys(adaptation.items),
        replayStamp = adaptation.replayStamp,
        restoreScrollPosition = restore
    )

    companion object {
        private val REPLAY_DELAY = 500.milliseconds
    }
}
