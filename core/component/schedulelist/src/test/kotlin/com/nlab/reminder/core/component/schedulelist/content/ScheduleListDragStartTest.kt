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
import com.nlab.reminder.core.data.model.LinkMetadata
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.kotlin.toNonBlankString
import kotlinx.coroutines.test.TestScope
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * The contract rows of #932 that decide whether a long press (#956) or a handle press (#958) starts a drag, whether
 * the dragged row scales (#958), and whether a selection button press starts drag-to-select (#959).
 *
 * @author Thalys
 */
class ScheduleListDragStartTest {
    private fun canStart(
        item: ScheduleListItem? = genContentItem(),
        reorderIdle: Boolean = true,
        conditions: ScheduleListContentConditions = ScheduleListContentConditions(),
    ): Boolean = scheduleListCanStartLongPressDrag(item = item, reorderIdle = reorderIdle, conditions = conditions)

    @Test
    fun `Given an idle list and a schedule row, When long pressed, Then a drag starts`() {
        assertThat(canStart(), equalTo(true))
    }

    @Test
    fun `Given selection mode, When long pressed, Then no drag starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(selectionMode = true)), equalTo(false))
    }

    @Test
    fun `Given a drag running or settling, When long pressed, Then no drag starts`() {
        assertThat(canStart(reorderIdle = false), equalTo(false))
    }

    @Test
    fun `Given a swipe in the list, When long pressed, Then no drag starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(listSwiping = true)), equalTo(false))
    }

    @Test
    fun `Given a range selection or the detail focused, When long pressed, Then no drag starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(titleHasRangeSelection = true)), equalTo(false))
        assertThat(canStart(conditions = ScheduleListContentConditions(noteHasRangeSelection = true)), equalTo(false))
        assertThat(canStart(conditions = ScheduleListContentConditions(detailFocused = true)), equalTo(false))
    }

    @Test
    fun `Given the detail focused at the DOWN, When the focus moves before the long press, Then no drag starts`() {
        val controller = ScheduleListEditController(scope = TestScope(), onSave = {})
        val edit = controller.attach(key = KEY, id = ScheduleId(1), title = "title", note = "", tags = emptyList())
        edit.onRowFocusChanged(focused = true)
        edit.onDetailViewFocusChanged(focused = true)
        val blockedAtDown = controller.longPressBlockedAtDown(KEY)

        // A field's own long press, on the same timeout, takes the focus first.
        edit.onDetailViewFocusChanged(focused = false)
        edit.onFieldFocusChanged(ScheduleListEditField.Note, focused = true)

        assertThat(canStart(conditions = longPressConditions(controller, blockedAtDown)), equalTo(false))
    }

    @Test
    fun `Given the title focused with a cursor only at the DOWN, When long pressed, Then a drag starts`() {
        val controller = ScheduleListEditController(scope = TestScope(), onSave = {})
        val edit = controller.attach(key = KEY, id = ScheduleId(1), title = "title", note = "", tags = emptyList())
        edit.onRowFocusChanged(focused = true)
        edit.onFieldFocusChanged(ScheduleListEditField.Title, focused = true)

        val blockedAtDown = controller.longPressBlockedAtDown(KEY)

        assertThat(canStart(conditions = longPressConditions(controller, blockedAtDown)), equalTo(true))
    }

    private fun longPressConditions(controller: ScheduleListEditController, blockedAtDown: Boolean) =
        scheduleListLongPressConditionsOf(
            selectionMode = false,
            listSwiping = false,
            blockedAtDown = blockedAtDown,
            detailFocused = controller.detailFocused(KEY)
        )

    @Test
    fun `Given a completion waiting to apply, When long pressed, Then a drag still starts`() {
        assertThat(canStart(conditions = ScheduleListContentConditions(completionPending = true)), equalTo(true))
    }

    @Test
    fun `Given a row that is not a schedule or no row, When long pressed, Then no drag starts`() {
        assertThat(canStart(item = ScheduleListItem.SubGroupHeader(title = "S")), equalTo(false))
        assertThat(canStart(item = null), equalTo(false))
    }

    private fun canStartFromHandle(
        item: ScheduleListItem? = genContentItem(),
        reorderIdle: Boolean = true,
        scrollInProgress: Boolean = false,
        conditions: ScheduleListContentConditions = ScheduleListContentConditions(selectionMode = true),
    ): Boolean = scheduleListCanStartHandleDrag(
        item = item,
        reorderIdle = reorderIdle,
        scrollInProgress = scrollInProgress,
        conditions = conditions
    )

    @Test
    fun `Given selection mode and an idle list, When the handle is pressed, Then a drag starts`() {
        assertThat(canStartFromHandle(), equalTo(true))
    }

    @Test
    fun `Given not selection mode, When the handle is pressed, Then no drag starts`() {
        assertThat(canStartFromHandle(conditions = ScheduleListContentConditions()), equalTo(false))
    }

    @Test
    fun `Given a drag running or settling, When the handle is pressed, Then no drag starts`() {
        assertThat(canStartFromHandle(reorderIdle = false), equalTo(false))
    }

    @Test
    fun `Given the list scrolling when the press arrives, When the handle is pressed, Then no drag starts`() {
        assertThat(canStartFromHandle(scrollInProgress = true), equalTo(false))
    }

    @Test
    fun `Given a swipe, a range selection or the detail focused, When the handle is pressed, Then no drag starts`() {
        listOf(
            ScheduleListContentConditions(selectionMode = true, listSwiping = true),
            ScheduleListContentConditions(selectionMode = true, titleHasRangeSelection = true),
            ScheduleListContentConditions(selectionMode = true, noteHasRangeSelection = true),
            ScheduleListContentConditions(selectionMode = true, detailFocused = true),
        ).forEach { conditions -> assertThat(canStartFromHandle(conditions = conditions), equalTo(false)) }
    }

    @Test
    fun `Given a row that is not a schedule or no row, When the handle is pressed, Then no drag starts`() {
        assertThat(canStartFromHandle(item = ScheduleListItem.SubGroupHeader(title = "S")), equalTo(false))
        assertThat(canStartFromHandle(item = null), equalTo(false))
    }

    private fun canStartDragSelect(
        item: ScheduleListItem? = genContentItem(),
        selectionSynced: Boolean = true,
        dragging: Boolean = false,
        scrollInProgress: Boolean = false,
        conditions: ScheduleListContentConditions = ScheduleListContentConditions(selectionMode = true),
    ): Boolean = scheduleListCanStartDragSelect(
        item = item,
        selectionSynced = selectionSynced,
        dragging = dragging,
        scrollInProgress = scrollInProgress,
        conditions = conditions
    )

    @Test
    fun `Given selection mode and a synced selection, When the selection button is pressed, Then drag-to-select starts`() {
        assertThat(canStartDragSelect(), equalTo(true))
    }

    @Test
    fun `Given not selection mode, When the selection button is pressed, Then drag-to-select does not start`() {
        assertThat(canStartDragSelect(conditions = ScheduleListContentConditions()), equalTo(false))
    }

    @Test
    fun `Given no selection sync yet, When the selection button is pressed, Then drag-to-select does not start`() {
        assertThat(canStartDragSelect(selectionSynced = false), equalTo(false))
    }

    @Test
    fun `Given a drag running, When the selection button is pressed, Then drag-to-select does not start`() {
        assertThat(canStartDragSelect(dragging = true), equalTo(false))
    }

    @Test
    fun `Given the list scrolling when the press arrives, When the selection button is pressed, Then it does not start`() {
        assertThat(canStartDragSelect(scrollInProgress = true), equalTo(false))
    }

    @Test
    fun `Given a row that is not a schedule or no row, When pressed, Then drag-to-select does not start`() {
        assertThat(canStartDragSelect(item = ScheduleListItem.SubGroupHeader(title = "S")), equalTo(false))
        assertThat(canStartDragSelect(item = null), equalTo(false))
    }

    @Test
    fun `Given a schedule with a link thumbnail, When dragged, Then it scales`() {
        assertThat(scheduleListDragScaleNeeded(genContentItemWithImage(imageUrl = "https://image")), equalTo(true))
    }

    @Test
    fun `Given a schedule without a link thumbnail, When dragged, Then it does not scale`() {
        assertThat(scheduleListDragScaleNeeded(genContentItemWithImage(imageUrl = null)), equalTo(false))
    }

    private fun genContentItemWithImage(imageUrl: String?): ScheduleListItem.Content = genContentItem().let { item ->
        val schedule = item.resource.schedule
        item.copy(
            resource = item.resource.copy(
                schedule = schedule.copy(
                    linkMetadata = LinkMetadata(title = null, imageUrl = imageUrl?.toNonBlankString())
                )
            )
        )
    }

    private companion object {
        const val KEY = 1L
    }
}
