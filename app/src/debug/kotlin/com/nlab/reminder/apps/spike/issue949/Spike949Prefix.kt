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

package com.nlab.reminder.apps.spike.issue949

import android.content.res.Resources
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * The five fields of the #949 spike screen. Never merged.
 *
 * F1–F4 have a timing prefix; F5 has none and is the control (it always uses the insertion mode, base 0).
 * Keep the tags in sync with the device test procedure in docs/spec/issue949/plan.md and with
 * [Spike949ViewSeeder], which seeds the same items (V1–V4) for the View run.
 *
 * @param tagGroups tags separated by a space; the tags inside one group are adjacent (`#a#b`).
 *
 * @author Thalys
 */
internal enum class Spike949FieldId(
    val label: String,
    val description: String,
    val tagGroups: List<List<String>>,
) {
    F1(label = "F1", description = "tomorrow 09:00", tagGroups = listOf(listOf("work"), listOf("회의"))),
    F2(label = "F2", description = "yesterday 09:00 (overdue)", tagGroups = listOf(listOf("a", "b"), listOf("c"))),
    F3(label = "F3", description = "tomorrow 09:00, ↩ Daily", tagGroups = listOf(listOf("여행"), listOf("plan"))),
    F4(label = "F4", description = "tomorrow 09:00, long repeat", tagGroups = listOf(listOf("long"))),
    F5(label = "F5", description = "no prefix (control)", tagGroups = listOf(listOf("x"))),
}

/**
 * The fixed trigger of a field. [repeatText] is the repeat as the View would print it after `↩`,
 * or null for no repeat.
 */
@Immutable
internal data class Spike949Timing(
    val triggerAt: Instant,
    val repeatText: String?,
)

internal const val SPIKE949_REPEAT_DAILY = "Daily"
/**
 * The View's text for the seeder's V4 repeat (every 2 weeks, every day of the week; `contentEveryWeeks`, Sunday first),
 * in English under an English locale and in Korean otherwise, as the app's resources resolve. Long enough for F4's
 * prefix to wrap to a second line at 12sp on a phone (C9).
 */
internal val SPIKE949_REPEAT_LONG: String =
    if (Locale.getDefault().language == "en") {
        "Every 2 weeks on Sunday, Monday, Tuesday, Wednesday, Thursday, Friday and Saturday"
    } else {
        "2주마다 일요일, 월요일, 화요일, 수요일, 목요일, 금요일 및 토요일"
    }

/**
 * Fixed trigger instants per field, computed once from [now] in the device's zone, so the time zone switch
 * changes only how they are printed.
 */
internal fun createSpike949Timings(
    now: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
): Map<Spike949FieldId, Spike949Timing> {
    val today = now.atZone(zone).toLocalDate()
    fun at(date: LocalDate): Instant = date.atTime(LocalTime.of(9, 0)).atZone(zone).toInstant()
    val tomorrow = at(today.plusDays(1))
    return mapOf(
        Spike949FieldId.F1 to Spike949Timing(triggerAt = tomorrow, repeatText = null),
        Spike949FieldId.F2 to Spike949Timing(triggerAt = at(today.minusDays(1)), repeatText = null),
        Spike949FieldId.F3 to Spike949Timing(triggerAt = tomorrow, repeatText = SPIKE949_REPEAT_DAILY),
        Spike949FieldId.F4 to Spike949Timing(triggerAt = tomorrow, repeatText = SPIKE949_REPEAT_LONG),
    )
}

internal enum class Spike949TimeZoneOption(val label: String, val zoneId: ZoneId) {
    SEOUL(label = "Seoul", zoneId = ZoneId.of("Asia/Seoul")),
    UTC(label = "UTC", zoneId = ZoneId.of("UTC")),
    LA(label = "LA", zoneId = ZoneId.of("America/Los_Angeles")),
}

internal enum class Spike949EntryOption(val label: String, val offset: Duration) {
    NOW(label = "now", offset = Duration.ZERO),
    PLUS_2D(label = "+2d", offset = Duration.ofDays(2)),
}

internal enum class Spike949ShiftMode(val label: String) {
    /** The View's pixel shift converted to Compose's sign and unit. */
    COMPOSE(label = "Compose"),

    /** The Android value copied as is, to show that the sign is the opposite (FR-6). */
    RAW(label = "Raw"),
}

/**
 * A style range of the prefix, `[start, end)` in prefix coordinates.
 */
@Immutable
internal data class Spike949PrefixStyle(
    val style: SpanStyle,
    val start: Int,
    val end: Int,
)

/**
 * The timing prefix shown before the tags. A plain text plus style ranges rather than an `AnnotatedString`,
 * so the [Spike949OutputTransformation] can pass each range to `TextFieldBuffer.addStyle` as is.
 */
