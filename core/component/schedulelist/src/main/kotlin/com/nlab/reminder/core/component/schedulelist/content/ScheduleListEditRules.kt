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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleEdit
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.kotlin.NonBlankString
import com.nlab.reminder.core.kotlin.trim
import com.nlab.reminder.core.kotlin.tryToNonBlankStringOrNull
import kotlin.math.min

/*
 * Editing rules of the Compose Content row (#961), taken from the View row (`ContentViewHolder`, `FlowExt`,
 * `layout_schedule_adapter_item_content.xml`) and the #932 decisions.
 */

/**
 * @author Thalys
 */
internal object ScheduleListEditRules {
    /**
     * How long a row stays without focus before its edit is saved, the note hides and the toolbar's Done button hides
     * (the View's `FOCUS_LOST_CONFIRMATION_DURATION` and the fragment's 100 ms waits).
     */
    const val FOCUS_LOST_CONFIRM_MILLIS = 100L
}

/**
 * A text field of a Content row. The detail field (#962) is the View list's field in an `AndroidView`; its text stays
 * in the View, and the row edit keeps only what it saves and what the drag mirror shows.
 *
 * @author Thalys
 */
internal enum class ScheduleListEditField { Title, Note, Detail }

/**
 * What a change of the title field comes to: the [value] to keep and whether focus moves to the note.
 *
 * @author Thalys
 */
internal data class ScheduleListTitleInput(val value: TextFieldValue, val moveToNote: Boolean)

/**
 * The title takes no line break: the View's title has `imeOptions="actionNext"` with a raw input type that is not
 * multi-line, so Enter is the Next action and moves to the note.
 *
 * - One line break inserted alone is Enter (a hardware key, or an IME that commits it), also over a selected range:
 *   the change is dropped and focus moves to the note.
 * - Any other inserted line break (a paste) becomes a space. Each `\r` and `\n` becomes one space, so the text
 *   keeps its length and the selection and composition stay valid. The View keeps pasted breaks; #961 lists this as
 *   an intended difference.
 * - Line breaks the title already had (saved by the View list) are kept.
 */
internal fun scheduleListTitleInputOf(old: TextFieldValue, new: TextFieldValue): ScheduleListTitleInput {
    val oldText = old.text
    val newText = new.text
    if (oldText == newText) return ScheduleListTitleInput(value = new, moveToNote = false)

    val maxPrefix = min(oldText.length, newText.length)
    var prefix = 0
    while (prefix < maxPrefix && oldText[prefix] == newText[prefix]) prefix++
    val maxSuffix = maxPrefix - prefix
    var suffix = 0
    while (suffix < maxSuffix && oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]) suffix++
    val insertedEnd = newText.length - suffix

    if (insertedEnd - prefix == 1 && newText[prefix] == '\n') {
        // Enter over a selected range too: the View's Next action leaves the text as it is.
        return ScheduleListTitleInput(value = old, moveToNote = true)
    }
    var hasLineBreak = false
    for (i in prefix until insertedEnd) {
        if (newText[i].isLineBreak()) {
            hasLineBreak = true
            break
        }
    }
    if (hasLineBreak.not()) return ScheduleListTitleInput(value = new, moveToNote = false)

    val replaced = buildString(newText.length) {
        append(newText, 0, prefix)
        for (i in prefix until insertedEnd) {
            val char = newText[i]
            append(if (char.isLineBreak()) ' ' else char)
        }
        append(newText, insertedEnd, newText.length)
    }
    return ScheduleListTitleInput(value = new.copy(text = replaced), moveToNote = false)
}

private fun Char.isLineBreak(): Boolean = this == '\n' || this == '\r'

/**
 * The value of a field after the list brings [external], the value the row's item has now.
 *
 * - While the row is edited ([editing]: focused, or its save still pending) the typed text stays (#932 intended
 *   difference: the View overwrote it).
 * - The same external value as last time keeps the field as it is, so text typed after the last save stays until the
 *   saved value comes back different (as the View, which binds only a changed item).
 * - An external value equal to the field keeps its selection.
 * - Otherwise the field takes the external value: the note with the cursor at the end (the View's
 *   `setSelection(length)`), the title with the cursor at the start (the View's `setText`).
 *
 * @param lastExternal the external value seen last.
 * @param cursorAtEnd the note's rule; false for the title.
 */
internal fun scheduleListSyncedFieldValue(
    current: TextFieldValue,
    lastExternal: String,
    external: String,
    editing: Boolean,
    cursorAtEnd: Boolean,
): TextFieldValue = when {
    editing || external == lastExternal || external == current.text -> current
    else -> TextFieldValue(
        text = external,
        selection = if (cursorAtEnd) TextRange(external.length) else TextRange.Zero
    )
}

/**
 * The edit saved when a row loses focus, as the View builds it: the title and the note trimmed, a blank note as
 * null, and none at all for a blank title (the View emits nothing; the row restores the title, #932 D6). It is sent
 * even when nothing changed, as in the View.
 */
