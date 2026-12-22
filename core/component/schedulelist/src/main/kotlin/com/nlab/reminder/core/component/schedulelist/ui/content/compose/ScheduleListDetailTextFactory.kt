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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import com.nlab.reminder.core.android.content.res.primaryLocale
import com.nlab.reminder.core.component.displayformat.ScheduleTimingDisplayResource
import com.nlab.reminder.core.component.displayformat.ui.repeatDisplayText
import com.nlab.reminder.core.component.displayformat.ui.tagDisplayText
import com.nlab.reminder.core.component.schedulelist.R
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailText
import com.nlab.reminder.core.component.schedulelist.content.repeatSymbolBaselineShiftOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDetailTextOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleTimingOverdue
import com.nlab.reminder.core.component.schedulelist.ui.content.DateTimeFormatPool
import com.nlab.reminder.core.component.schedulelist.ui.content.TriggerAtFormatPatterns
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.ui.LocalTimeZone
import kotlinx.datetime.TimeZone
import java.util.Locale
import kotlin.time.Instant

/**
 * Everything outside a schedule that its detail text depends on (#964). A change of any value builds every text again.
 *
 * @author Thalys
 */
internal data class ScheduleListDetailEnvironment(
    val entryAt: Instant,
    val timeZone: TimeZone,
    val triggerAtFormatPatterns: TriggerAtFormatPatterns,
    val locale: Locale,
    val resources: Resources,
    val repeatSymbolBaselineShift: BaselineShift,
)

@Composable
internal fun rememberScheduleListDetailEnvironment(
    entryAt: Instant,
    triggerAtFormatPatterns: TriggerAtFormatPatterns,
): ScheduleListDetailEnvironment {
    val resources = LocalResources.current
    // The same primary locale the resources hold, which DateTimeFormatPool formats with, read from the configuration
    // so that a change recomposes and starts a new pool.
    val locale = LocalConfiguration.current.primaryLocale
    val timeZone = LocalTimeZone.current
    val repeatSymbolBaselineShift = rememberRepeatSymbolBaselineShift()
    return remember(entryAt, timeZone, triggerAtFormatPatterns, locale, resources, repeatSymbolBaselineShift) {
        ScheduleListDetailEnvironment(
            entryAt = entryAt,
            timeZone = timeZone,
            triggerAtFormatPatterns = triggerAtFormatPatterns,
            locale = locale,
            resources = resources,
            repeatSymbolBaselineShift = repeatSymbolBaselineShift
        )
    }
}

/**
 * The View's `RepeatSymbolBaselineShiftSpan` as a Compose [BaselineShift]: the same pixel shift, converted with the
 * ascent of the bold detail text, measured once.
 */
@Composable
private fun rememberRepeatSymbolBaselineShift(): BaselineShift {
    val resources = LocalResources.current
    val density = LocalDensity.current
    val style = PlaneatTheme.typography.bodySmall
    val textMeasurer = rememberTextMeasurer(cacheSize = 0)
    return remember(resources, density, style, textMeasurer) {
        // A Latin letter needs no fallback font, so its first baseline is the paint's ascent (no font padding).
        val ascentPx = textMeasurer
            .measure(text = "A", style = style.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            .firstBaseline
        repeatSymbolBaselineShiftOf(
            shiftPx = resources.getDimensionPixelSize(R.dimen.schedule_repeat_symbol_baseline_adjust),
            ascentPx = ascentPx
        )
    }
}

/**
 * Builds detail texts for the Compose list (#964), from the same formats as the View's
 * `ScheduleTimingDisplayFormatter`, which stays as it is for the View list.
 *
 * Not thread-safe: an instance is used by one thread at a time (the background pipeline owns one, the main thread
 * another).
 *
 * @author Thalys
 */
internal class ScheduleListDetailTextFactory {
    private var dateTimeFormatPool = DateTimeFormatPool()
    private var dateTimeFormatPoolLocale: Locale? = null

    fun build(
        timing: ScheduleTiming?,
        tags: List<Tag>,
        environment: ScheduleListDetailEnvironment,
    ): ScheduleListDetailText {
        val tagTexts = tags.map(::tagDisplayText)
        if (timing == null) {
            return scheduleListDetailTextOf(
                dateTimeText = "",
                repeatText = "",
                overdue = false,
                tagTexts = tagTexts,
                repeatSymbolBaselineShift = environment.repeatSymbolBaselineShift
            )
        }
        val resource = ScheduleTimingDisplayResource(timing, environment.timeZone, environment.entryAt)
        val resources = environment.resources
        val dateTimeText: String
        val repeatText: String
        when (resource) {
            is ScheduleTimingDisplayResource.DateTime -> {
                dateTimeText = dateTimeFormatPoolOf(environment)
                    .getOrPut(
                        resources,
                        pattern = environment.triggerAtFormatPatterns.get(
                            resources,
                            triggerAt = resource.triggerAt,
                            entryAt = resource.entryAt
                        )
                    )
                    .format(resource.triggerAt)
                repeatText = resource.repeat
                    ?.let { repeat -> repeatDisplayText(resources, repeat, triggerAt = resource.triggerAt.date) }
                    .orEmpty()
            }

            is ScheduleTimingDisplayResource.Date -> {
                dateTimeText = dateTimeFormatPoolOf(environment)
                    .getOrPut(
                        resources,
                        pattern = environment.triggerAtFormatPatterns.get(
                            resources,
                            triggerAt = resource.triggerAt,
                            entryAt = resource.entryAt
                        )
                    )
                    .format(resource.triggerAt)
                repeatText = resource.repeat
                    ?.let { repeat -> repeatDisplayText(resources, repeat, triggerAt = resource.triggerAt) }
                    .orEmpty()
            }
        }
        return scheduleListDetailTextOf(
            dateTimeText = dateTimeText,
            repeatText = repeatText,
            overdue = scheduleTimingOverdue(resource),
            tagTexts = tagTexts,
            repeatSymbolBaselineShift = environment.repeatSymbolBaselineShift
        )
    }

    /** The pool keeps formatters made for one locale, so a new locale starts a new pool. */
    private fun dateTimeFormatPoolOf(environment: ScheduleListDetailEnvironment): DateTimeFormatPool {
        if (dateTimeFormatPoolLocale != environment.locale) {
            dateTimeFormatPool = DateTimeFormatPool()
            dateTimeFormatPoolLocale = environment.locale
        }
        return dateTimeFormatPool
    }
}
