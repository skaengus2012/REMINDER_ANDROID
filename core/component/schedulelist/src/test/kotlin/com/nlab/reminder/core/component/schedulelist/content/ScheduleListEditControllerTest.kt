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
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.genScheduleId
import com.nlab.reminder.core.data.model.genTag
import com.nlab.reminder.core.kotlin.toNonBlankString
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * The editing of a list's Content rows (#961), as `ContentViewHolder` and `ScheduleListFragment` save and show it.
 *
 * @author Thalys
 */
class ScheduleListEditControllerTest {
    private val saved = mutableListOf<SimpleEdit>()
    private val id: ScheduleId = genScheduleId()

    private fun TestScope.controller() = ScheduleListEditController(scope = backgroundScope, onSave = { saved += it })

    private fun ScheduleListEditController.row(
        key: Any = KEY,
        title: String = "title",
        note: String = "",
    ) = attach(key = key, id = id, title = title, note = note, tags = emptyList())

    /** Focuses [field] as the text field and the row's focus group report it. */
    private fun ScheduleListRowEdit.focus(field: ScheduleListEditField = ScheduleListEditField.Title) {
        onFieldFocusChanged(field, focused = true)
        onRowFocusChanged(focused = true)
    }

    private fun ScheduleListRowEdit.blur() {
        focusedField?.let { onFieldFocusChanged(it, focused = false) }
        onRowFocusChanged(focused = false)
    }

    private fun ScheduleListRowEdit.type(title: String) {
        onTitleValueChange(TextFieldValue(title, selection = TextRange(title.length)))
    }

    private fun TestScope.waitConfirm() {
        advanceTimeBy(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS)
        runCurrent()
    }

    @Test
    fun `Given an edited title, When the row loses focus, Then the trimmed edit is saved 100 ms later`() = runTest {
        val edit = controller().row()
        edit.focus()
        edit.type(" new title ")

        edit.blur()
        advanceTimeBy(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS - 1)
        runCurrent()
        assertThat(saved, equalTo(emptyList()))

        advanceTimeBy(1)
        runCurrent()
        assertThat(
            saved,
            equalTo(listOf(SimpleEdit(id = id, title = "new title".toNonBlankString(), note = null, tagNames = emptySet())))
        )
    }

    @Test
    fun `Given nothing was changed, When the row loses focus, Then the edit is still saved`() = runTest {
        val edit = controller().row(title = "title", note = "note")
        edit.focus()

        edit.blur()
        waitConfirm()

        assertThat(
            saved,
            equalTo(listOf(SimpleEdit(id = id, title = "title".toNonBlankString(), note = "note".toNonBlankString(), tagNames = emptySet())))
        )
    }

    @Test
    fun `Given the schedule's tags, When saved, Then their names go with the edit`() = runTest {
        val tags = listOf(genTag(), genTag())
        val edit = controller().attach(key = KEY, id = id, title = "title", note = "", tags = tags)
        edit.focus()

        edit.blur()
        waitConfirm()

        assertThat(saved.single().tagNames, equalTo(tags.map { it.name }.toSet()))
    }

    @Test
    fun `Given focus moves from title to note, When the fields report it, Then nothing is saved`() = runTest {
        val edit = controller().row()
        edit.focus(ScheduleListEditField.Title)

        edit.onFieldFocusChanged(ScheduleListEditField.Title, focused = false)
        edit.onFieldFocusChanged(ScheduleListEditField.Note, focused = true)
        waitConfirm()

        assertThat(saved, equalTo(emptyList()))
        assertThat(edit.focusedField, equalTo(ScheduleListEditField.Note))
    }

    @Test
    fun `Given a lost focus, When the row is focused again within 100 ms, Then nothing is saved`() = runTest {
        val edit = controller().row()
        edit.focus()
        edit.blur()
        advanceTimeBy(50)

        edit.focus()
        waitConfirm()

        assertThat(saved, equalTo(emptyList()))
    }

