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

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class ScheduleListToolbarValuesTest {
    @Test
    fun `Given no items, When title visibility read, Then title is hidden`() {
        assertThat(scheduleListToolbarTitleVisible(itemCount = 0, firstVisibleIndex = 3), equalTo(false))
    }

    @Test
    fun `Given headline is first visible, When title visibility read, Then title is hidden`() {
        assertThat(scheduleListToolbarTitleVisible(itemCount = 5, firstVisibleIndex = 0), equalTo(false))
    }

    @Test
    fun `Given headline scrolled away, When title visibility read, Then title is visible`() {
        assertThat(scheduleListToolbarTitleVisible(itemCount = 5, firstVisibleIndex = 1), equalTo(true))
    }

    @Test
    fun `Given headline is first visible, When background alpha read, Then alpha is 0`() {
        assertThat(
            scheduleListToolbarBackgroundAlpha(firstVisibleIndex = 0, firstVisibleOffset = 20, firstVisibleSize = 40),
            equalTo(0f)
        )
    }

    @Test
    fun `Given headline padding is first visible, When background alpha read, Then alpha is its scrolled fraction`() {
        assertThat(
            scheduleListToolbarBackgroundAlpha(firstVisibleIndex = 1, firstVisibleOffset = 10, firstVisibleSize = 40),
            equalTo(0.25f)
        )
    }

    @Test
    fun `Given headline padding with an out of range offset, When background alpha read, Then alpha stays within 0 to 1`() {
        assertThat(
            scheduleListToolbarBackgroundAlpha(firstVisibleIndex = 1, firstVisibleOffset = 80, firstVisibleSize = 40),
            equalTo(1f)
        )
        assertThat(
            scheduleListToolbarBackgroundAlpha(firstVisibleIndex = 1, firstVisibleOffset = -5, firstVisibleSize = 40),
            equalTo(0f)
        )
    }

    @Test
    fun `Given headline padding not measured yet, When background alpha read, Then alpha is unknown`() {
        assertThat(
            scheduleListToolbarBackgroundAlpha(firstVisibleIndex = 1, firstVisibleOffset = 0, firstVisibleSize = 0),
            equalTo(null)
        )
    }

    @Test
    fun `Given rows below headline padding are first visible, When background alpha read, Then alpha is 1`() {
        assertThat(
            scheduleListToolbarBackgroundAlpha(firstVisibleIndex = 2, firstVisibleOffset = 0, firstVisibleSize = 40),
            equalTo(1f)
        )
    }
}
