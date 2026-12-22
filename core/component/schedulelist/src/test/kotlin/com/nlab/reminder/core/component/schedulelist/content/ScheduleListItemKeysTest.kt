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

import com.nlab.reminder.core.component.schedulelist.ui.content.FormBottomLine
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.kotlin.toNonNegativeInt
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.not
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class ScheduleListItemKeysTest {
    @Test
    fun `Given every kind of row with repeated titles, When keys created, Then no key repeats`() {
        val items = listOf(
            ScheduleListItem.Headline(text = "Today"),
            ScheduleListItem.HeadlinePadding,
            ScheduleListItem.ClearableCompletedSubHeadline(completedScheduleCount = 3.toNonNegativeInt()),
            ScheduleListItem.GroupHeader(title = "Mon", subTitle = "1"),
            ScheduleListItem.SubGroupHeader(title = "Morning"),
            genContentItem(id = ScheduleId(1)),
            ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.Type1),
            ScheduleListItem.GroupHeader(title = "Tue", subTitle = "2"),
            ScheduleListItem.SubGroupHeader(title = "Morning"),
            genContentItem(id = ScheduleId(2)),
            ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.Type1),
            ScheduleListItem.GroupHeader(title = "Mon", subTitle = "3"),
            ScheduleListItem.FooterForm(formBottomLine = FormBottomLine.Type1),
            ScheduleListItem.BottomAppbarPadding,
        )

        val keys = scheduleListItemKeys(items)

        assertThat(keys.size, equalTo(items.size))
        assertThat(keys.toSet().size, equalTo(items.size))
    }

    @Test
    fun `Given content rows, When keys created, Then each key comes from the schedule id`() {
        val keys = scheduleListItemKeys(listOf(genContentItem(id = ScheduleId(7)), genContentItem(id = ScheduleId(9))))

        assertThat(keys, equalTo(listOf("Content:7", "Content:9")))
    }

    @Test
    fun `Given the same schedule id twice, When keys created, Then the second key is still unique`() {
        val keys = scheduleListItemKeys(listOf(genContentItem(id = ScheduleId(7)), genContentItem(id = ScheduleId(7))))

        assertThat(keys[0], equalTo("Content:7"))
        assertThat(keys[1], not(equalTo(keys[0])))
    }

    @Test
    fun `Given group headers, When keys created, Then key has type, title and occurrence of that title`() {
        val keys = scheduleListItemKeys(
            listOf(
                ScheduleListItem.GroupHeader(title = "Mon", subTitle = "a"),
                ScheduleListItem.SubGroupHeader(title = StringBuilder("Morning")),
                ScheduleListItem.SubGroupHeader(title = "Morning"),
                ScheduleListItem.GroupHeader(title = "Mon", subTitle = "b"),
            )
        )

        assertThat(
            keys,
            equalTo(listOf("GroupHeader:Mon:0", "SubGroupHeader:Morning:0", "SubGroupHeader:Morning:1", "GroupHeader:Mon:1"))
        )
    }

    @Test
    fun `Given a row added above, When keys created, Then keys of the other rows stay the same`() {
        val header = ScheduleListItem.GroupHeader(title = "Mon", subTitle = "a")
        val content = genContentItem(id = ScheduleId(3))
        val before = scheduleListItemKeys(listOf(header, content))

        val after = scheduleListItemKeys(listOf(genContentItem(id = ScheduleId(1)), header, content))

        assertThat(after.drop(1), equalTo(before))
    }

    @Test
    fun `Given single rows, When keys created, Then key is the row type`() {
        val keys = scheduleListItemKeys(
            listOf(
                ScheduleListItem.Headline(text = "A"),
                ScheduleListItem.HeadlinePadding,
                ScheduleListItem.ClearableCompletedSubHeadline(completedScheduleCount = 0.toNonNegativeInt()),
                ScheduleListItem.FooterForm(formBottomLine = FormBottomLine.None),
                ScheduleListItem.BottomAppbarPadding,
                ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.None),
            )
        )

        assertThat(
            keys,
            equalTo(
                listOf(
                    "Headline",
                    "HeadlinePadding",
                    "ClearableCompletedSubHeadline",
                    "FooterForm",
                    "BottomAppbarPadding",
                    "Form:0",
                )
            )
        )
    }

    @Test
    fun `Given each row type, When content type read, Then rows of the same type share it and others differ`() {
        val contentTypes = listOf(
            ScheduleListItem.Headline(text = "A"),
            ScheduleListItem.HeadlinePadding,
            ScheduleListItem.ClearableCompletedSubHeadline(completedScheduleCount = 0.toNonNegativeInt()),
            ScheduleListItem.GroupHeader(title = "A", subTitle = "B"),
            ScheduleListItem.SubGroupHeader(title = "A"),
            genContentItem(),
            ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.None),
            ScheduleListItem.FooterForm(formBottomLine = FormBottomLine.None),
            ScheduleListItem.BottomAppbarPadding,
        ).map(::scheduleListItemContentType)

        assertThat(contentTypes.toSet().size, equalTo(contentTypes.size))
        assertThat(
            scheduleListItemContentType(genContentItem()),
            equalTo(scheduleListItemContentType(genContentItem()))
        )
    }
}