    @Test
    fun `Given a blank title, When the row loses focus, Then nothing is saved and the title comes back`() = runTest {
        val edit = controller().row(title = "title")
        edit.focus()
        edit.type("   ")

        edit.blur()
        waitConfirm()

        assertThat(saved, equalTo(emptyList()))
        assertThat(edit.title, equalTo(TextFieldValue("title")))
    }

    @Test
    fun `Given the list changed the title while editing, When a blank title is confirmed, Then the latest title comes back`() = runTest {
        val edit = controller().row(title = "old")
        edit.focus()
        edit.syncExternal(id = id, title = "new", note = "", tags = emptyList())
        edit.type("")

        edit.blur()
        waitConfirm()

        assertThat(edit.title, equalTo(TextFieldValue("new")))
    }

    @Test
    fun `Given the row is edited, When the list brings a new title, Then the typed text stays`() = runTest {
        val edit = controller().row(title = "old")
        edit.focus()
        edit.type("typed")

        edit.syncExternal(id = id, title = "new", note = "", tags = emptyList())

        assertThat(edit.title.text, equalTo("typed"))
    }

    @Test
    fun `Given a save is pending, When the list brings a new title, Then the typed text stays and is saved`() = runTest {
        val edit = controller().row(title = "old")
        edit.focus()
        edit.type("typed")
        edit.blur()

        edit.syncExternal(id = id, title = "new", note = "", tags = emptyList())
        waitConfirm()

        assertThat(saved.single().title, equalTo("typed".toNonBlankString()))
    }

    @Test
    fun `Given the row is not edited, When the list brings a new note, Then the field takes it with the cursor at the end`() = runTest {
        val edit = controller().row(note = "old")

        edit.syncExternal(id = id, title = "title", note = "new note", tags = emptyList())

        assertThat(edit.note, equalTo(TextFieldValue("new note", selection = TextRange(8))))
    }

    @Test
    fun `A new row's note has the cursor at the end`() = runTest {
        val edit = controller().row(note = "note")

        assertThat(edit.note.selection, equalTo(TextRange(4)))
    }

    @Test
    fun `Given a focused row, When it leaves the composition, Then the edit is saved at once and only once`() = runTest {
        val controller = controller()
        val edit = controller.row()
        edit.focus()
        edit.type("typed")

        controller.detach(edit)
        edit.blur()
        waitConfirm()

        assertThat(saved.map { it.title }, equalTo(listOf("typed".toNonBlankString())))
        assertThat(controller.rowEdit(KEY), nullValue())
    }

    @Test
    fun `Given a pending save, When the row leaves the composition, Then the edit is saved at once and only once`() = runTest {
        val controller = controller()
        val edit = controller.row()
        edit.focus()
        edit.blur()

        controller.detach(edit)
        assertThat(saved.size, equalTo(1))

        waitConfirm()
        assertThat(saved.size, equalTo(1))
    }

    @Test
    fun `Given a row that is not edited, When it leaves the composition, Then nothing is saved`() = runTest {
        val controller = controller()
        val edit = controller.row()

        controller.detach(edit)
        waitConfirm()

        assertThat(saved, equalTo(emptyList()))
    }

    @Test
    fun `Given a key that is no longer shown, When its edit would be saved, Then nothing is saved`() = runTest {
        val controller = controller()
        controller.isShown = { false }
        val edit = controller.row()
        edit.focus()

        edit.blur()
        waitConfirm()
        controller.detach(edit)

        assertThat(saved, equalTo(emptyList()))
    }

    @Test
    fun `The Done button shows at once on focus and hides 100 ms after no row is focused`() = runTest {
        val controller = controller()
        val edit = controller.row()

        edit.focus()
        assertThat(controller.editCompleteVisible, equalTo(true))
        assertThat(controller.focusedKey, equalTo(KEY))

        edit.blur()
        assertThat(controller.focusedKey, nullValue())
        advanceTimeBy(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS - 1)
        runCurrent()
        assertThat(controller.editCompleteVisible, equalTo(true))

        advanceTimeBy(1)
        runCurrent()
        assertThat(controller.editCompleteVisible, equalTo(false))
    }

