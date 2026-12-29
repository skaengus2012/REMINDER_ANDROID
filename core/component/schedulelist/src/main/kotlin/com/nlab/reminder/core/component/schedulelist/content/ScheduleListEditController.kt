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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleAdd
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleEdit
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.kotlin.NonBlankString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The editing of the Content rows of one list (#961): one [ScheduleListRowEdit] per row key, the row that has focus,
 * the saves that wait for a lost focus to be confirmed, and the toolbar's Done button.
 *
 * The row and its drag mirror read the same [ScheduleListRowEdit], so the mirror shows the typed text (#956 D10).
 * The real row creates its entry with [attach] and drops it with [detach]; the mirror only reads it with [rowEdit].
 *
 * Mirrors `ContentViewHolder` and `ScheduleListFragment`:
 * - a row whose focus group loses focus saves [ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS] later
 *   ([scheduleListSimpleEditOf]); focus coming back in that time cancels the save; a blank title is not saved and
 *   comes back from the list;
 * - [editCompleteVisible] (the toolbar's Done button) is on while a row is focused and goes off the same time after
 *   no row is.
 *
 * A row that leaves the composition while it is edited saves at once (back, rotation, the list hidden), unless its
 * key is no longer shown ([isShown]), which means its schedule is gone. Each edit session saves once.
 *
 * Forms (#963) keep a [ScheduleListFormEdit] here too, with [attachForm] and [detachForm], so they share [focusedKey],
 * [editCompleteVisible] and the focus scroll ([focusScrollTarget]). A form that loses focus adds its plan
 * [ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS] later ([scheduleListSimpleAddOf], `FormViewHolderDelegate`) and
 * clears its fields; a blank title adds nothing and keeps them. A form that leaves the composition while edited adds at
 * once, as a row saves, except on a configuration change ([isChangingConfigurations]): the View drops the typed text
 * there, and half-typed text must not become a plan.
 *
 * Call every function on the thread of [scope]'s dispatcher (the main thread for a UI scope).
 *
 * @author Thalys
 */
internal class ScheduleListEditController(
    private val scope: CoroutineScope,
    private val onSave: (SimpleEdit) -> Unit,
    private val onAdd: (SimpleAdd) -> Unit = {},
) {
    /** Whether a row key is in the shown list. */
    var isShown: (key: Any) -> Boolean = { true }

    /** Whether a row is dragged now, read when a field asks for focus or changes, not through recomposition. */
    var isDragged: (key: Any) -> Boolean = { false }

    /** Whether a long press on a row would start a drag now (the drag's own start check, #956). */
    var canStartLongPressDrag: (key: Any) -> Boolean = { false }

    /** Whether the host is being recreated for a configuration change, read when a form leaves (#963). */
    var isChangingConfigurations: () -> Boolean = { false }

    private val rows = HashMap<Any, ScheduleListRowEdit>()
    private val forms = HashMap<Any, ScheduleListFormEdit>()

    /**
     * The waiting saves of rows and adds of forms, by their edit. The edits compare by identity (keep them plain
     * classes, not data classes), so a new entry for the same key never cancels the old one's job.
     */
    private val saveJobs = HashMap<Any, Job>()
    private var editCompleteHideJob: Job? = null

    /** The key of the row whose focus group has focus, or null. */
    var focusedKey: Any? by mutableStateOf(null)
        private set

    /** Whether the toolbar shows its Done button (the View's `editCompleteVisible`). */
    var editCompleteVisible: Boolean by mutableStateOf(false)
        private set

    /** The entry of [key], or null when its row is not composed. */
    fun rowEdit(key: Any): ScheduleListRowEdit? = rows[key]

    /** The form entry of [key], or null when its form is not composed (#963). */
    fun formEdit(key: Any): ScheduleListFormEdit? = forms[key]

    /** The row or form of [key] that the focus scroll brings into view, or null when it is not composed. */
    fun focusScrollTarget(key: Any): ScheduleListFocusScrollTarget? = rows[key] ?: forms[key]

    /**
     * A new entry for the row of [key], from the row's values. It replaces an entry a composition left behind (one
     * that was thrown away never detaches), so a row never shares an entry another composition may detach.
     */
    fun attach(key: Any, id: ScheduleId, title: String, note: String, tags: List<Tag>): ScheduleListRowEdit =
        ScheduleListRowEdit(owner = this, key = key, id = id, title = title, note = note, tags = tags)
            .also { rows[key] = it }

    /**
     * A new entry for the form of [key] with empty fields (#963), replacing one a composition left behind, as [attach].
     *
     * @param item the form's item, see [ScheduleListFormEdit.syncItem].
     * @param newPlanTitle the title a blank title becomes when the note takes focus.
     */
    fun attachForm(key: Any, item: Any, newPlanTitle: String): ScheduleListFormEdit =
        ScheduleListFormEdit(owner = this, key = key, item = item, newPlanTitle = newPlanTitle)
            .also { forms[key] = it }

    /**
     * The form of [form] left the composition: a pending or running edit adds its plan at once, unless the host is
     * being recreated for a configuration change (the typed text is dropped, as the View's).
     */
    fun detachForm(form: ScheduleListFormEdit) {
        if (forms[form.key] === form) forms.remove(form.key)
        if (form.detached) return
        val wasEditing = form.editing
        // This entry's own focus, not its key: a new entry of the same key may have the focus now.
        val wasFocused = form.rowFocused
        form.detached = true
        saveJobs.remove(form)?.cancel()
        form.savePending = false
        form.pressGuarded = false
        form.rowFocused = false
        form.focusedField = null
        if (wasFocused && focusedKey == form.key) {
            focusedKey = null
            hideEditCompleteLater()
        }
        if (wasEditing && isChangingConfigurations().not()) confirmForm(form)
    }

    /** The row of [edit] left the composition: a pending or running edit is saved at once. */
    fun detach(edit: ScheduleListRowEdit) {
        if (rows[edit.key] === edit) rows.remove(edit.key)
        if (edit.detached) return
        val wasEditing = edit.editing
        edit.detached = true
        saveJobs.remove(edit)?.cancel()
        edit.savePending = false
        edit.rowFocused = false
        edit.groupFocused = false
        edit.detailViewFocused = false
        edit.focusedField = null
        edit.pressGuarded = false
        if (focusedKey == edit.key) {
            focusedKey = null
            hideEditCompleteLater()
        }
        if (wasEditing) confirm(edit)
    }

    /** Whether [key]'s title is focused with a selected range (the contract's range selection). */
    fun titleHasRangeSelection(key: Any): Boolean = rows[key]?.titleHasRangeSelection() ?: false

    /** Whether [key]'s note is focused with a selected range (the contract's range selection). */
    fun noteHasRangeSelection(key: Any): Boolean = rows[key]?.noteHasRangeSelection() ?: false

    /** Whether [key]'s title or note is focused with a selected range. */
    fun hasRangeSelection(key: Any): Boolean = titleHasRangeSelection(key) || noteHasRangeSelection(key)

    /** Whether [key]'s detail field has focus (the contract: swipe and drag cannot start, #962). */
    fun detailFocused(key: Any): Boolean = rows[key]?.focusedField == ScheduleListEditField.Detail

    /**
     * Whether the state at a press's DOWN keeps a long press on [key]'s row from starting a drag: a range selection
     * (#961) or a focused detail (#962). Read before the row's fields see the press, because a field's own long press
     * can move the focus away before the long press is checked (#962 device check 15).
     */
    fun longPressBlockedAtDown(key: Any): Boolean = hasRangeSelection(key) || detailFocused(key)

    /**
     * The row of [key] started to be dragged: a range its field's own long press selected under the finger is dropped,
     * so it is not left selected, with its menu, after the drop (#961 J2). Its fields are disabled by the drag.
     */
    fun onDragStarted(key: Any) {
        rows[key]?.collapseSelections()
    }

    /** Stops the waiting jobs; the list left. */
    fun dispose() {
        saveJobs.values.forEach { it.cancel() }
        saveJobs.clear()
        editCompleteHideJob?.cancel()
    }

    internal fun onRowFocusChanged(edit: ScheduleListRowEdit, focused: Boolean) {
        if (edit.detached || edit.rowFocused == focused) return
        edit.rowFocused = focused
        if (focused) {
            edit.savePending = false
            onFocusGained(edit = edit, key = edit.key)
        } else {
            edit.focusedField = null
            edit.savePending = true
            onFocusLost(edit = edit, key = edit.key) {
                edit.savePending = false
                confirm(edit)
            }
        }
    }

    internal fun onFormFocusChanged(form: ScheduleListFormEdit, focused: Boolean) {
        if (form.detached || form.rowFocused == focused) return
        form.rowFocused = focused
        if (focused) {
            form.savePending = false
            onFocusGained(edit = form, key = form.key)
        } else {
            form.focusedField = null
            form.savePending = true
            onFocusLost(edit = form, key = form.key) {
                form.savePending = false
                confirmForm(form)
            }
        }
    }

    private fun onFocusGained(edit: Any, key: Any) {
        saveJobs.remove(edit)?.cancel()
        focusedKey = key
        editCompleteHideJob?.cancel()
        editCompleteVisible = true
    }

    /** Runs [confirm] once the lost focus has stayed lost for the confirm time. */
    private fun onFocusLost(edit: Any, key: Any, confirm: () -> Unit) {
        if (focusedKey == key) focusedKey = null
        saveJobs[edit] = scope.launch {
            delay(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS)
            saveJobs.remove(edit)
            confirm()
        }
        hideEditCompleteLater()
    }

    private fun hideEditCompleteLater() {
        editCompleteHideJob?.cancel()
        editCompleteHideJob = scope.launch {
            delay(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS)
            if (focusedKey == null) editCompleteVisible = false
        }
    }

    private fun confirm(edit: ScheduleListRowEdit) {
        if (isShown(edit.key).not()) return
        val simpleEdit = scheduleListSimpleEditOf(
            id = edit.id,
            title = edit.title.text,
            note = edit.note.text,
            tagNames = scheduleListSavedTagNames(typedTagNames = edit.detailTagNames, tags = edit.tags)
        )
        // Saved or dropped, the typed detail is done with: the next list values are shown again (#962).
        edit.clearDetailEdit()
        if (simpleEdit == null) edit.restoreTitle() else onSave(simpleEdit)
    }

    /**
     * As the View: a blank title adds nothing and keeps the text; otherwise the fields clear, then the plan is
     * added.
     */
    private fun confirmForm(form: ScheduleListFormEdit) {
        if (isShown(form.key).not()) return
        val simpleAdd = scheduleListSimpleAddOf(title = form.title.text, note = form.note.text) ?: return
        form.clear()
        onAdd(simpleAdd)
    }
}

/**
 * The edit state of one Content row (#961), kept by the list so that the row and its drag mirror show the same.
 *
 * [title] and [note] are the field values; [rowFocused] is whether the row's focus group has focus and
 * [focusedField] which field has it. [noteVisible] is written by the row (its hiding waits, as the View's
 * `collectWithHiddenDebounce`). A row of a preview has no owner and keeps focus to itself.
 *
 * @author Thalys
 */
internal class ScheduleListRowEdit(
    private val owner: ScheduleListEditController?,
    val key: Any,
    id: ScheduleId,
    title: String,
    note: String,
    tags: List<Tag>,
) : ScheduleListFocusScrollTarget {
    // Snapshot state, so a write from a composition that is thrown away is thrown away with it.
    var id: ScheduleId by mutableStateOf(id)
        private set
    var tags: List<Tag> by mutableStateOf(tags)
        private set
    private var lastExternalTitle: String by mutableStateOf(title)
    private var lastExternalNote: String by mutableStateOf(note)

    var title: TextFieldValue by mutableStateOf(TextFieldValue(title))
        private set

    /** The note starts with the cursor at the end, as the View's first bind, so Next from the title lands there. */
    var note: TextFieldValue by mutableStateOf(TextFieldValue(note, selection = TextRange(note.length)))
        private set

    var rowFocused: Boolean by mutableStateOf(false)
        internal set

    var focusedField: ScheduleListEditField? by mutableStateOf(null)
        internal set

    /** The row's focus group has focus (Compose's report). */
    internal var groupFocused: Boolean = false

    /** The detail field's View has focus (the View's report, #962). State, so the row sees it change. */
    internal var detailViewFocused: Boolean by mutableStateOf(false)

    /**
     * The detail field's tag names since it was last typed in, or null when it was not typed in since the last save
     * (#962). Read only when saving.
     */
    var detailTagNames: Set<NonBlankString>? = null
        private set

    /** Whether the detail was typed in since the last save (#962); written only when it flips. */
    var detailUserEdited: Boolean by mutableStateOf(false)
        private set

    /**
     * A copy of the typed detail text, for the drag mirror only (#962), taken when the detail loses focus (a focused
     * detail cannot be dragged) or gets a new prefix; null when not typed in since the last save.
     */
    var detailTypedText: CharSequence? by mutableStateOf(null)
        private set

    /**
     * Ends the row's editing from its detail field when the row is scrolled out of the list (#962): set by the field's
     * View while it shows this row, null otherwise.
     */
    internal var leaveDetail: (() -> Unit)? = null

    /** Counts the times the detail must show the list's values again (a blank title restored, #962). */
    var detailResetCount: Int by mutableIntStateOf(0)
        private set

    /** Whether the note shows; the row writes it. */
    var noteVisible: Boolean by mutableStateOf(scheduleListContentNoteVisible(note = note, rowFocused = false))

    /** The row's height in pixels, for the focus scroll; the real row writes it. */
    override var height: Int by mutableIntStateOf(0)

    /** Brings the whole row into view; the real row attaches it, the mirror does not. */
    override val bringIntoViewRequester: BringIntoViewRequester = BringIntoViewRequester()

    /** A press on the row keeps its fields from taking focus until the finger lifts (#950 C4). */
    var pressGuarded: Boolean = false

    internal var savePending: Boolean = false
    internal var detached: Boolean = false

    /** Focused, or the save of a lost focus still waits: typed text is kept. */
    val editing: Boolean get() = rowFocused || savePending

    /**
     * Whether the detail field stays shown although the schedule no longer has a detail line: while its View has focus
     * or holds typed text, so tags removed elsewhere do not take the field away under the finger (#962).
     */
    val detailKeptShown: Boolean get() = detailViewFocused || detailUserEdited

    /** Whether the fields may take focus now: not while the row is dragged or a press guard is on. */
    fun canFocus(): Boolean = pressGuarded.not() && owner?.isDragged(key) != true

    /** Whether a press at this moment should guard the fields ([scheduleListEditPressGuarded]). */
    fun shouldGuardPress(): Boolean = scheduleListEditPressGuarded(
        rowFocused = rowFocused,
        canStartLongPressDrag = owner?.canStartLongPressDrag(key) == true
    )

    fun titleHasRangeSelection(): Boolean =
        scheduleListHasRangeSelection(focused = focusedField == ScheduleListEditField.Title, value = title)

    fun noteHasRangeSelection(): Boolean =
        scheduleListHasRangeSelection(focused = focusedField == ScheduleListEditField.Note, value = note)

    /**
     * Takes the row's values from the list ([scheduleListSyncedFieldValue]). Writes nothing when nothing changed. It
     * runs in the row's composition, so its reads are not observed: typing must not recompose the item around it.
     */
    fun syncExternal(id: ScheduleId, title: String, note: String, tags: List<Tag>): Unit =
        Snapshot.withoutReadObservation { applyExternal(id, title, note, tags) }

    private fun applyExternal(id: ScheduleId, title: String, note: String, tags: List<Tag>) {
        if (this.id != id) this.id = id
        if (this.tags != tags) this.tags = tags
        if (title != lastExternalTitle) {
            val synced = scheduleListSyncedFieldValue(
                current = this.title,
                lastExternal = lastExternalTitle,
                external = title,
                editing = editing,
                cursorAtEnd = false
            )
            if (synced != this.title) this.title = synced
            lastExternalTitle = title
        }
        if (note != lastExternalNote) {
            val synced = scheduleListSyncedFieldValue(
                current = this.note,
                lastExternal = lastExternalNote,
                external = note,
                editing = editing,
                cursorAtEnd = true
            )
            if (synced != this.note) this.note = synced
            lastExternalNote = note
        }
    }

    /**
     * A change from the title field. Returns true when it was Enter, and focus should move to the note
     * ([scheduleListTitleInputOf]).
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

    fun onFieldFocusChanged(field: ScheduleListEditField, focused: Boolean) {
        if (detached) return
        if (focused) focusedField = field
        else if (focusedField == field) focusedField = null
    }

    /** The row's focus group reports whether it has focus. */
    fun onRowFocusChanged(focused: Boolean) {
        if (detached) return
        groupFocused = focused
        updateRowFocus()
    }

    /**
     * The detail field's View reports its focus (#962). The row counts as focused while the group or the View has
     * focus, so a lag between the two reports is not a focus loss; the save's 100 ms wait absorbs the rest.
     */
    fun onDetailViewFocusChanged(focused: Boolean) {
        if (detached) return
        detailViewFocused = focused
        onFieldFocusChanged(ScheduleListEditField.Detail, focused)
        updateRowFocus()
    }

    /** The detail field was typed in: its current [tagNames], for the save (#962). */
    fun onDetailUserEdit(tagNames: Set<NonBlankString>) {
        if (detached) return
        detailTagNames = tagNames
        if (detailUserEdited.not()) detailUserEdited = true
    }

    /** A copy of the typed detail [text], for the drag mirror; kept only while the detail has typed text (#962). */
    fun onDetailTextCopy(text: CharSequence) {
        if (detached || detailUserEdited.not()) return
        detailTypedText = text
    }

    private fun updateRowFocus() {
        val focused = scheduleListRowFocused(groupFocused = groupFocused, detailViewFocused = detailViewFocused)
        if (owner != null) owner.onRowFocusChanged(this, focused)
        else rowFocused = focused
    }

    internal fun clearDetailEdit() {
        detailTagNames = null
        detailTypedText = null
        if (detailUserEdited) detailUserEdited = false
    }

    internal fun collapseSelections() {
        if (title.selection.collapsed.not()) title = title.copy(selection = TextRange(title.selection.max))
        if (note.selection.collapsed.not()) note = note.copy(selection = TextRange(note.selection.max))
    }

    internal fun restoreTitle() {
        title = TextFieldValue(lastExternalTitle)
        detailResetCount++
    }

    private fun acceptedValue(
        field: ScheduleListEditField,
        current: TextFieldValue,
        value: TextFieldValue
    ): TextFieldValue? = scheduleListAcceptedFieldValue(
        current = current,
        new = value,
        fieldFocused = focusedField == field,
        rowDragged = owner?.isDragged(key) == true
    )
}