@Immutable
internal data class Spike949Prefix(
    val text: String,
    val styles: List<Spike949PrefixStyle>,
) {
    val length: Int get() = text.length

    companion object {
        val Empty: Spike949Prefix = Spike949Prefix(text = "", styles = emptyList())
    }
}

/**
 * Builds the prefix the way `ScheduleTimingDisplayFormatter` does:
 * - text: `<date time> ` without a repeat, `<date time>  ↩ <repeat>  ` with one (`TextUtils.concat(dateTime, " ",
 *   " ↩ <repeat>  ")`, `ScheduleTimingDisplayFormatter.kt:175, 201-213`).
 * - the whole prefix red when not completed and the trigger is before entryAt (`:178-199`).
 * - `↩` only: bold and shifted up by [baselineShiftMultiplier] (`:201-213`, `:238-247`).
 *
 * The date and time pattern is not the View's (its patterns depend on the resources); only the length change across
 * time zones matters here.
 */
internal fun buildSpike949Prefix(
    timing: Spike949Timing,
    zone: ZoneId,
    entryAt: Instant,
    completed: Boolean,
    red: Color,
    baselineShiftMultiplier: Float,
): Spike949Prefix {
    val dateTimeText = SPIKE949_DATE_TIME_FORMATTER.format(timing.triggerAt.atZone(zone))
    val styles = mutableListOf<Spike949PrefixStyle>()
    val text = buildString {
        append(dateTimeText)
        append(' ')
        if (timing.repeatText != null) {
            append(' ')
            val symbolIndex = length
            append('↩')
            styles += Spike949PrefixStyle(
                style = SpanStyle(
                    fontWeight = FontWeight.Bold,
                    baselineShift = BaselineShift(baselineShiftMultiplier),
                ),
                start = symbolIndex,
                end = symbolIndex + 1,
            )
            append(' ')
            append(timing.repeatText)
            append("  ")
        }
    }
    val overdue = completed.not() && timing.triggerAt.isBefore(entryAt)
    if (overdue) {
        // Added first so the repeat symbol's style is applied on top of it, as the View nests its spans.
        styles.add(0, Spike949PrefixStyle(style = SpanStyle(color = red), start = 0, end = text.length))
    }
    return Spike949Prefix(text = text, styles = styles)
}

private val SPIKE949_DATE_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("M/d (E) a h:mm", Locale.getDefault())

/**
 * The repeat symbol's baseline shift (FR-6).
 *
 * The View adds `getDimensionPixelSize(schedule_repeat_symbol_baseline_adjust)` (`-0.5sp`, `dimens.xml:25`) to
 * `TextPaint.baselineShift`, where negative moves the glyph up. Compose's `BaselineShift(m)` is applied on Android as
 * `baselineShift += (ascent * m).toInt()`; the ascent is negative, so a positive `m` moves the glyph up.
 * - [composeMultiplier] `= (|shiftPx| + 0.5) / |ascent|`, so the truncation lands on the same pixel count as the View.
 * - [rawMultiplier] `= shiftPx / |ascent|`, the Android sign copied as is (moves the glyph down).
 *
 * @param shiftPx the View's shift, rounded like `Resources.getDimensionPixelSize`.
 * @param ascentPx the ascent of a bold 12sp `Paint` with the default typeface (negative).
 */
@Immutable
internal data class Spike949BaselineShift(
    val shiftPx: Int,
    val ascentPx: Float,
) {
    val composeMultiplier: Float
        get() = if (shiftPx == 0 || ascentPx == 0f) 0f else (abs(shiftPx) + 0.5f) / abs(ascentPx)

    val rawMultiplier: Float
        get() = if (ascentPx == 0f) 0f else shiftPx / abs(ascentPx)

    fun multiplier(mode: Spike949ShiftMode): Float = when (mode) {
        Spike949ShiftMode.COMPOSE -> composeMultiplier
        Spike949ShiftMode.RAW -> rawMultiplier
    }

    companion object {
        private const val VIEW_SHIFT_SP = -0.5f
        private const val TEXT_SIZE_SP = 12f

        fun from(resources: Resources): Spike949BaselineShift {
            val metrics = resources.displayMetrics
            val shiftValue = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, VIEW_SHIFT_SP, metrics)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, TEXT_SIZE_SP, metrics)
                typeface = Typeface.DEFAULT_BOLD
            }
            return Spike949BaselineShift(
                shiftPx = toDimensionPixelSize(value = shiftValue, original = VIEW_SHIFT_SP),
                ascentPx = paint.ascent(),
            )
        }

        /** The rounding of `TypedValue.complexToDimensionPixelSize`, which `getDimensionPixelSize` uses. */
        private fun toDimensionPixelSize(value: Float, original: Float): Int {
            val rounded = (if (value >= 0f) value + 0.5f else value - 0.5f).toInt()
            return when {
                rounded != 0 -> rounded
                original == 0f -> 0
                original > 0f -> 1
                else -> -1
            }
        }
    }
}