    @Test
    fun `Given focus moves to another row, When the old row reports its loss after, Then the Done button stays`() = runTest {
        val controller = controller()
        val first = controller.row(key = "a")
        val second = controller.row(key = "b")
        first.focus()

        second.focus()
        first.blur()
        waitConfirm()

        assertThat(controller.focusedKey, equalTo("b"))
        assertThat(controller.editCompleteVisible, equalTo(true))
        assertThat(saved.size, equalTo(1))
    }

    @Test
    fun `Given a range selected in the focused title, Then the row has a range selection`() = runTest {
        val controller = controller()
        val edit = controller.row(title = "title")
        edit.focus()

        edit.onTitleValueChange(TextFieldValue("title", selection = TextRange(0, 2)))
        assertThat(controller.titleHasRangeSelection(KEY), equalTo(true))
        assertThat(controller.noteHasRangeSelection(KEY), equalTo(false))
        assertThat(controller.hasRangeSelection(KEY), equalTo(true))

        edit.onTitleValueChange(TextFieldValue("title", selection = TextRange(2)))
        assertThat(controller.titleHasRangeSelection(KEY), equalTo(false))
        assertThat(controller.hasRangeSelection(KEY), equalTo(false))
    }

    @Test
    fun `Given a range selected in the focused note, Then the note has a range selection`() = runTest {
        val controller = controller()
        val edit = controller.row(note = "note")
        edit.focus(ScheduleListEditField.Note)

        edit.onNoteValueChange(TextFieldValue("note", selection = TextRange(1, 3)))

        assertThat(controller.noteHasRangeSelection(KEY), equalTo(true))
        assertThat(controller.titleHasRangeSelection(KEY), equalTo(false))
        assertThat(controller.hasRangeSelection(KEY), equalTo(true))
    }

    @Test
    fun `Given a row that is not composed, Then it has no range selection`() = runTest {
        assertThat(controller().titleHasRangeSelection(KEY), equalTo(false))
        assertThat(controller().hasRangeSelection(KEY), equalTo(false))
    }

    @Test
    fun `Given a dragged row, When its field selects a range, Then the selection is not taken`() = runTest {
        val controller = controller()
        controller.isDragged = { true }
        val edit = controller.row(title = "title")
        edit.focus()

        edit.onTitleValueChange(TextFieldValue("title", selection = TextRange(0, 2)))

        assertThat(edit.title.selection, equalTo(TextRange.Zero))
        assertThat(edit.canFocus(), equalTo(false))
    }

    @Test
    fun `Given Enter in the title, When it changes, Then focus should move to the note`() = runTest {
        val edit = controller().row(title = "ab")
        edit.focus()

        val moveToNote = edit.onTitleValueChange(TextFieldValue("ab\n", selection = TextRange(3)))

        assertThat(moveToNote, equalTo(true))
        assertThat(edit.title.text, equalTo("ab"))
    }

    @Test
    fun `Given a row that is not focused, When a long-press drag can start, Then a press guards its fields`() = runTest {
        val controller = controller()
        controller.canStartLongPressDrag = { true }
        val edit = controller.row()
        assertThat(edit.shouldGuardPress(), equalTo(true))

        edit.pressGuarded = true
        assertThat(edit.canFocus(), equalTo(false))

        edit.pressGuarded = false
        edit.focus()
        assertThat(edit.shouldGuardPress(), equalTo(false))
    }

    @Test
    fun `Given an entry another composition left behind, When the row attaches again, Then the old one's detach leaves it alone`() = runTest {
        val controller = controller()
        val old = controller.row()
        val new = controller.row()

        controller.detach(old)
        new.focus()

        assertThat(controller.rowEdit(KEY) === new, equalTo(true))
        assertThat(controller.focusedKey, equalTo(KEY))
    }

    @Test
    fun `Given a preview row without a list, When it is focused, Then it keeps its focus to itself and takes input`() = runTest {
        val edit = ScheduleListRowEdit(owner = null, key = KEY, id = id, title = "title", note = "", tags = emptyList())

        edit.focus()
        edit.type("titles")

        assertThat(edit.rowFocused, equalTo(true))
        assertThat(edit.canFocus(), equalTo(true))
        assertThat(edit.shouldGuardPress(), equalTo(false))
        assertThat(edit.title.text, equalTo("titles"))
    }

