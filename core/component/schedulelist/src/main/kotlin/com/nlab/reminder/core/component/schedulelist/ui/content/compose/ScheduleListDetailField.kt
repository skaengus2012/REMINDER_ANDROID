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

package com.nlab.reminder.core.component.schedulelist.ui.content.compose

import android.content.res.Resources
import android.graphics.Typeface
import android.text.InputType
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged
import com.nlab.reminder.core.component.schedulelist.R
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailSync
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailViewText
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListRowEdit
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDetailFocusLostWhileHidden
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDetailFocusable
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDetailSyncOf
import com.nlab.reminder.core.component.schedulelist.ui.content.RepeatSymbolBaselineShiftSpan
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleDetailsEditText
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListDetailFieldLayout
import com.nlab.reminder.core.component.schedulelist.ui.content.TagsDisplayFormatter
import com.nlab.reminder.core.android.view.inputmethod.hideSoftInputFromWindow
import com.nlab.reminder.core.data.model.Tag

/**
 * The detail (timing and tags) field of a Compose Content row (#962): the View list's [ScheduleDetailsEditText] in an
 * [AndroidView], because #949 found Korean composition failures in a Compose field (its OQ-3 rule keeps the whole field
 * a View). Read-only and editing are the same View, so switching changes neither height nor baseline.
 *
 * - The text is the #964 line built off the main thread ([text]), written as the View list's spans in the Compose
 *   theme's colours; [scheduleListDetailSyncOf] decides how much is written again.
 * - The View sits in the row's focus group; it also reports its own focus to [edit], so the row counts as focused
 *   while either has it. It is focusable only with tags and while [enabled] (a View that takes focus by touch does not
 *   ask Compose), and [ScheduleDetailsEditText.focusGate] keeps it from taking focus behind the row's press guard or
 *   while the row is dragged (#950 C4).
 * - Typing (not binding) pushes the tag names into [edit] for the save; a copy of the text for the mirror is taken
 *   when the field loses focus or gets a new prefix under typed text.
 * - The View sits in a [ScheduleListDetailFieldLayout], which takes the touches the field turns down (the timing
 *   prefix), so they never reach the row's other fields.
 * - A View that loses focus because it is hidden (a focused row scrolled far away, which Compose keeps composed) ends
 *   the row's editing: the focus is cleared, which saves, and the keyboard hides, as the View list's recycled row.
 * - The View is reused when the list reuses the row; it then forgets the previous row's edit.
 *
 * @param tags the schedule's tags, as the list has them now.
 * @param isMirror the drag mirror: never focusable, writes nothing, and shows the typed copy of the dragged row.
 */
