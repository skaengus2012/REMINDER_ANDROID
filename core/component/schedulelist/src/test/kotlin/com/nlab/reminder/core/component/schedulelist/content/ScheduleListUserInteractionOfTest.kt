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
import com.nlab.reminder.core.data.model.ScheduleId
import kotlinx.collections.immutable.persistentSetOf
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class ScheduleListUserInteractionOfTest {
    @Test
    fun `Given rows, When user interaction read, Then checked and selected schedule ids are collected`() {
        val items = listOf(
            ScheduleListItem.Headline(text = "A"),
            genContentItem(id = ScheduleId(1), completionChecked = true, selected = false),
            genContentItem(id = ScheduleId(2), completionChecked = false, selected = true),
            genContentItem(id = ScheduleId(3), completionChecked = true, selected = true),
            genContentItem(id = ScheduleId(4), completionChecked = false, selected = false),
            ScheduleListItem.BottomAppbarPadding,
        )

        val interaction = scheduleListUserInteractionOf(items)

        assertThat(interaction.completionCheckedIds, equalTo(persistentSetOf(ScheduleId(1), ScheduleId(3))))
        assertThat(interaction.selectedIds, equalTo(persistentSetOf(ScheduleId(2), ScheduleId(3))))
    }

    @Test
    fun `Given no content rows, When user interaction read, Then both sets are empty`() {
        val interaction = scheduleListUserInteractionOf(listOf(ScheduleListItem.HeadlinePadding))

        assertThat(interaction.completionCheckedIds.isEmpty(), equalTo(true))
        assertThat(interaction.selectedIds.isEmpty(), equalTo(true))
    }
}