internal fun scheduleListSimpleEditOf(
    id: ScheduleId,
    title: String,
    note: String,
    tagNames: Set<NonBlankString>,
): SimpleEdit? {
    val trimmedTitle = title.tryToNonBlankStringOrNull()?.trim() ?: return null
    return SimpleEdit(
        id = id,
        title = trimmedTitle,
        note = note.tryToNonBlankStringOrNull()?.trim(),
        tagNames = tagNames
    )
}

/**
 * The value a field keeps from a change it reports, or null to drop the change.
 *
 * Only the focused field of a row that is not dragged edits its text or selects a range. Without that, the text
 * field's own long press on another row would select a word there while the list starts a drag (#950 C4). A field
 * that is not focused still takes a cursor move (a tap places it, possibly before the focus arrives) and a change of
 * the composition only (a field that loses focus clears it; dropping that would leave the underline drawn). A dragged
 * row still takes the end of a range selection (a field that loses focus collapses it), so a word its own long press
 * selected is not left selected after the drop (#961 J2).
 *
 * @param fieldFocused this field has focus.
 * @param rowDragged the row is dragged, read at the change, not through recomposition.
 */
internal fun scheduleListAcceptedFieldValue(
    current: TextFieldValue,
    new: TextFieldValue,
    fieldFocused: Boolean,
    rowDragged: Boolean,
): TextFieldValue? {
    val sameText = new.text == current.text
    return when {
        sameText && new.selection == current.selection -> new
        rowDragged -> new.takeIf { sameText && current.selection.collapsed.not() && new.selection.collapsed }
        fieldFocused -> new
        sameText && new.selection.collapsed -> new
        else -> null
    }
}

/**
 * Whether a field has a selected range, not only a cursor (the View's `hasSelection()`). Only the focused field
 * counts: a field that loses focus collapses its selection.
 */
internal fun scheduleListHasRangeSelection(focused: Boolean, value: TextFieldValue): Boolean =
    focused && value.selection.collapsed.not()

/**
 * Whether a press on a row keeps its fields from taking focus until the finger lifts (#950 C4): the row is not
 * focused and a long press there would start a drag. The text field's own long press then cannot take focus from
 * the row being edited; a tap still focuses, because the guard ends before the field sees the lift.
 */
internal fun scheduleListEditPressGuarded(rowFocused: Boolean, canStartLongPressDrag: Boolean): Boolean =
    rowFocused.not() && canStartLongPressDrag

/**
 * What the focus scroll of the focused row reads (#961): the keyboard inset once it has settled, the row's height
 * while it fits the list (-1 when taller), and whether the row is at least partly shown.
 *
 * @author Thalys
 */
internal data class ScheduleListFocusScrollInput(
    val settledImeBottom: Int,
    val fittingHeight: Int,
    val rowVisible: Boolean,
)

/**
 * The area of the focused row brought into view (#961, #963): the row and, below it, the list's bottom scroll padding.
 * The View's list has that padding (`ScheduleListFragment`'s `updatePadding`), so its focus scroll stops the row
 * above it; the Compose list's bring-into-view counts its content padding as visible, so the area takes it in.
 *
 * The padding is cut to what the list has room for below the row, so a row that fits but not with all the padding
 * is still brought fully into view.
 *
 * @param height the row's height in pixels.
 * @param bottomPadding the list's bottom scroll padding in pixels.
 * @param viewportHeight the list's height in pixels.
 */
internal fun scheduleListFocusScrollRect(height: Int, bottomPadding: Int, viewportHeight: Int): Rect {
    val padding = bottomPadding.coerceIn(0, (viewportHeight - height).coerceAtLeast(0))
    return Rect(left = 0f, top = 0f, right = 1f, bottom = (height + padding).toFloat())
}

/**
 * Whether the focused row is brought fully into view again (the View's \`scrollToPosition\` when focus arrives, and
 * #950 C7: once more after the keyboard has opened, because the list shrinks with it).
 *
 * - The first value after the focus arrives: always.
 * - The keyboard inset settled higher than before (opening): yes; lower (closing): no, so hiding the keyboard does
 *   not pull back a row the user scrolled away (D22).
 * - The row's height changed while it fits the list (the note appears with the focus) and the row is shown: yes.
 *   A row taller than the list is left to the text field's own cursor scroll.
 */
internal fun scheduleListFocusScrollNeeded(
    previous: ScheduleListFocusScrollInput?,
    current: ScheduleListFocusScrollInput,
): Boolean = when {
    previous == null -> true
    current.settledImeBottom > previous.settledImeBottom -> true
    // A closing keyboard also lets a row fit the list again; that is no reason to pull it back either.
    current.settledImeBottom < previous.settledImeBottom -> false
    current.fittingHeight != previous.fittingHeight -> current.fittingHeight >= 0 && current.rowVisible
    else -> false
}
