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

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleEdit
import com.nlab.reminder.core.data.model.genScheduleId
import com.nlab.reminder.core.kotlin.toNonBlankString
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * The editing rules of a Content row (#961), from `ContentViewHolder`, its layout and the #932 decisions.
 *
 * @author Thalys
 */
class ScheduleListEditRulesTest {
    @Test
    fun `Given a bottom scroll padding, When the focus scroll area is asked, Then it is the row and the padding below`() {
        val rect = scheduleListFocusScrollRect(height = 137, bottomPadding = 63, viewportHeight = 1000)

        assertThat(rect.top, equalTo(0f))
        assertThat(rect.bottom, equalTo(200f))
    }

    @Test
    fun `Given a negative padding, When the focus scroll area is asked, Then it is the row only`() {
        val rect = scheduleListFocusScrollRect(height = 137, bottomPadding = -1, viewportHeight = 1000)

        assertThat(rect.bottom, equalTo(137f))
    }

    @Test
    fun `Given a row that fits without all the padding, When the area is asked, Then the padding is cut to the room`() {
        val rect = scheduleListFocusScrollRect(height = 950, bottomPadding = 63, viewportHeight = 1000)

        assertThat(rect.bottom, equalTo(1000f))
    }

    @Test
    fun `Given a row taller than the list, When the focus scroll area is asked, Then it is the row only`() {
        val rect = scheduleListFocusScrollRect(height = 1200, bottomPadding = 63, viewportHeight = 1000)

        assertThat(rect.bottom, equalTo(1200f))
    }

    @Test
    fun `Given typed text without a line break, When the title changes, Then the value is taken as it is`() {
        val old = TextFieldValue("ab", selection = TextRange(2))
        val new = TextFieldValue("abc", selection = TextRange(3))

        assertThat(scheduleListTitleInputOf(old, new), equalTo(ScheduleListTitleInput(value = new, moveToNote = false)))
    }

    @Test
    fun `Given a selection change only, When the title changes, Then the value is taken as it is`() {
        val old = TextFieldValue("ab", selection = TextRange(2))
        val new = TextFieldValue("ab", selection = TextRange(0, 2))

        assertThat(scheduleListTitleInputOf(old, new), equalTo(ScheduleListTitleInput(value = new, moveToNote = false)))
    }

    @Test
    fun `Given one inserted line break, When the title changes, Then the break is dropped and focus moves to the note`() {
        val old = TextFieldValue("ab", selection = TextRange(1))
        val new = TextFieldValue("a\nb", selection = TextRange(2))

        assertThat(scheduleListTitleInputOf(old, new), equalTo(ScheduleListTitleInput(value = old, moveToNote = true)))
    }

    @Test
    fun `Given a line break at the end, When the title changes, Then focus moves to the note`() {
        val old = TextFieldValue("ab", selection = TextRange(2))
        val new = TextFieldValue("ab\n", selection = TextRange(3))

        assertThat(scheduleListTitleInputOf(old, new).moveToNote, equalTo(true))
    }

    @Test
    fun `Given pasted text with line breaks, When the title changes, Then each break becomes a space and the selection stays`() {
        val old = TextFieldValue("ab", selection = TextRange(1))
        val new = TextFieldValue("ax\r\ny\nzb", selection = TextRange(7))

        assertThat(
            scheduleListTitleInputOf(old, new),
            equalTo(ScheduleListTitleInput(value = TextFieldValue("ax  y zb", selection = TextRange(7)), moveToNote = false))
        )
    }

    @Test
    fun `Given a title that already has a line break, When text is typed, Then the old break stays`() {
        val old = TextFieldValue("a\nb", selection = TextRange(3))
        val new = TextFieldValue("a\nbc", selection = TextRange(4))

        assertThat(scheduleListTitleInputOf(old, new), equalTo(ScheduleListTitleInput(value = new, moveToNote = false)))
    }

    @Test
    fun `Given Enter over a selected range, When the title changes, Then the text stays and focus moves to the note`() {
        val old = TextFieldValue("abc", selection = TextRange(1, 2))
        val new = TextFieldValue("a\nc", selection = TextRange(2))

        assertThat(scheduleListTitleInputOf(old, new), equalTo(ScheduleListTitleInput(value = old, moveToNote = true)))
    }

    @Test
    fun `Given pasted text with one line break inside, When it replaces a selection, Then the break becomes a space`() {
        val old = TextFieldValue("abc", selection = TextRange(1, 2))
        val new = TextFieldValue("ax\nyc", selection = TextRange(4))

        assertThat(
            scheduleListTitleInputOf(old, new),
            equalTo(ScheduleListTitleInput(value = TextFieldValue("ax yc", selection = TextRange(4)), moveToNote = false))
        )
    }

    @Test
    fun `Given the same external value, When synced, Then the value and its selection stay`() {
        val current = TextFieldValue("abc", selection = TextRange(0, 2))

        assertThat(
            scheduleListSyncedFieldValue(current, lastExternal = "abc", external = "abc", editing = false, cursorAtEnd = true),
            equalTo(current)
        )
    }

    @Test
    fun `Given a new external text equal to the field, When synced, Then the selection stays`() {
        val current = TextFieldValue("abc", selection = TextRange(1))

        assertThat(
            scheduleListSyncedFieldValue(current, lastExternal = "ab", external = "abc", editing = false, cursorAtEnd = true),
            equalTo(current)
        )
    }

    @Test
    fun `Given a changed external note, When synced, Then the field takes it with the cursor at the end`() {
        val current = TextFieldValue("old", selection = TextRange(1))

        assertThat(
            scheduleListSyncedFieldValue(current, lastExternal = "old", external = "new note", editing = false, cursorAtEnd = true),
            equalTo(TextFieldValue("new note", selection = TextRange(8)))
        )
    }

    @Test
    fun `Given a changed external title, When synced, Then the field takes it with the cursor at the start`() {
        val current = TextFieldValue("old", selection = TextRange(3))

        assertThat(
            scheduleListSyncedFieldValue(current, lastExternal = "old", external = "new", editing = false, cursorAtEnd = false),
            equalTo(TextFieldValue("new", selection = TextRange.Zero))
        )
    }

    @Test
    fun `Given the row is edited, When a changed external value is synced, Then the typed text stays`() {
        val current = TextFieldValue("typed", selection = TextRange(5))

        assertThat(
            scheduleListSyncedFieldValue(current, lastExternal = "old", external = "new", editing = true, cursorAtEnd = true),
            equalTo(current)
        )
    }

    @Test
    fun `Given text the user typed after the last external value, When the same external value is synced, Then the typed text stays`() {
        val current = TextFieldValue("abc ", selection = TextRange(4))

        assertThat(
            scheduleListSyncedFieldValue(current, lastExternal = "abc", external = "abc", editing = false, cursorAtEnd = false),
            equalTo(current)
        )
    }

    @Test
    fun `Given a title and a note with spaces, When an edit is built, Then both are trimmed`() {
        val id = genScheduleId()
        val tagNames = setOf("tag".toNonBlankString())

        assertThat(
            scheduleListSimpleEditOf(id = id, title = "  title ", note = " note  ", tagNames = tagNames),
            equalTo(SimpleEdit(id = id, title = "title".toNonBlankString(), note = "note".toNonBlankString(), tagNames = tagNames))
        )
    }

    @Test
    fun `Given a blank note, When an edit is built, Then the note is null`() {
        val id = genScheduleId()

        assertThat(
            scheduleListSimpleEditOf(id = id, title = "title", note = " \n ", tagNames = emptySet()),
            equalTo(SimpleEdit(id = id, title = "title".toNonBlankString(), note = null, tagNames = emptySet()))
        )
    }

    @Test
    fun `Given a blank title, When an edit is built, Then there is none`() {
        assertThat(
            scheduleListSimpleEditOf(id = genScheduleId(), title = "  ", note = "note", tagNames = emptySet()),
            nullValue()
        )
    }

    @Test
    fun `Given the focused field, When its value changes, Then the change is taken`() {
        val current = TextFieldValue("ab", selection = TextRange(2))
        val new = TextFieldValue("ab", selection = TextRange(0, 2))

        assertThat(scheduleListAcceptedFieldValue(current, new, fieldFocused = true, rowDragged = false), equalTo(new))
    }

    @Test
    fun `Given a field that is not focused, When a range is selected, Then the change is dropped`() {
        val current = TextFieldValue("ab", selection = TextRange(2))
        val new = TextFieldValue("ab", selection = TextRange(0, 2))

        assertThat(scheduleListAcceptedFieldValue(current, new, fieldFocused = false, rowDragged = false), nullValue())
    }

    @Test
    fun `Given a field that is not focused, When its text changes, Then the change is dropped`() {
        val current = TextFieldValue("ab", selection = TextRange(2))
        val new = TextFieldValue("abc", selection = TextRange(3))

        assertThat(scheduleListAcceptedFieldValue(current, new, fieldFocused = false, rowDragged = false), nullValue())
    }

    @Test
    fun `Given a field that is not focused, When a tap moves the cursor, Then the change is taken`() {
        val current = TextFieldValue("abc", selection = TextRange.Zero)
        val new = TextFieldValue("abc", selection = TextRange(2))

        assertThat(scheduleListAcceptedFieldValue(current, new, fieldFocused = false, rowDragged = false), equalTo(new))
    }

    @Test
    fun `Given a field that lost focus, When only the composition is cleared, Then the change is taken`() {
        val current = TextFieldValue("abc", selection = TextRange(3), composition = TextRange(0, 3))
        val new = TextFieldValue("abc", selection = TextRange(3))

        assertThat(scheduleListAcceptedFieldValue(current, new, fieldFocused = false, rowDragged = true), equalTo(new))
    }

    @Test
    fun `Given a dragged row, When its focused field selects a range, Then the change is dropped`() {
        val current = TextFieldValue("ab", selection = TextRange(2))
        val new = TextFieldValue("ab", selection = TextRange(0, 2))

        assertThat(scheduleListAcceptedFieldValue(current, new, fieldFocused = true, rowDragged = true), nullValue())
    }

    @Test
    fun `Given a dragged row, When a tap would move the cursor, Then the change is dropped`() {
        val current = TextFieldValue("abc", selection = TextRange.Zero)
        val new = TextFieldValue("abc", selection = TextRange(2))

        assertThat(scheduleListAcceptedFieldValue(current, new, fieldFocused = false, rowDragged = true), nullValue())
    }

    @Test
    fun `Given a dragged row, When its field collapses a selected range, Then the change is taken`() {
        val current = TextFieldValue("abc", selection = TextRange(0, 2))
        val new = TextFieldValue("abc", selection = TextRange(2))

        assertThat(scheduleListAcceptedFieldValue(current, new, fieldFocused = true, rowDragged = true), equalTo(new))
        assertThat(scheduleListAcceptedFieldValue(current, new, fieldFocused = false, rowDragged = true), equalTo(new))
    }

    @Test
    fun `Range selection counts only in the focused field and only when not collapsed`() {
        val range = TextFieldValue("abc", selection = TextRange(0, 2))
        val cursor = TextFieldValue("abc", selection = TextRange(2))

        assertThat(scheduleListHasRangeSelection(focused = true, value = range), equalTo(true))
        assertThat(scheduleListHasRangeSelection(focused = true, value = cursor), equalTo(false))
        assertThat(scheduleListHasRangeSelection(focused = false, value = range), equalTo(false))
    }

    @Test
    fun `A press is guarded only on a row that is not focused and where a long-press drag can start`() {
        assertThat(scheduleListEditPressGuarded(rowFocused = false, canStartLongPressDrag = true), equalTo(true))
        assertThat(scheduleListEditPressGuarded(rowFocused = true, canStartLongPressDrag = true), equalTo(false))
        assertThat(scheduleListEditPressGuarded(rowFocused = false, canStartLongPressDrag = false), equalTo(false))
    }

    @Test
    fun `The first value after the focus brings the row into view`() {
        assertThat(scheduleListFocusScrollNeeded(previous = null, current = scrollInput()), equalTo(true))
    }

    @Test
    fun `A keyboard that settled higher brings the row into view, a lower one does not`() {
        val closed = scrollInput(settledImeBottom = 0)
        val open = scrollInput(settledImeBottom = 900)

        assertThat(scheduleListFocusScrollNeeded(previous = closed, current = open), equalTo(true))
        assertThat(scheduleListFocusScrollNeeded(previous = open, current = closed), equalTo(false))
    }

    @Test
    fun `Given a closing keyboard that makes a tall row fit again, Then the row is not brought into view`() {
        val open = scrollInput(settledImeBottom = 900, fittingHeight = -1)
        val closed = scrollInput(settledImeBottom = 0, fittingHeight = 1200)

        assertThat(scheduleListFocusScrollNeeded(previous = open, current = closed), equalTo(false))
    }

    @Test
    fun `A new height of a shown row that fits brings it into view`() {
        val before = scrollInput(fittingHeight = 100)

        assertThat(
            scheduleListFocusScrollNeeded(previous = before, current = scrollInput(fittingHeight = 150)),
            equalTo(true)
        )
        assertThat(
            scheduleListFocusScrollNeeded(previous = before, current = scrollInput(fittingHeight = 150, rowVisible = false)),
            equalTo(false)
        )
        assertThat(
            scheduleListFocusScrollNeeded(previous = before, current = scrollInput(fittingHeight = -1)),
            equalTo(false)
        )
    }

    @Test
    fun `The same values bring nothing into view`() {
        assertThat(scheduleListFocusScrollNeeded(previous = scrollInput(), current = scrollInput()), equalTo(false))
    }

    private fun scrollInput(settledImeBottom: Int = 0, fittingHeight: Int = 100, rowVisible: Boolean = true) =
        ScheduleListFocusScrollInput(
            settledImeBottom = settledImeBottom,
            fittingHeight = fittingHeight,
            rowVisible = rowVisible
        )
}