@Composable
internal fun ScheduleListDetailField(
    text: ScheduleListDetailViewText,
    tags: List<Tag>,
    edit: ScheduleListRowEdit,
    color: Color,
    enabled: Boolean,
    isMirror: Boolean,
    modifier: Modifier = Modifier,
) {
    val textColor = color.toArgb()
    val focusManager = LocalFocusManager.current
    val hostView = LocalView.current
    AndroidView(
        factory = { context ->
            val frame = LayoutInflater.from(context)
                .inflate(R.layout.layout_schedule_compose_detail_field, null, false) as ScheduleListDetailFieldLayout
            val view = frame.field
            // As ContentViewHolder: multi-line, with Enter as the Done action.
            view.setRawInputType(InputType.TYPE_CLASS_TEXT)
            val holder = DetailFieldHolder()
            view.tag = holder
            // Set once: the mirror and a View that left its row have no edit, so they never take focus.
            view.focusGate = { holder.enabled && holder.edit?.canFocus() == true }
            view.setOnFocusChangeListener { _, hasFocus ->
                val currentEdit = holder.edit ?: return@setOnFocusChangeListener
                // The mirror's copy, taken once when typing ends here: a focused detail cannot be dragged.
                if (hasFocus.not()) currentEdit.onDetailTextCopy(view.textCopy())
                currentEdit.onDetailViewFocusChanged(hasFocus)
                if (scheduleListDetailFocusLostWhileHidden(focused = hasFocus, shown = view.isShown)) {
                    // The row's focus group still has the hidden View's focus; clearing it ends editing, which saves.
                    // A View that lost focus leaves the keyboard up, so it is hidden here too. Posted, because the
                    // focus may be lost inside Compose's own placement or teardown, and checked again then: a View
                    // that left its row (reused or released) or a screen that left does nothing. The focus manager
                    // and the host are the list's own, the same for every row this View is reused in.
                    view.post {
                        val stillHidden = scheduleListDetailFocusLostWhileHidden(
                            focused = view.hasFocus(),
                            shown = view.isShown
                        )
                        if (holder.edit === currentEdit && stillHidden && hostView.isAttachedToWindow) {
                            focusManager.clearFocus(force = true)
                            hostView.hideSoftInputFromWindow()
                        }
                    }
                }
            }
            // Registered after the field's own watcher, so its fix-ups (a tag restored, a space confirmed) are done.
            // The text is read again: a nested setText leaves later watchers with the replaced Editable.
            view.doAfterTextChanged {
                if (view.isBindingDetailText) return@doAfterTextChanged
                holder.edit?.onDetailUserEdit(tagNames = view.getCurrentTagTexts())
            }
            frame
        },
        modifier = modifier,
        onReset = { frame -> frame.field.forgetRow() },
        onRelease = { frame -> frame.field.forgetRow() },
        update = { frame ->
            val view = frame.field
            val holder = view.tag as DetailFieldHolder
            holder.edit = if (isMirror) null else edit
            if (view.currentTextColor != textColor) view.setTextColor(textColor)
            if (holder.tagColor != text.tagColor) {
                holder.tagColor = text.tagColor
                holder.tagsFormatter = TagsDisplayFormatter(tagColor = text.tagColor)
                view.initialize(tagsDisplayFormatter = holder.tagsFormatter)
            }
            holder.enabled = enabled && isMirror.not()
            view.isEnabled = holder.enabled
            // Read as state, so a focus that leaves runs this update again and a detail whose tags went away
            // elsewhere stops being focusable then (the View's setInputAvailable on every bind). Making a focused
            // View unfocusable clears its focus, which saves; that waits until after this update.
            val detailFocused = isMirror.not() && edit.detailViewFocused
            val focusable = scheduleListDetailFocusable(
                isMirror = isMirror,
                enabled = enabled,
                hasTags = tags.isNotEmpty(),
                detailFocused = detailFocused
            )
            if (focusable || view.hasFocus().not()) view.setFocusableInAnyMode(focusable)

            val typedText = if (isMirror && edit.detailUserEdited) edit.detailTypedText else null
            if (typedText != null) {
                // The mirror shows what the dragged row shows (#956 D10).
                if (holder.mirrorText !== typedText) {
                    holder.mirrorText = typedText
                    holder.bound = null
                    view.bindDetailText(
                        sync = ScheduleListDetailSync.All,
                        timingText = "",
                        tags = tags,
                        tagsText = { typedText }
                    )
                }
            } else {
                holder.mirrorText = null
                val resetCount = edit.detailResetCount
                val sync = scheduleListDetailSyncOf(
                    bound = holder.bound,
                    next = text,
                    userEdited = isMirror.not() && edit.detailUserEdited,
                    reset = resetCount != holder.boundResetCount
                )
                holder.boundResetCount = resetCount
                if (sync != ScheduleListDetailSync.None) {
                    holder.bound = text
                    view.bindDetailText(
                        sync = sync,
                        timingText = text.prefixSpanned(view.resources),
                        tags = tags,
                        tagsText = { holder.tagsFormatter.formatTexts(text.tagTexts) }
                    )
                    // A new prefix under typed text: the mirror's copy follows it.
                    if (isMirror.not() && sync != ScheduleListDetailSync.All) edit.onDetailTextCopy(view.textCopy())
                    // A field that is only shown has nothing to expand: drop the 500 ms tag-bounds adjust its
                    // selection scheduled.
                    if (view.hasFocus().not()) view.cancelPendingTagSelectionAdjust()
                }
            }
            if (focusable.not() && view.hasFocus()) {
                // Disabling ends editing, which saves (#932 contract), as a disabled Compose field loses focus.
                view.post {
                    if (view.isEnabled.not()) {
                        view.setFocusableInAnyMode(false)
                        view.clearFocus()
                    }
                }
            }
        }
    )
}

/** What the field remembers between updates; kept on the View, which moves between rows when the list reuses it. */
private class DetailFieldHolder {
    var edit: ScheduleListRowEdit? = null
    var enabled: Boolean = false
    var bound: ScheduleListDetailViewText? = null
    var boundResetCount: Int = 0
    var mirrorText: CharSequence? = null
    var tagColor: Int? = null
    var tagsFormatter: TagsDisplayFormatter = TagsDisplayFormatter(tagColor = 0)
}

/** The View leaves its row (reused for another, or released): nothing of the old row stays wired to it. */
private fun ScheduleDetailsEditText.forgetRow() {
    val holder = tag as DetailFieldHolder
    holder.edit = null
    holder.enabled = false
    holder.bound = null
    holder.mirrorText = null
    cancelPendingTagSelectionAdjust()
    if (hasFocus()) clearFocus()
}

private fun ScheduleDetailsEditText.setFocusableInAnyMode(focusable: Boolean) {
    isFocusable = focusable
    isFocusableInTouchMode = focusable
}

private fun ScheduleDetailsEditText.textCopy(): CharSequence = SpannableString(text ?: "")

/**
 * The fixed prefix as the View list's `ScheduleTimingDisplayFormatter` writes it: the overdue colour over all of it,
 * the repeat symbol bold and shifted by the View's pixel shift.
 */
private fun ScheduleListDetailViewText.prefixSpanned(resources: Resources): CharSequence {
    if (prefix.isEmpty()) return ""
    val builder = SpannableStringBuilder(prefix)
    repeatSymbolRange?.let { range ->
        builder.setSpan(StyleSpan(Typeface.BOLD), range.start, range.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        builder.setSpan(RepeatSymbolBaselineShiftSpan(resources), range.start, range.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    prefixColor?.let { overdueColor ->
        builder.setSpan(ForegroundColorSpan(overdueColor), 0, prefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return builder
}
