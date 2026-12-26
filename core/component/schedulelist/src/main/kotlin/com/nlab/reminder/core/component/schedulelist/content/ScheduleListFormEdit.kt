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

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.text.input.TextFieldValue

/**
 * A row the list brings fully into view when it takes focus (#961, #963): a Content row or a form.
 *
 * @author Thalys
 */
internal interface ScheduleListFocusScrollTarget {
    /** The row's height in pixels; the row writes it. */
    val height: Int

    /** Brings the whole row into view; the row attaches it. */
    val bringIntoViewRequester: BringIntoViewRequester
}

/**
 * The edit state of one footer form or inline form (#963), kept by the list's [ScheduleListEditController] next to
 * the Content rows', so a form shares their focus, the toolbar's Done button, the focus scroll and the keyboard.
 *
 * [title] and [note] start empty, as a View form after `bind`. [noteVisible] and [bottomSpaceVisible] are written by
 * the row (their hiding waits, as the View's `collectWithHiddenDebounce`). A form of a preview has no owner and keeps
 * its focus to itself.
 *
 * @param item the form's item; a new value clears the fields when the form is not edited ([syncItem]).
 * @param newPlanTitle the title a blank title becomes when the note takes focus ("New plan").
 *
 * @author Thalys
 */
internal class ScheduleListFormEdit(
    private val owner: ScheduleListEditController?,
    val key: Any,
    item: Any,
    private val newPlanTitle: String,
) : ScheduleListFocusScrollTarget {
    private var lastItem: Any by mutableStateOf(item)

    var title: TextFieldValue by mutableStateOf(TextFieldValue())
        private set

    var note: TextFieldValue by mutableStateOf(TextFieldValue())
        private set

    var rowFocused: Boolean by mutableStateOf(false)
        internal set

    var focusedField: ScheduleListEditField? by mutableStateOf(null)
        internal set

    /** Whether the note shows; the row writes it. A new form has no note and no focus. */
    var noteVisible: Boolean by mutableStateOf(false)

    /** Whether the footer form's 50 dp bottom space shows; the row writes it. */
    var bottomSpaceVisible: Boolean by mutableStateOf(false)

    override var height: Int by mutableIntStateOf(0)

    override val bringIntoViewRequester: BringIntoViewRequester = BringIntoViewRequester()

    /** A press on the form that is not focused holds its fields' focus back ([shouldGuardPress]); the row sets it. */
    var pressGuarded: Boolean = false

    internal var savePending: Boolean = false
    internal var detached: Boolean = false

    /** Focused, or the add of a lost focus still waits. */
    val editing: Boolean get() = rowFocused || savePending

    /** Whether a field may take focus now; read when it asks, so a guard set since the last composition counts. */
    fun canFocus(): Boolean = pressGuarded.not()

    /**
     * Whether a press at this moment should guard the fields: the form is not focused. A tap still focuses them; a
     * long press neither selects nor focuses while it is held, and its lift focuses the field, as the View's form
     * (#963 device checks, item 18).
     */
    fun shouldGuardPress(): Boolean = rowFocused.not()

    /**
     * Takes the form's item from the list. A changed item clears the fields, as the View's `bind`, unless the form is
     * edited (#932 D6: typed text is not overwritten). Its reads are not observed, as it runs in the row's composition.
     */
    fun syncItem(item: Any): Unit = Snapshot.withoutReadObservation {
        if (item != lastItem) {
            if (editing.not()) clear()
            lastItem = item
        }
    }

    /**
     * A change from the title field. Returns true when it was Enter, and focus should move to the note
     * ([scheduleListTitleInputOf], the View's `actionNext` with a raw input type that is not multi-line).
     */
    fun onTitleValueChange(value: TextFieldValue): Boolean {
        val accepted = acceptedValue(ScheduleListEditField.Title, title, value) ?: return false
        val input = scheduleListTitleInputOf(old = title, new = accepted)
        title = input.value
        return input.moveToNote
    }

    /** A change from the note field; line breaks stay. */
    fun onNoteValueChange(value: TextFieldValue) {
        note = acceptedValue(ScheduleListEditField.Note, note, value) ?: return
    }

    /** A field reports its focus. The note taking focus fills a blank title ([scheduleListFormTitleOnNoteFocus]). */
    fun onFieldFocusChanged(field: ScheduleListEditField, focused: Boolean) {
        if (detached) return
        if (focused) {
            focusedField = field
            if (field == ScheduleListEditField.Note) {
                title = scheduleListFormTitleOnNoteFocus(title = title, newPlanTitle = newPlanTitle)
            }
        } else if (focusedField == field) {
            focusedField = null
        }
    }

    /** The form's focus group reports whether it has focus. */
    fun onRowFocusChanged(focused: Boolean) {
        if (detached) return
        if (owner != null) owner.onFormFocusChanged(this, focused)
        else rowFocused = focused
    }

    /** Empties both fields, also their selection and composition. */
    internal fun clear() {
        title = TextFieldValue()
        note = TextFieldValue()
    }

    private fun acceptedValue(
        field: ScheduleListEditField,
        current: TextFieldValue,
        value: TextFieldValue
    ): TextFieldValue? = scheduleListAcceptedFieldValue(
        current = current,
        new = value,
        fieldFocused = focusedField == field,
        // A form is never dragged (#963).
        rowDragged = false
    )
}
