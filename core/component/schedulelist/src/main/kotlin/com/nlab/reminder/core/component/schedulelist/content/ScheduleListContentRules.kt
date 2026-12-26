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

import kotlin.math.max

/*
 * Layout and display rules of the Compose Content row (#954), taken from the View row
 * (`layout_schedule_adapter_item_content.xml`, `ContentViewHolder`, `ScheduleDetailsEditText`).
 * Sizes are in any one unit (pixels in the row), so the rules stay plain numbers.
 */

/** The note shows when it has text, or while the row is focused (then with the "Add note" hint when empty). */
internal fun scheduleListContentNoteVisible(note: String?, rowFocused: Boolean): Boolean =
    note.isNullOrEmpty().not() || rowFocused

/** The detail line shows when the schedule has a timing or at least one tag. */
internal fun scheduleListContentDetailVisible(hasTiming: Boolean, tagCount: Int): Boolean =
    hasTiming || tagCount > 0

/**
 * The detail line as the View writes it: the timing text (which already ends with a space when it is not empty),
 * then every tag followed by a space, the last one included.
 */
internal fun scheduleListContentDetailText(timingText: String, tagTexts: List<String>): String = buildString {
    append(timingText)
    tagTexts.forEach { tagText -> append(tagText).append(' ') }
}

/**
 * A colour token of the Content row's texts. The composable maps each one to `PlaneatTheme.colors`.
 *
 * @author Thalys
 */
internal enum class ScheduleListContentTone {
    Content1, Content2, Content2Hint, Content3
}

/**
 * @author Thalys
 */
internal data class ScheduleListContentTones(
    val title: ScheduleListContentTone,
    val note: ScheduleListContentTone,
    val noteHint: ScheduleListContentTone,
    val detail: ScheduleListContentTone,
)

/**
 * Text tones from the synced completion state, as the View's `content1_schedule` and `content2_schedule` state lists.
 * The hint is not a state list in the View, so it keeps its tone when completed.
 */
internal fun scheduleListContentTonesOf(completionChecked: Boolean): ScheduleListContentTones =
    if (completionChecked) ScheduleListContentTones(
        title = ScheduleListContentTone.Content3,
        note = ScheduleListContentTone.Content3,
        noteHint = ScheduleListContentTone.Content2Hint,
        detail = ScheduleListContentTone.Content3,
    ) else ScheduleListContentTones(
        title = ScheduleListContentTone.Content1,
        note = ScheduleListContentTone.Content2,
        noteHint = ScheduleListContentTone.Content2Hint,
        detail = ScheduleListContentTone.Content2,
    )

/**
 * Where the title sits: [top] and [height] of its box, and [textTop], where its text starts.
 *
 * @author Thalys
 */
internal data class ScheduleListContentTitleBox(
    val top: Float,
    val height: Float,
    val textTop: Float,
)

/**
 * Places the title so that its first line is centred on the complete button (D23: the View aligns the baseline to an
 * invisible button instead). The box is at least [minHeight] high (the View's `schedule_check_size`), with text
 * shorter than that centred in it. The box never starts above the row.
 *
 * @param centerY the vertical centre of the complete button.
 * @param textHeight the height of the whole title text.
 * @param firstLineHeight the height of one title line; capped by [textHeight], because a probe line with Hangul can
 * be taller than a Latin-only title.
 */
internal fun scheduleListContentTitleBox(
    centerY: Float,
    minHeight: Float,
    textHeight: Float,
    firstLineHeight: Float,
): ScheduleListContentTitleBox =
    if (textHeight < minHeight) {
        val top = max(0f, centerY - minHeight / 2)
        ScheduleListContentTitleBox(top = top, height = minHeight, textTop = top + (minHeight - textHeight) / 2)
    } else {
        val top = max(0f, centerY - firstLineHeight.coerceAtMost(textHeight) / 2)
        ScheduleListContentTitleBox(top = top, height = textHeight, textTop = top)
    }

/**
 * The space after the title, note and detail: the info button while it shows; else, in selection mode, the selection
 * width (the View sets `goneEndMargin` to it); else the View's XML `goneMarginEnd`. The View sets 0 after leaving
 * selection mode, a latent bug (#932 intended differences); here the XML value comes back.
 *
 * It follows [selectionMode] itself, not the transition, because the title width changes at once (#932).
 */
internal fun scheduleListContentTitleEndPadding(
    infoVisible: Boolean,
    selectionMode: Boolean,
    infoButtonSize: Float,
    selectionEndPadding: Float,
    goneMargin: Float,
): Float = when {
    infoVisible -> infoButtonSize
    selectionMode -> selectionEndPadding
    else -> goneMargin
}

/**
 * The top of the bottom line: [margin] below the last shown text, and never above [minTop] (the View's selection
 * button, always laid out from the top of the row to the line).
 */
internal fun scheduleListContentLineTop(minTop: Float, lastTextBottom: Float, margin: Float): Float =
    max(minTop, lastTextBottom + margin)
