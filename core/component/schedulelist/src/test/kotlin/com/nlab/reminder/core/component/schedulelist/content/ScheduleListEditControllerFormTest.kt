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
import com.nlab.reminder.core.component.schedulelist.ui.content.FormBottomLine
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleAdd
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleEdit
import com.nlab.reminder.core.data.model.genScheduleId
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
 * The forms of a list (#963) in the edit controller, as `FormViewHolderDelegate`, `FooterFormViewHolder` and
 * `ScheduleListFragment` add plans and show the Done button.
 *
 * @author Thalys
 */
class ScheduleListEditControllerFormTest {
    private val added = mutableListOf<SimpleAdd>()
    private val saved = mutableListOf<SimpleEdit>()

    private fun TestScope.controller() = ScheduleListEditController(
        scope = backgroundScope,
        onSave = { saved += it },
        onAdd = { added += it }
    )

    private fun ScheduleListEditController.form(
        key: Any = KEY,
        item: ScheduleListItem = FOOTER,
    ) = attachForm(key = key, item = item, newPlanTitle = NEW_PLAN)

    private fun ScheduleListFormEdit.focus(field: ScheduleListEditField = ScheduleListEditField.Title) {
        onFieldFocusChanged(field, focused = true)
        onRowFocusChanged(focused = true)
    }

    private fun ScheduleListFormEdit.blur() {
        focusedField?.let { onFieldFocusChanged(it, focused = false) }
        onRowFocusChanged(focused = false)
    }

    private fun ScheduleListFormEdit.typeTitle(text: String) {
        onTitleValueChange(TextFieldValue(text, selection = TextRange(text.length)))
    }

    private fun ScheduleListFormEdit.typeNote(text: String) {
        onNoteValueChange(TextFieldValue(text, selection = TextRange(text.length)))
    }

    private fun TestScope.waitConfirm() {
        advanceTimeBy(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS)
        runCurrent()
    }

    @Test
    fun `Given a typed title and note, When the form loses focus, Then the plan is added 100 ms later and the fields clear`() = runTest {
        val form = controller().form()
        form.focus()
        form.typeTitle(" title ")
        form.onFieldFocusChanged(ScheduleListEditField.Title, focused = false)
        form.onFieldFocusChanged(ScheduleListEditField.Note, focused = true)
        form.typeNote("note")

        form.blur()
        advanceTimeBy(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS - 1)
        runCurrent()
        assertThat(added, equalTo(emptyList()))
        assertThat(form.title.text, equalTo(" title "))

        advanceTimeBy(1)
        runCurrent()
        assertThat(added, equalTo(listOf(SimpleAdd(headerKey = null, title = " title ".toNonBlankString(), note = "note"))))
        assertThat(form.title, equalTo(TextFieldValue()))
        assertThat(form.note, equalTo(TextFieldValue()))
        assertThat(saved, equalTo(emptyList()))
    }

    @Test
    fun `Given focus comes back within 100 ms, When the wait ends, Then nothing is added`() = runTest {
        val form = controller().form()
        form.focus()
        form.typeTitle("title")

        form.blur()
        advanceTimeBy(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS - 1)
        form.focus(ScheduleListEditField.Note)
        waitConfirm()

        assertThat(added, equalTo(emptyList()))
        assertThat(form.title.text, equalTo("title"))
    }

    @Test
    fun `Given a blank title, When the form loses focus, Then nothing is added and the text stays`() = runTest {
        val form = controller().form()
        form.focus()
        form.typeTitle("  ")

        form.blur()
        waitConfirm()

        assertThat(added, equalTo(emptyList()))
        assertThat(form.title.text, equalTo("  "))
    }

    @Test
    fun `Given an empty title, When the note takes focus, Then the title becomes New plan, which is added`() = runTest {
        val form = controller().form()
        form.focus(ScheduleListEditField.Title)
        form.onFieldFocusChanged(ScheduleListEditField.Title, focused = false)

        form.onFieldFocusChanged(ScheduleListEditField.Note, focused = true)
        assertThat(form.title, equalTo(TextFieldValue(NEW_PLAN)))

        form.blur()
        waitConfirm()
        assertThat(added, equalTo(listOf(SimpleAdd(headerKey = null, title = NEW_PLAN.toNonBlankString(), note = ""))))
    }

    @Test
    fun `Given the title lost focus, When it reports a late text change, Then New plan is kept`() = runTest {
        val form = controller().form()
        form.focus(ScheduleListEditField.Title)
        form.onFieldFocusChanged(ScheduleListEditField.Title, focused = false)
        form.onFieldFocusChanged(ScheduleListEditField.Note, focused = true)

        form.onTitleValueChange(TextFieldValue("x"))

        assertThat(form.title.text, equalTo(NEW_PLAN))
    }

    @Test
    fun `Given Enter in the title, When it is typed, Then focus should move to the note and the text stays`() = runTest {
        val form = controller().form()
        form.focus()
        form.typeTitle("ab")

        val moveToNote = form.onTitleValueChange(TextFieldValue("ab\n", selection = TextRange(3)))

        assertThat(moveToNote, equalTo(true))
        assertThat(form.title.text, equalTo("ab"))
    }

    @Test
    fun `Given a focused form, When focus is reported, Then it is the focused key and Done shows until 100 ms after it leaves`() = runTest {
        val controller = controller()
        val form = controller.form()

        form.focus()
        assertThat(controller.focusedKey, equalTo(KEY))
        assertThat(controller.editCompleteVisible, equalTo(true))

        form.blur()
        assertThat(controller.focusedKey, nullValue())
        assertThat(controller.editCompleteVisible, equalTo(true))
        waitConfirm()
        assertThat(controller.editCompleteVisible, equalTo(false))
    }

    @Test
    fun `Given a focused Content row, When focus moves to a form, Then Done stays, the form is focused and the row saves`() = runTest {
        val controller = controller()
        val row = controller.attach(key = ROW_KEY, id = genScheduleId(), title = "row", note = "", tags = emptyList())
        val form = controller.form()
        row.onFieldFocusChanged(ScheduleListEditField.Title, focused = true)
        row.onRowFocusChanged(focused = true)

        row.onFieldFocusChanged(ScheduleListEditField.Title, focused = false)
        row.onRowFocusChanged(focused = false)
        form.focus()
        waitConfirm()

        assertThat(controller.focusedKey, equalTo(KEY))
        assertThat(controller.editCompleteVisible, equalTo(true))
        assertThat(saved.size, equalTo(1))
    }

    @Test
    fun `Given a focused form, When focus moves to a Content row, Then the row is focused and the form adds its plan`() = runTest {
        val controller = controller()
        val row = controller.attach(key = ROW_KEY, id = genScheduleId(), title = "row", note = "", tags = emptyList())
        val form = controller.form()
        form.focus()
        form.typeTitle("title")

        form.blur()
        row.onFieldFocusChanged(ScheduleListEditField.Title, focused = true)
        row.onRowFocusChanged(focused = true)
        waitConfirm()

        assertThat(controller.focusedKey, equalTo(ROW_KEY))
        assertThat(controller.editCompleteVisible, equalTo(true))
        assertThat(added.single().title, equalTo("title".toNonBlankString()))
    }

    @Test
    fun `Given a focused form, When it leaves the composition, Then the plan is added once at once`() = runTest {
        val controller = controller()
        val form = controller.form()
        form.focus()
        form.typeTitle("title")

        controller.detachForm(form)
        assertThat(added.size, equalTo(1))
        assertThat(controller.focusedKey, nullValue())
        assertThat(controller.formEdit(KEY), nullValue())

        form.blur()
        waitConfirm()
        controller.detachForm(form)
        assertThat(added.size, equalTo(1))
    }

    @Test
    fun `Given a form whose add waits, When it leaves the composition, Then the plan is added at once and not again`() = runTest {
        val controller = controller()
        val form = controller.form()
        form.focus()
        form.typeTitle("title")
        form.blur()

        controller.detachForm(form)
        waitConfirm()

        assertThat(added.size, equalTo(1))
    }

    @Test
    fun `Given a newer entry of the same key, When the old one leaves, Then the newer one stays and nothing is added`() = runTest {
        val controller = controller()
        val old = controller.form()
        val new = controller.form()

        controller.detachForm(old)

        assertThat(controller.formEdit(KEY) === new, equalTo(true))
        assertThat(added, equalTo(emptyList()))
    }

    @Test
    fun `Given a focused newer entry of the same key, When the old one leaves, Then the focus and Done stay`() = runTest {
        val controller = controller()
        val old = controller.form()
        val new = controller.form()
        new.focus()
        new.typeTitle("title")

        controller.detachForm(old)
        waitConfirm()

        assertThat(controller.focusedKey, equalTo(KEY))
        assertThat(controller.editCompleteVisible, equalTo(true))
        assertThat(added, equalTo(emptyList()))
    }

    @Test
    fun `Given a key no longer shown, When the form leaves, Then nothing is added`() = runTest {
        val controller = controller()
        controller.isShown = { false }
        val form = controller.form()
        form.focus()
        form.typeTitle("title")

        controller.detachForm(form)

        assertThat(added, equalTo(emptyList()))
    }

    @Test
    fun `Given a configuration change, When the edited form leaves, Then nothing is added`() = runTest {
        val controller = controller()
        controller.isChangingConfigurations = { true }
        val form = controller.form()
        form.focus()
        form.typeTitle("title")

        controller.detachForm(form)
        waitConfirm()

        assertThat(added, equalTo(emptyList()))
    }

    @Test
    fun `Given a form whose add waits, When it leaves for a configuration change, Then nothing is added`() = runTest {
        val controller = controller()
        val form = controller.form()
        form.focus()
        form.typeTitle("title")
        form.blur()

        controller.isChangingConfigurations = { true }
        controller.detachForm(form)
        waitConfirm()

        assertThat(added, equalTo(emptyList()))
    }

    @Test
    fun `Given a form whose add waits, When the item changes, Then the text stays and is added`() = runTest {
        val form = controller().form(item = FORM_TYPE1)
        form.focus()
        form.typeTitle("title")
        form.blur()

        form.syncItem(FORM_NONE)
        assertThat(form.title.text, equalTo("title"))
        waitConfirm()

        assertThat(added.single().title, equalTo("title".toNonBlankString()))
        assertThat(form.title, equalTo(TextFieldValue()))
    }

    @Test
    fun `Given a focused form, When focus moves to another form, Then the first adds its plan and the second is focused`() = runTest {
        val controller = controller()
        val first = controller.form(key = "Form:0", item = FORM_TYPE1)
        val second = controller.form(key = "Form:1", item = FORM_NONE)
        first.focus()
        first.typeTitle("first")

        first.blur()
        second.focus()
        waitConfirm()

        assertThat(controller.focusedKey, equalTo("Form:1"))
        assertThat(controller.editCompleteVisible, equalTo(true))
        assertThat(added.single().title, equalTo("first".toNonBlankString()))
    }

    @Test
    fun `Given a form that is not edited, When it leaves, Then nothing is added`() = runTest {
        val controller = controller()
        val form = controller.form()

        controller.detachForm(form)

        assertThat(added, equalTo(emptyList()))
    }

    @Test
    fun `Given typed text not edited anymore, When the item changes, Then the fields clear`() = runTest {
        val form = controller().form(item = FORM_TYPE1)
        form.focus()
        form.typeTitle(" ")
        form.blur()
        waitConfirm()

        form.syncItem(FORM_NONE)

        assertThat(form.title, equalTo(TextFieldValue()))
    }

    @Test
    fun `Given an edited form, When the item changes, Then the typed text stays`() = runTest {
        val form = controller().form(item = FORM_TYPE1)
        form.focus()
        form.typeTitle("title")

        form.syncItem(FORM_NONE)

        assertThat(form.title.text, equalTo("title"))
    }

    @Test
    fun `Given the same item, When it is synced, Then the fields stay`() = runTest {
        val form = controller().form(item = FORM_TYPE1)
        form.focus()
        form.typeTitle(" ")
        form.blur()
        waitConfirm()

        form.syncItem(FORM_TYPE1.copy())

        assertThat(form.title.text, equalTo(" "))
    }

    @Test
    fun `Given a form and a row, When the focus scroll target is asked, Then each key gives its own`() = runTest {
        val controller = controller()
        val row = controller.attach(key = ROW_KEY, id = genScheduleId(), title = "row", note = "", tags = emptyList())
        val form = controller.form()

        assertThat(controller.focusScrollTarget(ROW_KEY) === row, equalTo(true))
        assertThat(controller.focusScrollTarget(KEY) === form, equalTo(true))
        assertThat(controller.focusScrollTarget("none"), nullValue())
        assertThat(controller.titleHasRangeSelection(KEY), equalTo(false))
        assertThat(controller.detailFocused(KEY), equalTo(false))
    }

    @Test
    fun `Given an unfocused field, When it reports a text change, Then the change is dropped`() = runTest {
        val form = controller().form()

        form.typeTitle("x")
        form.typeNote("y")

        assertThat(form.title.text, equalTo(""))
        assertThat(form.note.text, equalTo(""))
    }

    @Test
    fun `Given a form without an owner, When focus is reported, Then it keeps the focus itself`() {
        val form = ScheduleListFormEdit(owner = null, key = KEY, item = FOOTER, newPlanTitle = NEW_PLAN)

        form.onRowFocusChanged(focused = true)

        assertThat(form.rowFocused, equalTo(true))
    }

    @Test
    fun `Given an unfocused form, When a press asks, Then it is guarded and the fields refuse focus while guarded`() =
        runTest {
            val form = controller().form()

            assertThat(form.shouldGuardPress(), equalTo(true))
            form.pressGuarded = true
            assertThat(form.canFocus(), equalTo(false))
            form.pressGuarded = false
            assertThat(form.canFocus(), equalTo(true))
        }

    @Test
    fun `Given a focused form, When a press asks, Then it is not guarded`() = runTest {
        val form = controller().form()
        form.focus()

        assertThat(form.shouldGuardPress(), equalTo(false))
    }

    @Test
    fun `Given a guarded press, When the form leaves the composition, Then the guard clears`() = runTest {
        val controller = controller()
        val form = controller.form()
        form.pressGuarded = true

        controller.detachForm(form)

        assertThat(form.pressGuarded, equalTo(false))
    }

    private companion object {
        const val KEY = "FooterForm"
        const val ROW_KEY = 1L
        const val NEW_PLAN = "New plan"
        val FOOTER = ScheduleListItem.FooterForm(formBottomLine = FormBottomLine.Type1)
        val FORM_TYPE1 = ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.Type1)
        val FORM_NONE = ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.None)
    }
}
