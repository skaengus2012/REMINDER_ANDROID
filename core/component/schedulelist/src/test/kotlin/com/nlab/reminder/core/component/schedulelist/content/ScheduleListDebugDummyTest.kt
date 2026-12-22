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
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListDebugDummy
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItemsAdaptation
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.kotlin.collections.toIdentityList
import com.nlab.reminder.core.kotlin.toNonNegativeInt
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.instanceOf
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class ScheduleListDebugDummyTest {
    private val headline = ScheduleListItem.Headline(text = "All")
    private val footerForm = ScheduleListItem.FooterForm(formBottomLine = FormBottomLine.Type1)

    @Test
    fun `Given no plans, When group headers added, Then every header goes between the headline and the footer`() {
        val items = listOf(
            headline,
            ScheduleListItem.HeadlinePadding,
            footerForm,
            ScheduleListItem.BottomAppbarPadding
        )

        val result = withDebugGroupHeaders(items)

        assertThat(result.take(2), equalTo(items.take(2)))
        assertThat(result.takeLast(2), equalTo(items.takeLast(2)))
        assertThat(result.drop(2).dropLast(2), equalTo(expectedHeaders()))
    }

    @Test
    fun `Given no plans and no footer form, When group headers added, Then the headers go before the bottom padding`() {
        val items = listOf(headline, ScheduleListItem.HeadlinePadding, ScheduleListItem.BottomAppbarPadding)

        val result = withDebugGroupHeaders(items)

        assertThat(result, equalTo(items.take(2) + expectedHeaders() + ScheduleListItem.BottomAppbarPadding))
    }

    @Test
    fun `Given no plans and no rows below them, When group headers added, Then the headers go at the end`() {
        val items = listOf(headline, ScheduleListItem.HeadlinePadding)

        val result = withDebugGroupHeaders(items)

        assertThat(result, equalTo(items + expectedHeaders()))
    }

    @Test
    fun `Given a plan that already hides its line, When group headers added, Then it still hides it`() {
        val hidden = genContentItem(id = ScheduleId(1)).copy(isLineVisible = false)
        val items = listOf(hidden) + (2..16).map { genContentItem(id = ScheduleId(it.toLong())) }

        val result = withDebugGroupHeaders(items)

        assertThat(result.filterIsInstance<ScheduleListItem.Content>().first(), equalTo(hidden))
    }

    @Test
    fun `Given plans, When group headers added, Then the plans are spread in order over the sub groups`() {
        val contents = (1..20).map { genContentItem(id = ScheduleId(it.toLong())) }
        val clearable = ScheduleListItem.ClearableCompletedSubHeadline(completedScheduleCount = 2.toNonNegativeInt())
        val items = listOf(headline, ScheduleListItem.HeadlinePadding, clearable) +
            contents +
            listOf(footerForm, ScheduleListItem.BottomAppbarPadding)

        val result = withDebugGroupHeaders(items)

        assertThat(result.take(3), equalTo(listOf(headline, ScheduleListItem.HeadlinePadding, clearable)))
        assertThat(result.takeLast(2), equalTo(listOf(footerForm, ScheduleListItem.BottomAppbarPadding)))
        val body = result.drop(3).dropLast(2)
        assertThat(
            body.filterIsInstance<ScheduleListItem.Content>().map { it.resource },
            equalTo(contents.map { it.resource })
        )
        assertThat(body.filter { it !is ScheduleListItem.Content }, equalTo(expectedHeaders()))
        // Sub group s gets plans [s * 20 / 16, (s + 1) * 20 / 16): 1, 1, 1, 2, ... in order.
        val subGroupSizes = body
            .split { it is ScheduleListItem.SubGroupHeader }
            .map { rows -> rows.count { it is ScheduleListItem.Content } }
        assertThat(subGroupSizes, equalTo((0 until 16).map { (it + 1) * 20 / 16 - it * 20 / 16 }))
    }

    @Test
    fun `Given plans, When group headers added, Then only a plan right before a header hides its line`() {
        val contents = (1..20).map { genContentItem(id = ScheduleId(it.toLong())) }
        val items = listOf(headline, ScheduleListItem.HeadlinePadding) + contents + listOf(footerForm)

        val result = withDebugGroupHeaders(items)

        result.forEachIndexed { index, item ->
            if (item !is ScheduleListItem.Content) return@forEachIndexed
            val next = result.getOrNull(index + 1)
            val beforeHeader = next is ScheduleListItem.GroupHeader || next is ScheduleListItem.SubGroupHeader
            assertThat(item.isLineVisible, equalTo(beforeHeader.not()))
        }
    }

    @Test
    fun `Given one plan, When group headers added, Then it sits in the last sub group`() {
        val content = genContentItem(id = ScheduleId(1))
        val items = listOf(headline, ScheduleListItem.HeadlinePadding, content, footerForm)

        val result = withDebugGroupHeaders(items)

        assertThat(result.drop(2).dropLast(1), equalTo(expectedHeaders() + content))
    }

    @Test
    fun `Given rows without a headline or a footer, When group headers added, Then the headers wrap the plans`() {
        val contents = (1..3).map { genContentItem(id = ScheduleId(it.toLong())) }

        val result = withDebugGroupHeaders(contents)

        assertThat(result.first(), instanceOf(ScheduleListItem.GroupHeader::class.java))
        assertThat(result.last(), equalTo(contents.last()))
        assertThat(result.size, equalTo(contents.size + 24))
    }

    @Test
    fun `Given plans with repeated ids, When group headers added, Then the keys still do not repeat`() {
        val items = listOf(headline, ScheduleListItem.HeadlinePadding) +
            (1..30).map { genContentItem(id = ScheduleId((it % 4).toLong())) } +
            listOf(footerForm)

        val keys = scheduleListItemKeys(withDebugGroupHeaders(items))

        assertThat(keys.toSet().size, equalTo(keys.size))
    }

    @Test
    fun `Given None, When the dummy applied, Then the adaptation is the same instance`() {
        val adaptation = ScheduleListItemsAdaptation.Exist(items = listOf(headline).toIdentityList(), replayStamp = 3)

        assertThat(adaptation.withDebugDummy(ScheduleListDebugDummy.None), sameInstance(adaptation))
    }

    @Test
    fun `Given Absent, When group headers applied, Then it stays Absent`() {
        val adaptation = ScheduleListItemsAdaptation.Absent

        assertThat(adaptation.withDebugDummy(ScheduleListDebugDummy.GroupHeaders), sameInstance(adaptation))
    }

    @Test
    fun `Given an adaptation, When group headers applied, Then its items get headers and its stamp is kept`() {
        val items = listOf(headline, ScheduleListItem.HeadlinePadding, footerForm)
        val adaptation = ScheduleListItemsAdaptation.Exist(items = items.toIdentityList(), replayStamp = 5)

        val result = adaptation.withDebugDummy(ScheduleListDebugDummy.GroupHeaders)

        assertThat(result, instanceOf(ScheduleListItemsAdaptation.Exist::class.java))
        result as ScheduleListItemsAdaptation.Exist
        assertThat(result.replayStamp, equalTo(5L))
        assertThat(result.items.toList(), equalTo(withDebugGroupHeaders(items)))
    }

    private fun expectedHeaders(): List<ScheduleListItem> = (1..8).flatMap { group ->
        listOf(
            ScheduleListItem.GroupHeader(title = "Group $group", subTitle = "Dummy group $group"),
            ScheduleListItem.SubGroupHeader(title = "Sub group $group-1"),
            ScheduleListItem.SubGroupHeader(title = "Sub group $group-2"),
        )
    }

    /** Splits the rows into the runs that start at each row matching [isStart]; rows before the first are dropped. */
    private fun List<ScheduleListItem>.split(isStart: (ScheduleListItem) -> Boolean): List<List<ScheduleListItem>> {
        val runs = mutableListOf<MutableList<ScheduleListItem>>()
        forEach { item ->
            if (isStart(item)) runs += mutableListOf<ScheduleListItem>()
            else runs.lastOrNull()?.add(item)
        }
        return runs
    }
}
