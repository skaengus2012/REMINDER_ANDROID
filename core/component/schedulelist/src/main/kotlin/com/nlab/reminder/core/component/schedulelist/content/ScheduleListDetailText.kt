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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import com.nlab.reminder.core.component.displayformat.ScheduleTimingDisplayResource

/**
 * The detail line (timing and tags) of a Content row, built off the main thread (#964, D5 of #932).
 *
 * [text] carries only the styles that do not depend on the theme: the bold, shifted repeat symbol and the bold tags.
 * Colours are added while drawing by [scheduleListDetailStyledText], from [overdueRange] and [tagRanges].
 *
 * @property overdueRange the whole timing text when the schedule is overdue, whatever its completion; null otherwise.
 * @property repeatSymbolRange the repeat symbol `↩`, when the timing repeats.
 * @property tagRanges each `#name`, without the space that follows it.
 *
 * @author Thalys
 */
@Immutable
internal data class ScheduleListDetailText(
    val text: AnnotatedString,
    val overdueRange: TextRange?,
    val repeatSymbolRange: TextRange?,
    val tagRanges: List<TextRange>,
)

/**
 * Writes the detail line as the View list does (`ScheduleTimingDisplayFormatter` and `TagsDisplayFormatter`):
 * the date text and a space; for a repeat a space, `↩`, a space, the repeat text and two spaces (with an empty date
 * text only this repeat part); then each tag text followed by a space.
 *
 * @param dateTimeText the formatted trigger, empty when the schedule has no timing.
 * @param repeatText the repeat text, empty when the timing does not repeat.
 * @param tagTexts the tag texts (`#name`), in order.
 */
internal fun scheduleListDetailTextOf(
    dateTimeText: String,
    repeatText: String,
    overdue: Boolean,
    tagTexts: List<String>,
    repeatSymbolBaselineShift: BaselineShift,
): ScheduleListDetailText {
    var repeatSymbolRange: TextRange? = null
    val tagRanges = ArrayList<TextRange>(tagTexts.size)
    var timingLength = 0
    val text = buildAnnotatedString {
        if (dateTimeText.isNotEmpty()) {
            append(dateTimeText)
            append(' ')
        }
        if (repeatText.isNotEmpty()) {
            append(' ')
            val symbolStart = length
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, baselineShift = repeatSymbolBaselineShift)) {
                append(REPEAT_SYMBOL)
            }
            repeatSymbolRange = TextRange(symbolStart, length)
            append(' ')
            append(repeatText)
            append("  ")
        }
        timingLength = length
        tagTexts.forEach { tagText ->
            val tagStart = length
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(tagText) }
            tagRanges += TextRange(tagStart, length)
            append(' ')
        }
    }
    return ScheduleListDetailText(
        text = text,
        overdueRange = if (overdue && timingLength > 0) TextRange(0, timingLength) else null,
        repeatSymbolRange = repeatSymbolRange,
        tagRanges = tagRanges,
    )
}

/**
 * Whether the timing is before `entryAt`, as the View formatter decides the overdue red: a date and time is overdue
 * before `entryAt`, a date-only timing before the date of `entryAt`.
 */
internal fun scheduleTimingOverdue(resource: ScheduleTimingDisplayResource): Boolean = when (resource) {
    is ScheduleTimingDisplayResource.DateTime -> resource.triggerAt < resource.entryAt
    is ScheduleTimingDisplayResource.Date -> resource.triggerAt < resource.entryAt.date
}

/**
 * Adds the colours to [detail] while drawing: [overdueColor] over the overdue timing unless [completed], and
 * [tagColor] over every tag, completed or not (the View's `TagStyleSpan`).
 */
internal fun scheduleListDetailStyledText(
    detail: ScheduleListDetailText,
    completed: Boolean,
    overdueColor: Color,
    tagColor: Color,
): AnnotatedString {
    val overdueRange = detail.overdueRange?.takeUnless { completed }
    if (overdueRange == null && detail.tagRanges.isEmpty()) return detail.text
    return AnnotatedString.Builder(detail.text).apply {
        if (overdueRange != null) {
            addStyle(SpanStyle(color = overdueColor), overdueRange.start, overdueRange.end)
        }
        detail.tagRanges.forEach { range -> addStyle(SpanStyle(color = tagColor), range.start, range.end) }
    }.toAnnotatedString()
}

/**
 * Converts the View's repeat symbol shift into a Compose [BaselineShift].
 *
 * The View adds [shiftPx] (from `getDimensionPixelSize`, negative is up) to the paint's baseline shift. Compose adds
 * `ceil(ascent × multiplier)`, with the paint's (negative) ascent. Aiming half a pixel past [shiftPx] makes the ceiling
 * land on it while the measured [ascentPx] is close to the paint's ascent (within a fifth of it for a 2 px
 * shift).
 *
 * @param ascentPx the distance from the top of the text to its baseline, in pixels.
 */
internal fun repeatSymbolBaselineShiftOf(shiftPx: Int, ascentPx: Float): BaselineShift =
    if (ascentPx > 0f) BaselineShift((0.5f - shiftPx) / ascentPx) else BaselineShift.None

private const val REPEAT_SYMBOL = "↩"