    @Test
    fun `Given a pending save, When the list is disposed, Then nothing is saved`() = runTest {
        val controller = controller()
        val edit = controller.row()
        edit.focus()
        edit.blur()

        controller.dispose()
        waitConfirm()

        assertThat(saved.size, equalTo(0))
    }

    @Test
    fun `Given a detached row, When its fields report focus, Then the list does not take it`() = runTest {
        val controller = controller()
        val edit = controller.row()
        controller.detach(edit)

        edit.focus()
        controller.detach(edit)

        assertThat(controller.focusedKey, nullValue())
        assertThat(edit.focusedField, nullValue())
        assertThat(saved.size, equalTo(0))
    }

    @Test
    fun `Given the list brings a new id and tags, When the edit is saved, Then it goes with them`() = runTest {
        val controller = controller()
        val edit = controller.row()
        val newId = genScheduleId()
        val tag = genTag()

        edit.syncExternal(id = newId, title = "title", note = "", tags = listOf(tag))
        edit.focus()
        edit.blur()
        waitConfirm()

        assertThat(saved.single().id, equalTo(newId))
        assertThat(saved.single().tagNames, equalTo(setOf(tag.name)))
    }

    @Test
    fun `Given the list brings the same values, When synced, Then the fields keep their selection`() = runTest {
        val controller = controller()
        val edit = controller.row(title = "title", note = "note")
        edit.focus()
        edit.onTitleValueChange(TextFieldValue("title", selection = TextRange(1)))

        edit.syncExternal(id = id, title = "title", note = "note", tags = emptyList())

        assertThat(edit.title.selection, equalTo(TextRange(1)))
        assertThat(edit.note.selection, equalTo(TextRange(4)))
    }

    @Test
    fun `Given the title is focused, When the note reports a lost focus, Then the title stays the focused field`() = runTest {
        val controller = controller()
        val edit = controller.row()
        edit.focus()

        edit.onFieldFocusChanged(ScheduleListEditField.Note, focused = false)

        assertThat(edit.focusedField, equalTo(ScheduleListEditField.Title))
    }

    @Test
    fun `Given fields without focus, When they change text, Then the changes are not taken`() = runTest {
        val controller = controller()
        val edit = controller.row(title = "title", note = "note")

        val moveToNote = edit.onTitleValueChange(TextFieldValue("title\n", selection = TextRange(6)))
        edit.onNoteValueChange(TextFieldValue("notes", selection = TextRange(5)))

        assertThat(moveToNote, equalTo(false))
        assertThat(edit.title.text, equalTo("title"))
        assertThat(edit.note.text, equalTo("note"))
    }

    @Test
    fun `Given a focused row, When it reports focus again, Then nothing changes`() = runTest {
        val controller = controller()
        val edit = controller.row()
        edit.focus()

        edit.onRowFocusChanged(focused = true)
        waitConfirm()

        assertThat(controller.focusedKey, equalTo(KEY))
        assertThat(controller.editCompleteVisible, equalTo(true))
        assertThat(saved.size, equalTo(0))
    }

    @Test
    fun `Given a dragged row, Then its fields cannot take focus`() = runTest {
        val controller = controller()
        controller.isDragged = { true }

        assertThat(controller.row().canFocus(), equalTo(false))
    }

    @Test
    fun `Given the field's long press selected a word, When the row starts to be dragged, Then the selection collapses`() = runTest {
        val controller = controller()
        val edit = controller.row(title = "title", note = "note")
        edit.focus()
        edit.onTitleValueChange(TextFieldValue("title", selection = TextRange(0, 5)))

        controller.onDragStarted(KEY)
        controller.onDragStarted("absent")

        assertThat(edit.title.selection, equalTo(TextRange(5)))
        assertThat(edit.note.selection, equalTo(TextRange(4)))
        assertThat(controller.hasRangeSelection(KEY), equalTo(false))
    }

    private companion object {
        const val KEY = 1L
    }
}
