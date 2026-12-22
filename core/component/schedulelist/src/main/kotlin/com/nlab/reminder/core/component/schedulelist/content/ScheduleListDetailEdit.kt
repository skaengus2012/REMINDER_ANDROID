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

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextRange
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.kotlin.NonBlankString

/*
 * Rules of the Compose list's detail field (#962). The field is the View list's `ScheduleDetailsEditText` in an
 * `AndroidView` (#949 decision); these rules decide what it is given and what the row saves.
 */

/**
 * What the detail field shows, in plain values: the fixed timing prefix with its styles, and the tags. The field turns
 * it into View spans, as the View list's formatters write them.
 *
 * @property prefix the timing text, which the field keeps from being edited, selected or tapped.
 * @property prefixColor the overdue colour (ARGB) over the whole prefix, or null.
 * @property repeatSymbolRange the bold, shifted repeat symbol inside [prefix].
 * @property tagTexts each tag text (`#name`); the field writes a space after each.
 * @property tagColor the tag colour (ARGB).
 *
 * @author Thalys
 */
@Immutable
internal data class ScheduleListDetailViewText(
    val prefix: String,
    val prefixColor: Int?,
    val repeatSymbolRange: TextRange?,
    val tagTexts: List<String>,
    val tagColor: Int,
)

/**
 * The detail field's text from the line built off the main thread (#964): the overdue colour only while the schedule
 * is not [completed] (the View's `decorateWithCompleted`), the tag colour always (the View's `TagStyleSpan`).
 */
internal fun scheduleListDetailViewTextOf(
    detail: ScheduleListDetailText,
    completed: Boolean,
    overdueColor: Int,
    tagColor: Int,
): ScheduleListDetailViewText {
    val text = detail.text.text
    return ScheduleListDetailViewText(
        prefix = text.substring(0, detail.timingLength),
        prefixColor = if (detail.overdueRange != null && completed.not()) overdueColor else null,
        repeatSymbolRange = detail.repeatSymbolRange,
        tagTexts = detail.tagRanges.map { range -> text.substring(range.start, range.end) },
        tagColor = tagColor,
    )
}

/**
 * How the detail field takes a new [ScheduleListDetailViewText].
 *
 * @author Thalys
 */
internal enum class ScheduleListDetailSync {
    /** Nothing to change. */
    None,

    /** The prefix keeps its characters; only its styles change, in place, so the cursor and a composition stay. */
    PrefixStyles,

    /** The prefix changes; the text after it stays and the cursor goes to the end (the View's prefix refresh). */
    Prefix,

    /** Prefix and tags are written again and the cursor goes to the end (the View's bind). */
    All,
}

/**
 * How the detail field takes [next] after it showed [bound].
 *
 * - Nothing shown yet, or [reset] (a blank title brought the row back): everything.
 * - Typed in and not saved yet ([userEdited]): only the prefix. Tags that change elsewhere wait for the save, as the
 *   typed title and note do (#961, #932 D6); the View list wrote them over the typed text.
 * - Otherwise: everything when the prefix characters or the tags changed; only the styles when only they changed.
 */
internal fun scheduleListDetailSyncOf(
    bound: ScheduleListDetailViewText?,
    next: ScheduleListDetailViewText,
    userEdited: Boolean,
    reset: Boolean,
): ScheduleListDetailSync {
    if (bound == null || reset) return ScheduleListDetailSync.All
    val prefixChanged = bound.prefix != next.prefix
    val prefixStylesChanged = bound.prefixColor != next.prefixColor || bound.repeatSymbolRange != next.repeatSymbolRange
    return when {
        userEdited.not() && (prefixChanged || bound.tagTexts != next.tagTexts || bound.tagColor != next.tagColor) ->
            ScheduleListDetailSync.All
        prefixChanged -> ScheduleListDetailSync.Prefix
        prefixStylesChanged -> ScheduleListDetailSync.PrefixStyles
        else -> ScheduleListDetailSync.None
    }
}

/**
 * The tag names a row saves: the detail field's, when it was typed in since the last save (the View's
 * `getCurrentTagTexts`), otherwise the schedule's.
 */
internal fun scheduleListSavedTagNames(typedTagNames: Set<NonBlankString>?, tags: List<Tag>): Set<NonBlankString> =
    typedTagNames ?: tags.mapTo(LinkedHashSet()) { it.name }

/**
 * Whether a row counts as focused: its focus group has focus (Compose) or its detail View has focus (the View's own
 * report, which may arrive before or after Compose's).
 */
internal fun scheduleListRowFocused(groupFocused: Boolean, detailViewFocused: Boolean): Boolean =
    groupFocused || detailViewFocused
