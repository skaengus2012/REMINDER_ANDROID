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

/**
 * Whether the detail field's View may take focus: not in the mirror, only while fields are enabled, and only with tags
 * (the View's `setInputAvailable`), except that a focused field stays focusable, so tags removed elsewhere do not take
 * the focus away from the finger.
 */
internal fun scheduleListDetailFocusable(
    isMirror: Boolean,
    enabled: Boolean,
    hasTags: Boolean,
    detailFocused: Boolean,
): Boolean = isMirror.not() && enabled && (hasTags || detailFocused)

/**
 * Whether the focused row's detail was scrolled out of the list (#962 device check 20-2): Compose keeps a focused row
 * composed and its View keeps the focus, so the row would stay in editing. The View list's RecyclerView recycles the
 * row, which drops the focus, saves and hides the keyboard; the Compose list ends the row's editing the same way. Only
 * the user's scroll counts ([scheduleListUserScrollingOf]): a row that the keyboard covers, and that the list then
 * scrolls into view itself, stays in editing (#962 device recheck of 2a4f6cd0, a row near the bottom).
 */
internal fun scheduleListDetailScrolledAway(
    detailFocused: Boolean,
    rowVisible: Boolean,
    userScrolling: Boolean,
): Boolean = detailFocused && rowVisible.not() && userScrolling

/**
 * Whether the list scrolls because of the user (#962): while the user drags it, and through the fling that follows the
 * drag, until the list stops. A scroll from code, such as the one that brings a focused row above the keyboard, is not
 * the user's.
 *
 * @param wasUserScrolling the previous value.
 * @param dragging the user drags the list now.
 * @param scrollInProgress the list scrolls now, by anything.
 */
internal fun scheduleListUserScrollingOf(
    wasUserScrolling: Boolean,
    dragging: Boolean,
    scrollInProgress: Boolean,
): Boolean = dragging || (wasUserScrolling && scrollInProgress)

/**
 * The contract's conditions for a long press on a row (#956, #961, #962), with [blockedAtDown] read at the press's
 * DOWN ([ScheduleListEditController.longPressBlockedAtDown]: a range selection or a focused detail) and [detailFocused]
 * read when the long press fires. A field's own long press can move the focus or change the selection between the two,
 * so either blocks the drag; both go in as the range, which the contract blocks alike.
 */
internal fun scheduleListLongPressConditionsOf(
    selectionMode: Boolean,
    listSwiping: Boolean,
    blockedAtDown: Boolean,
    detailFocused: Boolean,
): ScheduleListContentConditions = ScheduleListContentConditions(
    selectionMode = selectionMode,
    listSwiping = listSwiping,
    titleHasRangeSelection = blockedAtDown,
    detailFocused = detailFocused
)

/**
 * One step of the keyboard hide after the detail field (#962): a View that loses focus leaves the keyboard up, so as
 * `ScheduleListFragment` the keyboard hides once no row has been focused for 100 ms, but only when the detail had focus
 * last (the Compose fields hide it themselves).
 *
 * @property armed the detail of the focused row had focus at the last value.
 * @property waitToHide no row is focused and the detail had focus: hide after the wait, unless a row is focused again.
 *
 * @author Thalys
 */
internal data class ScheduleListKeyboardHideStep(val armed: Boolean, val waitToHide: Boolean)

/**
 * The next [ScheduleListKeyboardHideStep] after [armed], for [detailFocused]: whether the focused row's detail has focus,
 * or null when no row is focused.
 */
internal fun scheduleListKeyboardHideStepOf(armed: Boolean, detailFocused: Boolean?): ScheduleListKeyboardHideStep =
    if (detailFocused != null) ScheduleListKeyboardHideStep(armed = detailFocused, waitToHide = false)
    else ScheduleListKeyboardHideStep(armed = false, waitToHide = armed)
